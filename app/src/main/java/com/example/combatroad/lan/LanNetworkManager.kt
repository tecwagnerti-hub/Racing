package com.example.combatroad.lan

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Looper
import android.os.SystemClock
import androidx.annotation.RequiresApi
import com.example.combatroad.game.Catalog
import com.example.combatroad.model.CarCategoryId
import com.example.combatroad.model.PowerUpType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.MulticastSocket
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketTimeoutException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledExecutorService
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference

class LanNetworkManager(
    private val context: Context,
    private val onHostStartRace: (LanRoomConfig, List<LanPlayerSlot>) -> List<PowerUpType>,
    private val onClientStartRace: (Int, LanRoomConfig, List<LanPlayerSlot>, List<PowerUpType>) -> Unit,
    private val onRemoteInput: (Int, LanInputFrame) -> Unit,
    private val onRemotePowerUpAction: (Int, String, Int, Boolean?) -> Unit,
    private val onRaceSnapshot: (LanRaceSnapshot) -> Unit,
    private val onPauseChanged: (Boolean, String?) -> Unit,
    private val onPlayerLeftToAi: (Int, String) -> Unit,
    private val onPlayerReconnected: (Int, String) -> Unit,
    private val onClientConnectionLost: (String) -> Unit,
    private val onClientReconnected: (Int, LanRoomConfig, List<LanPlayerSlot>, Boolean, String?, String, List<PowerUpType>) -> Unit,
    private val onClientReturnToLobby: () -> Unit,
    private val onHostGetPickupTypes: () -> List<PowerUpType>,
    private val onRoomClosed: (String) -> Unit,
    private val onBinaryPose: (LanCodec.BinaryPosePacket) -> Unit = {}
) {
    private val _state = MutableStateFlow(
        LanUiState(
            localIp = LanSecurity.getLocalWifiIp(context),
            playerName = LanSecurity.getOrCreateDefaultPlayerName(context)
        )
    )
    val state: StateFlow<LanUiState> = _state.asStateFlow()

    private val running = AtomicBoolean(false)
    private val clientSessionGen = AtomicLong(0L)
    private val scanSessionGen = AtomicLong(0L)
    private val wifiLockSync = Any()
    private val lockGen = AtomicLong(0L)
    @Volatile private var multicastLock: WifiManager.MulticastLock? = null
    @Volatile private var wifiLock: WifiManager.WifiLock? = null

    // Host state
    private var serverSocket: ServerSocket? = null
    private var hostBroadcastSocket: DatagramSocket? = null
    private var hostGameUdpSocket: DatagramSocket? = null
    private var hostHeartbeatExec: ScheduledExecutorService? = null
    private val clientHandlers = ConcurrentHashMap<Int, ClientConn>()
    private val clientUdpEndpoints = ConcurrentHashMap<Int, InetSocketAddress>()
    private val lastClientUdpSeq = ConcurrentHashMap<Int, Long>()
    private val lastClientUdpSeenMs = ConcurrentHashMap<Int, Long>()
    private val peerPingMs = ConcurrentHashMap<Int, Int>()
    private val reconnectTokens = ConcurrentHashMap<Int, String>()
    private var passwordSaltHex: String = ""
    private var passwordHashHex: String = ""

    // Client state
    @Volatile private var clientSocket: Socket? = null
    @Volatile private var clientWriter: BufferedWriter? = null
    private val clientWriterLock = Any()
    private val clientExecLock = Any()
    @Volatile private var clientSendExecutor: ExecutorService? = null
    @Volatile private var clientGameUdpSocket: DatagramSocket? = null
    @Volatile private var clientUdpSendExec: ExecutorService? = null
    private val clientUdpSeq = AtomicLong(0L)
    private val lastHostUdpSeq = AtomicLong(0L)
    private val lastHostUdpRecvMs = AtomicLong(0L)
    @Volatile private var clientHeartbeatExec: ScheduledExecutorService? = null
    @Volatile private var scanSocket: DatagramSocket? = null
    @Volatile private var scanProbeExec: ExecutorService? = null
    private val discoveredMap = ConcurrentHashMap<String, LanDiscoveredRoom>()
    private val lastTcpFallbackMs = ConcurrentHashMap<Int, Long>()

    // Dedicated IO coroutine scope for low-latency non-blocking UDP pose & input traffic
    private val netIoScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private data class PendingUdpPose(
        val slot: Int,
        val conn: ClientConn,
        val bytes: ByteArray,
        val ep: InetSocketAddress,
        val fallbackJson: () -> JSONObject
    )
    private val pendingHostUdpPoses = ConcurrentLinkedQueue<PendingUdpPose>()
    private val hostUdpSendSignal = Channel<Unit>(Channel.CONFLATED)
    @Volatile private var hostUdpSendJob: Job? = null

    private data class PendingClientUdpInput(
        val seq: Long,
        val slot: Int,
        val token: String,
        val input: LanInputFrame
    )
    private val latestClientUdpInput = AtomicReference<PendingClientUdpInput?>(null)
    private val clientUdpSendSignal = Channel<Unit>(Channel.CONFLATED)
    @Volatile private var clientUdpSendJob: Job? = null

    // Client in-memory reconnect session (never persisted to disk)
    @Volatile private var savedReconnectIp: String = ""
    @Volatile private var savedReconnectPort: Int = LanSecurity.TCP_GAME_PORT
    @Volatile private var savedReconnectRoomId: String = ""
    @Volatile private var savedReconnectRoomName: String = ""
    @Volatile private var savedReconnectSlot: Int = -1
    @Volatile private var savedReconnectToken: String = ""
    @Volatile private var savedReconnectPlayerName: String = "Piloto"

    // Android NSD (DNS-SD / mDNS) for fast, router-friendly LAN room discovery
    private val nsdServiceType = "_combatroad._tcp."
    @Volatile private var nsdManager: NsdManager? = null
    @Volatile private var nsdRegListener: NsdManager.RegistrationListener? = null
    @Volatile private var nsdDiscListener: NsdManager.DiscoveryListener? = null
    private val nsdResolving = ConcurrentHashMap.newKeySet<String>()
    private val nsdResolveQueue = ConcurrentLinkedQueue<NsdServiceInfo>()
    private val nsdResolveActive = AtomicBoolean(false)
    @Volatile private var nsdApi34Cleanup: (() -> Unit)? = null
    @Volatile private var nsdCallbackExecutor: ExecutorService? = null

    private inner class ClientConn(
        val slotIndex: Int,
        val socket: Socket,
        val writer: BufferedWriter,
        val ip: String
    ) {
        private val closed = AtomicBoolean(false)
        private val sendExec: ExecutorService = Executors.newSingleThreadExecutor { r ->
            Thread(r, "LanHostSend_$slotIndex").apply { isDaemon = true }
        }
        private val pendingSnapshot = AtomicReference<JSONObject?>(null)
        private val snapshotScheduled = AtomicBoolean(false)
        private val ioLock = Any()

        /**
         * Non-blocking queued send for control packets.
         * Never executes socket I/O on the caller / UI thread.
         */
        fun sendAsync(json: JSONObject) {
            if (closed.get()) return
            runCatching {
                sendExec.execute {
                    if (!writeLine(json)) {
                        handleWriteFailure()
                    }
                }
            }
        }

        /**
         * Coalesced non-blocking send for high-frequency race state snapshots.
         * Drops stale frames if Wi-Fi momentarily stalls, preventing lag buildup.
         */
        fun sendSnapshotAsync(json: JSONObject) {
            if (closed.get()) return
            pendingSnapshot.set(json)
            if (snapshotScheduled.compareAndSet(false, true)) {
                runCatching {
                    sendExec.execute {
                        try {
                            val latest = pendingSnapshot.getAndSet(null)
                            if (latest != null && !writeLine(latest)) {
                                handleWriteFailure()
                            }
                        } finally {
                            snapshotScheduled.set(false)
                            if (!closed.get() && pendingSnapshot.get() != null) {
                                // Drain one more frame if a newer snapshot arrived while sending
                                if (snapshotScheduled.compareAndSet(false, true)) {
                                    runCatching {
                                        sendExec.execute {
                                            try {
                                                val next = pendingSnapshot.getAndSet(null)
                                                if (next != null && !writeLine(next)) {
                                                    handleWriteFailure()
                                                }
                                            } finally {
                                                snapshotScheduled.set(false)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }.onFailure {
                    snapshotScheduled.set(false)
                }
            }
        }

        /**
         * Sends a final control message (e.g. kicked/closed) on the background
         * writer thread, then cleanly closes the socket.
         */
        fun sendAndClose(json: JSONObject) {
            if (!closed.compareAndSet(false, true)) return
            val exec = sendExec
            runCatching {
                exec.execute {
                    writeLine(json)
                    runCatching { socket.close() }
                    exec.shutdown()
                }
            }.onFailure {
                runCatching { socket.close() }
                exec.shutdownNow()
            }
        }

        private fun writeLine(json: JSONObject): Boolean = synchronized(ioLock) {
            try {
                writer.write(json.toString())
                writer.newLine()
                writer.flush()
                true
            } catch (_: Exception) {
                false
            }
        }

        private fun handleWriteFailure() {
            if (!closed.compareAndSet(false, true)) return
            runCatching { socket.close() }
            sendExec.shutdownNow()
            if (clientHandlers.remove(slotIndex, this)) {
                handlePeerDisconnectedOnHost(slotIndex, explicitLeave = false)
            }
        }

        fun closeNow() {
            closed.set(true)
            runCatching { socket.close() }
            sendExec.shutdownNow()
        }
    }

    private fun acquireMulticastLock() {
        synchronized(wifiLockSync) {
            lockGen.incrementAndGet()
            runCatching {
                val wm = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager ?: return
                if (multicastLock == null) {
                    multicastLock = runCatching {
                        wm.createMulticastLock("CombatRoadLanLock")?.apply {
                            setReferenceCounted(false)
                        }
                    }.getOrNull()
                }
                runCatching { multicastLock?.acquire() }
            }
        }
    }

    private fun releaseMulticastLock(expectedGen: Long? = null) {
        synchronized(wifiLockSync) {
            if (expectedGen != null && lockGen.get() != expectedGen) return
            runCatching {
                if (multicastLock?.isHeld == true) multicastLock?.release()
            }
            runCatching {
                if (wifiLock?.isHeld == true) wifiLock?.release()
            }
        }
    }

    fun refreshLocalIp() {
        _state.update { it.copy(localIp = LanSecurity.getLocalWifiIp(context)) }
    }

    fun setPlayerName(name: String) {
        val clean = LanSecurity.sanitizeName(name, LanSecurity.getOrCreateDefaultPlayerName(context))
        LanSecurity.savePlayerName(context, clean)
        _state.update { it.copy(playerName = clean) }
    }

    fun clearError() {
        _state.update { it.copy(errorMessage = null) }
    }

    private fun clearSavedReconnect() {
        savedReconnectIp = ""
        savedReconnectPort = LanSecurity.TCP_GAME_PORT
        savedReconnectRoomId = ""
        savedReconnectRoomName = ""
        savedReconnectSlot = -1
        savedReconnectToken = ""
    }

    private fun getNsd(): NsdManager? {
        if (nsdManager == null) {
            nsdManager = runCatching {
                context.applicationContext.getSystemService(Context.NSD_SERVICE) as? NsdManager
            }.getOrNull()
        }
        return nsdManager
    }

    private fun registerNsdService(st: LanUiState) {
        unregisterNsdService()
        val mgr = getNsd() ?: return
        runCatching {
            val info = NsdServiceInfo().apply {
                serviceName = "CombatRoad_${st.roomId.take(6)}"
                serviceType = nsdServiceType
                port = LanSecurity.TCP_GAME_PORT
                // Public discovery metadata only (no password/salt/token)
                setAttribute("id", st.roomId.take(24))
                setAttribute("code", st.roomCode.take(4))
                setAttribute("rn", st.roomName.take(22))
                setAttribute("hn", (st.players.firstOrNull { it.isHost }?.name ?: st.playerName).take(18))
                setAttribute("pc", st.players.count { it.connected && !it.isAiControlled }.coerceIn(1, LanSecurity.MAX_PLAYERS).toString())
                setAttribute("pw", if (st.hasPassword) "1" else "0")
                setAttribute("cat", st.config.category.id)
                setAttribute("trk", st.config.trackId.take(24))
            }
            val listener = object : NsdManager.RegistrationListener {
                override fun onServiceRegistered(serviceInfo: NsdServiceInfo) = Unit
                override fun onRegistrationFailed(serviceInfo: NsdServiceInfo, errorCode: Int) = Unit
                override fun onServiceUnregistered(serviceInfo: NsdServiceInfo) = Unit
                override fun onUnregistrationFailed(serviceInfo: NsdServiceInfo, errorCode: Int) = Unit
            }
            nsdRegListener = listener
            mgr.registerService(info, NsdManager.PROTOCOL_DNS_SD, listener)
        }
    }

    private fun unregisterNsdService() {
        val listener = nsdRegListener ?: return
        nsdRegListener = null
        runCatching { getNsd()?.unregisterService(listener) }
    }

    private fun drainNsdResolveQueue() {
        if (!running.get() || _state.value.role != LanRole.NONE) {
            nsdResolveQueue.clear()
            nsdResolveActive.set(false)
            return
        }
        val mgr = getNsd() ?: run {
            nsdResolveActive.set(false)
            return
        }
        if (!nsdResolveActive.compareAndSet(false, true)) return
        val next = nsdResolveQueue.poll() ?: run {
            nsdResolveActive.set(false)
            return
        }
        val svcName = next.serviceName ?: ""
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val cbExec = synchronized(clientExecLock) {
                nsdCallbackExecutor?.takeIf { !it.isShutdown } ?: Executors.newSingleThreadExecutor { r ->
                    Thread(r, "LanNsdCallback").apply { isDaemon = true }
                }.also { nsdCallbackExecutor = it }
            }
            NsdApi34Helper.resolveService(
                mgr = mgr,
                serviceInfo = next,
                svcName = svcName,
                executor = cbExec,
                onCleanupReady = { cleanup -> nsdApi34Cleanup = cleanup },
                onResolved = { hostAddr, port, attrs ->
                    if (running.get() && _state.value.role == LanRole.NONE) {
                        upsertDiscoveredRoomFromAttrs(svcName, hostAddr, port, attrs)
                    }
                },
                onDone = {
                    nsdResolving.remove(svcName)
                    nsdResolveActive.set(false)
                    if (running.get() && _state.value.role == LanRole.NONE) {
                        drainNsdResolveQueue()
                    }
                }
            )
            return
        }
        runCatching {
            @Suppress("DEPRECATION")
            mgr.resolveService(next, object : NsdManager.ResolveListener {
                override fun onResolveFailed(info: NsdServiceInfo, errorCode: Int) {
                    runCatching {
                        nsdResolving.remove(svcName)
                        nsdResolveActive.set(false)
                        if (errorCode == NsdManager.FAILURE_ALREADY_ACTIVE) {
                            nsdResolveQueue.offer(info)
                        } else {
                            drainNsdResolveQueue()
                        }
                    }
                }
                override fun onServiceResolved(info: NsdServiceInfo) {
                    runCatching {
                        nsdResolving.remove(svcName)
                        val hostIp = info.host?.hostAddress?.substringBefore("%")
                        if (hostIp != null) {
                            val port = info.port.takeIf { it in 1..65535 } ?: LanSecurity.TCP_GAME_PORT
                            val attrs = runCatching { info.attributes }.getOrNull().orEmpty()
                            upsertDiscoveredRoomFromAttrs(svcName, hostIp, port, attrs)
                        }
                        nsdResolveActive.set(false)
                        drainNsdResolveQueue()
                    }
                }
            })
        }.onFailure {
            nsdResolving.remove(svcName)
            nsdResolveActive.set(false)
            drainNsdResolveQueue()
        }
    }

    private fun startNsdDiscovery() {
        stopNsdDiscovery()
        val mgr = getNsd() ?: return
        nsdResolving.clear()
        nsdResolveQueue.clear()
        nsdResolveActive.set(false)
        runCatching {
            val listener = object : NsdManager.DiscoveryListener {
                override fun onDiscoveryStarted(regType: String) = Unit
                override fun onServiceFound(serviceInfo: NsdServiceInfo) {
                    runCatching {
                        if (!running.get() || _state.value.role != LanRole.NONE) return
                        val svcName = serviceInfo.serviceName ?: return
                        if (!svcName.startsWith("CombatRoad_")) return
                        if (!nsdResolving.add(svcName)) return
                        nsdResolveQueue.offer(serviceInfo)
                        drainNsdResolveQueue()
                    }
                }
                override fun onServiceLost(serviceInfo: NsdServiceInfo) {
                    runCatching {
                        val suffix = serviceInfo.serviceName?.removePrefix("CombatRoad_") ?: return
                        val toRemove = discoveredMap.keys.filter { it.startsWith(suffix) }
                        toRemove.forEach { discoveredMap.remove(it) }
                        _state.update { it.copy(discoveredRooms = discoveredMap.values.sortedBy { r -> r.roomName }) }
                    }
                }
                override fun onDiscoveryStopped(serviceType: String) = Unit
                override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) {
                    nsdDiscListener = null
                }
                override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) {
                    nsdDiscListener = null
                }
            }
            nsdDiscListener = listener
            mgr.discoverServices(nsdServiceType, NsdManager.PROTOCOL_DNS_SD, listener)
        }
    }

    private fun stopNsdDiscovery() {
        val cleanup = nsdApi34Cleanup
        nsdApi34Cleanup = null
        val cbExec = synchronized(clientExecLock) {
            nsdCallbackExecutor.also { nsdCallbackExecutor = null }
        }
        val listener = nsdDiscListener
        nsdDiscListener = null
        nsdResolving.clear()
        nsdResolveQueue.clear()
        nsdResolveActive.set(false)
        runCatching { cleanup?.invoke() }
        if (listener != null) {
            runCatching { getNsd()?.stopServiceDiscovery(listener) }
        }
        runCatching { cbExec?.shutdownNow() }
    }

    private fun upsertDiscoveredRoomFromAttrs(
        svcName: String,
        hostIp: String,
        port: Int,
        attrs: Map<String, ByteArray>
    ) {
        fun attr(k: String): String = attrs[k]?.let { String(it, Charsets.UTF_8) } ?: ""
        val roomId = attr("id").ifEmpty { svcName }.take(24)
        val roomCode = attr("code").ifEmpty { roomId.take(4) }.uppercase()
        val room = LanDiscoveredRoom(
            roomId = roomId,
            roomCode = roomCode,
            roomName = LanSecurity.sanitizeName(attr("rn").ifEmpty { "Sala LAN" }, "Sala LAN", 22),
            hostName = LanSecurity.sanitizeName(attr("hn").ifEmpty { "Líder" }, "Líder"),
            hostIp = hostIp,
            tcpPort = port,
            playerCount = attr("pc").toIntOrNull()?.coerceIn(1, LanSecurity.MAX_PLAYERS) ?: 1,
            maxPlayers = LanSecurity.MAX_PLAYERS,
            hasPassword = attr("pw") == "1",
            category = CarCategoryId.fromId(attr("cat").ifEmpty { "D" }),
            trackId = attr("trk").ifEmpty { "costa-do-sol" },
            lastSeenMs = System.currentTimeMillis()
        )
        discoveredMap[roomId] = room
        _state.update { it.copy(discoveredRooms = discoveredMap.values.sortedBy { r -> r.roomName }) }
    }

    private fun upsertDiscoveredRoomFromBeacon(json: JSONObject, hostIp: String) {
        val roomId = json.optString("id", "").take(24)
        if (roomId.isEmpty()) return
        val roomCode = json.optString("code", "").ifEmpty { roomId.take(4) }.uppercase()
        val room = LanDiscoveredRoom(
            roomId = roomId,
            roomCode = roomCode,
            roomName = LanSecurity.sanitizeName(json.optString("rn", "Sala LAN"), "Sala LAN", 22),
            hostName = LanSecurity.sanitizeName(json.optString("hn", "Líder"), "Líder"),
            hostIp = hostIp,
            tcpPort = json.optInt("port", LanSecurity.TCP_GAME_PORT).coerceIn(1, 65535),
            playerCount = json.optInt("pc", 1).coerceIn(1, LanSecurity.MAX_PLAYERS),
            maxPlayers = LanSecurity.MAX_PLAYERS,
            hasPassword = json.optBoolean("pw", false),
            category = CarCategoryId.fromId(json.optString("cat", "D")),
            trackId = json.optString("trk", "costa-do-sol"),
            lastSeenMs = System.currentTimeMillis()
        )
        discoveredMap[roomId] = room
        _state.update { it.copy(discoveredRooms = discoveredMap.values.sortedBy { r -> r.roomName }) }
    }

    fun startScanning() {
        if (_state.value.role == LanRole.HOST || _state.value.role == LanRole.CLIENT) return
        stopAllSockets()
        clearSavedReconnect()
        val myScanGen = scanSessionGen.incrementAndGet()
        running.set(true)
        acquireMulticastLock()
        discoveredMap.clear()
        _state.update {
            it.copy(
                phase = LanPhase.BROWSER,
                role = LanRole.NONE,
                isScanning = true,
                discoveredRooms = emptyList(),
                localIp = LanSecurity.getLocalWifiIp(context),
                errorMessage = null,
                canReconnect = false,
                isReconnecting = false,
                reconnectError = null
            )
        }

        // Ultra-fast UDP broadcast/multicast/unicast + bounded TCP port-probe on port 45456.
        // NsdManager discovery is intentionally skipped to avoid Android 12-16 mDNS/ServiceInfoCallback
        // binder and native teardown crashes when guests join a room.
        Thread({
            try {
                // Bind to ephemeral port 0 so we never collide with port 45455
                val sock = DatagramSocket(null).apply {
                    reuseAddress = true
                    broadcast = true
                    bind(InetSocketAddress(0))
                    soTimeout = 250
                }
                if (scanSessionGen.get() != myScanGen || !running.get() || _state.value.role != LanRole.NONE) {
                    runCatching { sock.close() }
                    return@Thread
                }
                scanSocket = sock
                val buf = ByteArray(2048)
                val startMs = System.currentTimeMillis()
                var probeCount = 0
                var nextProbeMs = startMs
                val subnetTargets = LanSecurity.getSubnetProbeTargets(context)
                val probeExec = Executors.newFixedThreadPool(6) { r ->
                    Thread(r, "LanFastProbe").apply { isDaemon = true }
                }.also { scanProbeExec = it }

                // Immediate parallel TCP port-probe on active subnet & hotspot gateways
                // guarantees fast discovery even when routers block UDP broadcast/multicast
                val lastTcpSweepMs = AtomicLong(0L)

                while (running.get() && scanSessionGen.get() == myScanGen && _state.value.role == LanRole.NONE) {
                    val now = System.currentTimeMillis()
                    if (now >= nextProbeMs) {
                        val doUdpSweep = probeCount == 0 || probeCount == 1 || probeCount % 3 == 0
                        val doTcpSweep = (now - lastTcpSweepMs.get() >= 2500L) || probeCount == 0
                        if (doTcpSweep) lastTcpSweepMs.set(now)
                        sendDiscoverProbe(
                            sock,
                            if (doUdpSweep) subnetTargets else emptyList(),
                            if (doTcpSweep) subnetTargets else emptyList(),
                            probeExec,
                            myScanGen
                        )
                        probeCount++
                        // Ultra-fast initial burst (0ms, 150ms, 400ms), then every 1000ms
                        nextProbeMs = now + when (probeCount) {
                            1 -> 150L
                            2 -> 250L
                            else -> 1000L
                        }
                        val staleKeys = discoveredMap.entries.filter { now - it.value.lastSeenMs > 7000L }.map { it.key }
                        staleKeys.forEach { discoveredMap.remove(it) }
                        _state.update { it.copy(discoveredRooms = discoveredMap.values.sortedBy { r -> r.roomName }) }
                    }
                    try {
                        val packet = DatagramPacket(buf, buf.size)
                        sock.receive(packet)
                        if (scanSessionGen.get() != myScanGen) break
                        val text = String(packet.data, 0, packet.length, Charsets.UTF_8)
                        if (text.length > 2048) continue
                        val json = JSONObject(text)
                        if (json.optString("t") == "beacon") {
                            val hostIp = packet.address?.hostAddress?.substringBefore("%") ?: continue
                            upsertDiscoveredRoomFromBeacon(json, hostIp)
                        }
                    } catch (_: SocketTimeoutException) {
                        // Normal polling timeout
                    } catch (_: Throwable) {
                        // Ignore malformed UDP packets
                    }
                }
            } catch (_: Throwable) {
                if (scanSessionGen.get() == myScanGen) {
                    _state.update { it.copy(isScanning = false) }
                }
            } finally {
                if (scanSessionGen.get() == myScanGen) {
                    runCatching { scanProbeExec?.shutdownNow() }
                    scanProbeExec = null
                    runCatching { scanSocket?.close() }
                    scanSocket = null
                }
            }
        }, "LanDiscoveryClient").apply { isDaemon = true }.start()
    }

    private fun sendDiscoverProbe(
        sock: DatagramSocket,
        udpTargets: List<InetAddress>,
        tcpTargets: List<InetAddress>,
        probeExec: ExecutorService?,
        myScanGen: Long
    ) {
        val probe = JSONObject().put("t", "discover").toString().toByteArray(Charsets.UTF_8)
        // Immediate broadcast + multicast probes
        LanSecurity.getBroadcastAddresses().forEach { addr ->
            if (scanSessionGen.get() != myScanGen || !running.get()) return
            runCatching {
                sock.send(DatagramPacket(probe, probe.size, addr, LanSecurity.UDP_DISCOVERY_PORT))
            }
        }
        val exec = probeExec ?: return
        // Unicast UDP sweep (fast burst across 2 chunks)
        if (udpTargets.isNotEmpty()) {
            val mid = udpTargets.size / 2
            listOf(udpTargets.subList(0, mid), udpTargets.subList(mid, udpTargets.size)).forEach { chunk ->
                runCatching {
                    exec.execute {
                        for (addr in chunk) {
                            if (!running.get() || scanSessionGen.get() != myScanGen || _state.value.role != LanRole.NONE || sock.isClosed) break
                            runCatching {
                                sock.send(DatagramPacket(probe, probe.size, addr, LanSecurity.UDP_DISCOVERY_PORT))
                            }
                        }
                    }
                }
            }
        }
        // Bounded parallel TCP quick-probe on port 45456 bypasses routers with AP/broadcast filtering
        if (tcpTargets.isNotEmpty()) {
            val tcpChunkSize = ((tcpTargets.size + 3) / 4).coerceAtLeast(1)
            tcpTargets.chunked(tcpChunkSize).forEach { chunk ->
                runCatching {
                    exec.execute {
                        for (addr in chunk) {
                            if (!running.get() || scanSessionGen.get() != myScanGen || _state.value.role != LanRole.NONE) break
                            var s: Socket? = null
                            try {
                                s = Socket()
                                s.tcpNoDelay = true
                                s.connect(InetSocketAddress(addr, LanSecurity.TCP_GAME_PORT), 140)
                                s.soTimeout = 200
                                val out = s.getOutputStream()
                                out.write("{\"t\":\"probe\"}\n".toByteArray(Charsets.UTF_8))
                                out.flush()
                                val line = BufferedReader(InputStreamReader(s.getInputStream(), Charsets.UTF_8)).readLine()
                                if (scanSessionGen.get() == myScanGen && !line.isNullOrEmpty() && line.length <= 2048) {
                                    val json = JSONObject(line)
                                    if (json.optString("t") == "beacon") {
                                        val hostIp = addr.hostAddress ?: continue
                                        upsertDiscoveredRoomFromBeacon(json, hostIp)
                                    }
                                }
                            } catch (_: Throwable) {
                                // Host unreachable or refused on this IP
                            } finally {
                                runCatching { s?.close() }
                            }
                        }
                    }
                }
            }
        }
    }

    // --- Host Room Creation & Control ---

    fun createRoom(
        roomName: String,
        hostPlayerName: String,
        password: String,
        initialCarId: String,
        initialPaletteId: String?
    ) {
        stopAllSockets()
        clearSavedReconnect()
        reconnectTokens.clear()
        LanSecurity.resetRateLimits()
        running.set(true)
        acquireMulticastLock()

        val cleanRoom = LanSecurity.sanitizeName(roomName, "Sala de Corrida", 22)
        val cleanHost = LanSecurity.sanitizeName(hostPlayerName, LanSecurity.getOrCreateDefaultPlayerName(context))
        LanSecurity.savePlayerName(context, cleanHost)
        val hasPass = password.isNotEmpty()
        passwordSaltHex = if (hasPass) LanSecurity.generateSaltHex() else ""
        passwordHashHex = if (hasPass) LanSecurity.hashPassword(passwordSaltHex, password) else ""

        val defaultCar = Catalog.findCarById(initialCarId)
        val cfg = LanRoomConfig(category = defaultCar.category)
        val hostSlot = LanPlayerSlot(
            slotIndex = 0,
            name = cleanHost,
            carId = defaultCar.id,
            paletteId = initialPaletteId,
            isHost = true,
            isReady = true,
            isAiControlled = false,
            connected = true
        )
        val roomId = LanSecurity.generateRoomId()
        val roomCode = LanSecurity.generateRoomCode()
        _state.update {
            it.copy(
                role = LanRole.HOST,
                phase = LanPhase.LOBBY,
                localPlayerIndex = 0,
                localIp = LanSecurity.getLocalWifiIp(context),
                playerName = cleanHost,
                roomId = roomId,
                roomCode = roomCode,
                publicEndpoint = "",
                roomName = cleanRoom,
                hasPassword = hasPass,
                config = cfg,
                players = listOf(hostSlot),
                isScanning = false,
                pausedByName = null,
                statusMessage = "Sala criada! Código: $roomCode (mesmo Wi-Fi / Hotspot).",
                errorMessage = null,
                canReconnect = false,
                isReconnecting = false,
                reconnectError = null
            )
        }

        // Background STUN endpoint discovery (ready for future Firebase internet signaling)
        Thread({
            val stun = com.example.combatroad.net.NetworkManager.discoverStunEndpointOnce()
            if (stun != null && running.get() && _state.value.roomId == roomId) {
                _state.update { it.copy(publicEndpoint = stun) }
            }
        }, "LanStunProbe").apply { isDaemon = true }.start()

        // Host heartbeat ping every 1.0s keeps sockets alive & measures live RTT to every peer
        hostHeartbeatExec = Executors.newSingleThreadScheduledExecutor { r ->
            Thread(r, "LanHostHeartbeat").apply { isDaemon = true }
        }.also { sched ->
            sched.scheduleAtFixedRate({
                try {
                    if (running.get() && _state.value.role == LanRole.HOST && clientHandlers.isNotEmpty()) {
                        val ping = JSONObject().put("t", "ping").put("ts", SystemClock.elapsedRealtime())
                        clientHandlers.values.forEach { it.sendAsync(ping) }
                    }
                } catch (_: Exception) {
                    // Keep heartbeat alive across transient errors
                }
            }, 200L, 1000L, TimeUnit.MILLISECONDS)
        }

        // TCP Host Accept Thread
        Thread({
            try {
                val ss = ServerSocket().apply {
                    reuseAddress = true
                    bind(InetSocketAddress(LanSecurity.TCP_GAME_PORT))
                }
                serverSocket = ss
                while (running.get() && _state.value.role == LanRole.HOST) {
                    val sock = try {
                        ss.accept()
                    } catch (_: Exception) {
                        break
                    }
                    runCatching {
                        sock.tcpNoDelay = true
                        sock.trafficClass = 0x10
                        sock.keepAlive = true
                        sock.soTimeout = 10_000
                    }
                    Thread({ handleIncomingHostClient(sock) }, "LanHostPeer").start()
                }
            } catch (e: Exception) {
                if (running.get()) {
                    _state.update {
                        it.copy(
                            role = LanRole.NONE,
                            phase = LanPhase.BROWSER,
                            errorMessage = "Não foi possível abrir a porta Wi-Fi (${e.localizedMessage ?: "erro"})."
                        )
                    }
                }
            }
        }, "LanHostAccept").start()

        // Discovery uses UDP broadcast/multicast + TCP port-probe on port 45456
        // (NsdManager registration omitted to avoid Android 12-16 mDNS binder/native crashes).

        // Start low-latency UDP game receiver on Host
        startHostGameUdpLoop()

        // UDP Multicast + Broadcast Beacon Thread (Lobby only, instant burst + fast 350ms cycle)
        Thread({
            try {
                val udp: DatagramSocket = try {
                    MulticastSocket(null).apply {
                        reuseAddress = true
                        broadcast = true
                        bind(InetSocketAddress(LanSecurity.UDP_DISCOVERY_PORT))
                        val groupAddr = InetAddress.getByName(LanSecurity.MULTICAST_GROUP)
                        val wifiIface = LanSecurity.getActiveWifiNetworkInterface()
                        if (wifiIface != null) {
                            runCatching {
                                joinGroup(InetSocketAddress(groupAddr, LanSecurity.UDP_DISCOVERY_PORT), wifiIface)
                            }.onFailure {
                                @Suppress("DEPRECATION")
                                runCatching { joinGroup(groupAddr) }
                            }
                        } else {
                            @Suppress("DEPRECATION")
                            runCatching { joinGroup(groupAddr) }
                        }
                        soTimeout = 280
                    }
                } catch (_: Exception) {
                    DatagramSocket(null).apply {
                        reuseAddress = true
                        broadcast = true
                        bind(InetSocketAddress(LanSecurity.UDP_DISCOVERY_PORT))
                        soTimeout = 320
                    }
                }
                hostBroadcastSocket = udp
                // Instant 3-beacon burst on room creation
                val initialSt = _state.value
                repeat(3) { idx ->
                    if (!running.get() || _state.value.role != LanRole.HOST) return@repeat
                    broadcastBeacon(udp, initialSt)
                    if (idx < 2) runCatching { Thread.sleep(80L) }
                }
                val recvBuf = ByteArray(512)
                var lastBeacon = System.currentTimeMillis()
                while (running.get() && _state.value.role == LanRole.HOST) {
                    val st = _state.value
                    val now = System.currentTimeMillis()
                    if (st.phase == LanPhase.LOBBY && now - lastBeacon >= 350L) {
                        lastBeacon = now
                        broadcastBeacon(udp, st)
                    }
                    try {
                        val pkt = DatagramPacket(recvBuf, recvBuf.size)
                        udp.receive(pkt)
                        if (_state.value.phase == LanPhase.LOBBY) {
                            val msg = String(pkt.data, 0, pkt.length, Charsets.UTF_8)
                            if (msg.contains("discover")) {
                                // Immediate direct unicast reply to the probing client
                                sendBeaconTo(udp, _state.value, pkt.address, pkt.port)
                            }
                        }
                    } catch (_: SocketTimeoutException) {
                        // Normal
                    } catch (_: Exception) {
                        // Ignore malformed UDP
                    }
                }
            } catch (_: Exception) {
                // Beacon unavailable; players can still join by Host IP
            } finally {
                runCatching { hostBroadcastSocket?.close() }
                hostBroadcastSocket = null
            }
        }, "LanHostBeacon").start()
    }

    private fun buildBeaconBytes(st: LanUiState): ByteArray = JSONObject().apply {
        put("t", "beacon")
        put("id", st.roomId)
        put("code", st.roomCode)
        put("rn", st.roomName)
        put("hn", st.players.firstOrNull { it.isHost }?.name ?: st.playerName)
        put("port", LanSecurity.TCP_GAME_PORT)
        put("pc", st.players.count { it.connected && !it.isAiControlled })
        put("pw", st.hasPassword)
        put("cat", st.config.category.id)
        put("trk", st.config.trackId)
    }.toString().toByteArray(Charsets.UTF_8)

    private fun broadcastBeacon(udp: DatagramSocket, st: LanUiState) {
        val data = buildBeaconBytes(st)
        LanSecurity.getBroadcastAddresses().forEach { addr ->
            runCatching {
                udp.send(DatagramPacket(data, data.size, addr, LanSecurity.UDP_DISCOVERY_PORT))
            }
        }
    }

    private fun sendBeaconTo(udp: DatagramSocket, st: LanUiState, addr: java.net.InetAddress, port: Int) {
        val data = buildBeaconBytes(st)
        runCatching { udp.send(DatagramPacket(data, data.size, addr, port)) }
    }

    private fun handleIncomingHostClient(sock: Socket) {
        val ip = sock.inetAddress?.hostAddress ?: "unknown"
        var assignedSlot = -1
        var conn: ClientConn? = null
        try {
            val reader = BufferedReader(InputStreamReader(sock.getInputStream(), Charsets.UTF_8))
            val writer = BufferedWriter(OutputStreamWriter(sock.getOutputStream(), Charsets.UTF_8))

            fun sendRaw(obj: JSONObject) {
                writer.write(obj.toString())
                writer.newLine()
                writer.flush()
            }

            val firstLine = reader.readLine() ?: return
            if (firstLine.length > LanSecurity.MAX_JSON_LINE_BYTES) return
            val reqObj = JSONObject(firstLine)
            val reqType = reqObj.optString("t")

            // Ultra-fast discovery handshake over TCP so rooms appear instantaneously even when UDP broadcast/multicast is blocked
            if (reqType == "probe") {
                val st = _state.value
                if (st.phase == LanPhase.LOBBY) {
                    val beacon = JSONObject().apply {
                        put("t", "beacon")
                        put("id", st.roomId)
                        put("code", st.roomCode)
                        put("rn", st.roomName)
                        put("hn", st.players.firstOrNull { it.isHost }?.name ?: st.playerName)
                        put("port", LanSecurity.TCP_GAME_PORT)
                        put("pc", st.players.count { it.connected && !it.isAiControlled })
                        put("pw", st.hasPassword)
                        put("cat", st.config.category.id)
                        put("trk", st.config.trackId)
                    }
                    sendRaw(beacon)
                }
                return
            }

            if (reqType == "reconnect") {
                val st = _state.value
                if (st.phase != LanPhase.RACING && st.phase != LanPhase.PAUSED) {
                    sendRaw(JSONObject().put("t", "reconnect_err").put("msg", "A corrida já terminou."))
                    return
                }
                if (LanSecurity.isRateLimited(ip)) {
                    sendRaw(JSONObject().put("t", "reconnect_err").put("msg", "Muitas tentativas. Aguarde alguns segundos."))
                    return
                }
                val roomId = reqObj.optString("roomId", "")
                val reqSlot = reqObj.optInt("slot", -1)
                val token = reqObj.optString("token", "")
                val expectedToken = reconnectTokens[reqSlot] ?: ""
                if (roomId != st.roomId || reqSlot !in 1 until LanSecurity.MAX_PLAYERS ||
                    !LanSecurity.verifyToken(expectedToken, token)
                ) {
                    LanSecurity.recordAuthFailure(ip)
                    sendRaw(JSONObject().put("t", "reconnect_err").put("msg", "Sessão inválida ou encerrada."))
                    return
                }
                val slotPlayer = st.players.firstOrNull { it.slotIndex == reqSlot }
                if (slotPlayer == null) {
                    sendRaw(JSONObject().put("t", "reconnect_err").put("msg", "Vaga não encontrada na corrida."))
                    return
                }
                LanSecurity.clearAuthFailures(ip)

                assignedSlot = reqSlot
                val newConn = ClientConn(reqSlot, sock, writer, ip)
                conn = newConn
                clientHandlers.put(reqSlot, newConn)?.closeNow()
                runCatching { sock.soTimeout = 15_000 }

                val notice = "${slotPlayer.name} reconectou e reassumiu o carro!"
                _state.update { cur ->
                    cur.copy(
                        players = cur.players.map {
                            if (it.slotIndex == reqSlot) it.copy(connected = true, isAiControlled = false) else it
                        },
                        statusMessage = notice
                    )
                }

                val curSt = _state.value
                val pickupTypes = runCatching { onHostGetPickupTypes() }.getOrDefault(emptyList())
                newConn.sendAsync(
                    JSONObject().apply {
                        put("t", "reconnect_ok")
                        put("slot", reqSlot)
                        put("roomId", curSt.roomId)
                        put("roomName", curSt.roomName)
                        put("cfg", LanCodec.encodeConfig(curSt.config))
                        put("players", LanCodec.encodePlayers(curSt.players))
                        put("pups", LanCodec.encodePickupTypes(pickupTypes))
                        put("paused", curSt.phase == LanPhase.PAUSED)
                        if (curSt.pausedByName != null) put("by", curSt.pausedByName) else put("by", JSONObject.NULL)
                    }
                )
                broadcastToClients(
                    JSONObject().put("t", "peer_reconnected").put("slot", reqSlot).put("msg", notice),
                    excludeSlot = reqSlot
                )
                onPlayerReconnected(reqSlot, notice)
            } else if (reqType == "join") {
                if (_state.value.phase != LanPhase.LOBBY) {
                    sendRaw(JSONObject().put("t", "join_err").put("msg", "A corrida já começou nesta sala."))
                    return
                }
                if (LanSecurity.isRateLimited(ip)) {
                    sendRaw(JSONObject().put("t", "join_err").put("msg", "Muitas tentativas. Aguarde alguns segundos."))
                    return
                }
                if (_state.value.hasPassword) {
                    val pass = reqObj.optString("pw", "")
                    if (!LanSecurity.verifyPassword(passwordSaltHex, passwordHashHex, pass)) {
                        LanSecurity.recordAuthFailure(ip)
                        sendRaw(JSONObject().put("t", "join_err").put("msg", "Senha incorreta!"))
                        return
                    }
                }
                LanSecurity.clearAuthFailures(ip)

                val slot = synchronized(this) {
                    val used = _state.value.players.map { it.slotIndex }.toSet()
                    val free = (1 until LanSecurity.MAX_PLAYERS).firstOrNull { !used.contains(it) }
                    if (free == null) -1 else {
                        val cat = _state.value.config.category
                        val fallbackCar = Catalog.getCarsByCategory(cat).firstOrNull() ?: Catalog.findCarById("fusca-1600")
                        val requestedCar = Catalog.findCarById(reqObj.optString("carId", fallbackCar.id))
                        val safeCar = if (requestedCar.category == cat) requestedCar else fallbackCar
                        val reqPal = if (reqObj.isNull("pal")) null else reqObj.optString("pal", "").ifEmpty { null }
                        val cleanName = LanSecurity.sanitizeName(reqObj.optString("name", "Jogador ${free + 1}"), "Jogador ${free + 1}")
                        val pSlot = LanPlayerSlot(
                            slotIndex = free,
                            name = cleanName,
                            carId = safeCar.id,
                            paletteId = if (requestedCar.category == cat) reqPal else null,
                            isHost = false,
                            isReady = false,
                            isAiControlled = false,
                            connected = true
                        )
                        _state.update { it.copy(players = (it.players + pSlot).sortedBy { p -> p.slotIndex }) }
                        free
                    }
                }

                if (slot < 0) {
                    sendRaw(JSONObject().put("t", "join_err").put("msg", "Sala cheia (máximo 4 jogadores)."))
                    return
                }

                assignedSlot = slot
                val rToken = LanSecurity.generateReconnectTokenHex()
                reconnectTokens[slot] = rToken
                val newConn = ClientConn(slot, sock, writer, ip)
                conn = newConn
                clientHandlers.put(slot, newConn)?.closeNow()
                runCatching { sock.soTimeout = 15_000 }

                val curSt = _state.value
                newConn.sendAsync(
                    JSONObject().apply {
                        put("t", "join_ok")
                        put("slot", slot)
                        put("token", rToken)
                        put("roomId", curSt.roomId)
                        put("roomCode", curSt.roomCode)
                        put("roomName", curSt.roomName)
                        put("cfg", LanCodec.encodeConfig(curSt.config))
                        put("players", LanCodec.encodePlayers(curSt.players))
                    }
                )
                broadcastLobbyState()
            } else {
                return
            }

            while (running.get() && _state.value.role == LanRole.HOST) {
                val line = try {
                    reader.readLine()
                } catch (_: SocketTimeoutException) {
                    // Timeout waiting for ping/input from client -> peer dropped
                    break
                } ?: break
                if (line.length > LanSecurity.MAX_JSON_LINE_BYTES) continue
                val msg = runCatching { JSONObject(line) }.getOrNull() ?: continue
                handleHostMessageFromClient(assignedSlot, msg)
            }
        } catch (_: Exception) {
            // Peer disconnected
        } finally {
            val activeConn = conn
            if (assignedSlot > 0 && activeConn != null) {
                if (clientHandlers.remove(assignedSlot, activeConn)) {
                    activeConn.closeNow()
                    handlePeerDisconnectedOnHost(assignedSlot, explicitLeave = false)
                } else {
                    activeConn.closeNow()
                }
            } else {
                runCatching { sock.close() }
            }
        }
    }

    private fun refreshHostPingState() {
        val activeSlots = _state.value.players
            .filter { !it.isHost && it.connected && !it.isAiControlled }
            .map { it.slotIndex }
            .toSet()
        peerPingMs.keys.retainAll(activeSlots)
        val worst = peerPingMs.values.maxOrNull() ?: -1
        if (_state.value.pingMs != worst) {
            _state.update { it.copy(pingMs = worst) }
        }
    }

    private fun updateClientPing(sampleMs: Int) {
        val cur = _state.value.pingMs
        val smoothed = if (cur < 0) sampleMs else kotlin.math.round(cur * 0.55f + sampleMs * 0.45f).toInt()
        _state.update { it.copy(pingMs = smoothed.coerceIn(0, 9999)) }
    }

    private fun handleHostMessageFromClient(slot: Int, msg: JSONObject) {
        when (msg.optString("t")) {
            "ping" -> {
                if (msg.has("ts")) {
                    val ts = msg.optLong("ts", -1L)
                    if (ts > 0L) {
                        clientHandlers[slot]?.sendAsync(JSONObject().put("t", "pong").put("ts", ts))
                    }
                }
            }
            "pong" -> {
                val ts = msg.optLong("ts", -1L)
                if (ts > 0L) {
                    val rtt = (SystemClock.elapsedRealtime() - ts).coerceIn(0L, 9999L).toInt()
                    val prev = peerPingMs[slot]
                    peerPingMs[slot] = if (prev == null || prev < 0) rtt else kotlin.math.round(prev * 0.55f + rtt * 0.45f).toInt()
                    refreshHostPingState()
                }
            }
            "select_car" -> {
                if (_state.value.phase != LanPhase.LOBBY) return
                val cat = _state.value.config.category
                val requested = Catalog.findCarById(msg.optString("carId", ""))
                if (requested.category != cat) return
                val pal = if (msg.isNull("pal")) null else msg.optString("pal", "").ifEmpty { null }
                _state.update { st ->
                    st.copy(
                        players = st.players.map {
                            if (it.slotIndex == slot) it.copy(carId = requested.id, paletteId = pal) else it
                        }
                    )
                }
                broadcastLobbyState()
            }
            "ready" -> {
                if (_state.value.phase != LanPhase.LOBBY) return
                val ready = msg.optBoolean("r", false)
                _state.update { st ->
                    st.copy(
                        players = st.players.map {
                            if (it.slotIndex == slot) it.copy(isReady = ready) else it
                        }
                    )
                }
                broadcastLobbyState()
            }
            "input" -> {
                if (_state.value.phase != LanPhase.RACING) return
                onRemoteInput(slot, LanCodec.decodeInput(msg))
            }
            "pup_slot" -> {
                if (_state.value.phase != LanPhase.RACING) return
                val pupSlot = msg.optInt("s", 0).coerceIn(0, 2)
                onRemotePowerUpAction(slot, "slot", pupSlot, null)
            }
            "pup_fire" -> {
                if (_state.value.phase != LanPhase.RACING) return
                val pupSlot = msg.optInt("s", 0).coerceIn(0, 2)
                val back = if (msg.has("tb")) msg.optBoolean("tb") else null
                onRemotePowerUpAction(slot, "fire", pupSlot, back)
            }
            "pup_drop" -> {
                if (_state.value.phase != LanPhase.RACING) return
                val pupSlot = msg.optInt("s", 0).coerceIn(0, 2)
                onRemotePowerUpAction(slot, "drop", pupSlot, null)
            }
            "pause_req" -> {
                val st = _state.value
                if (st.phase == LanPhase.RACING) {
                    val pName = st.players.firstOrNull { it.slotIndex == slot }?.name ?: "Jogador"
                    setHostPaused(true, pName)
                }
            }
            "resume_req" -> {
                if (_state.value.phase == LanPhase.PAUSED) {
                    setHostPaused(false, null)
                }
            }
            "leave_race" -> {
                reconnectTokens.remove(slot)
                clientHandlers.remove(slot)?.closeNow()
                handlePeerDisconnectedOnHost(slot, explicitLeave = true)
            }
            "leave_lobby" -> {
                reconnectTokens.remove(slot)
                clientHandlers.remove(slot)?.closeNow()
                handlePeerDisconnectedOnHost(slot, explicitLeave = true)
            }
        }
    }

    private fun handlePeerDisconnectedOnHost(slot: Int, explicitLeave: Boolean = false) {
        val st = _state.value
        val player = st.players.firstOrNull { it.slotIndex == slot } ?: return
        if (st.phase == LanPhase.LOBBY) {
            reconnectTokens.remove(slot)
            peerPingMs.remove(slot)
            _state.update { cur ->
                val remaining = cur.players.filterNot { it.slotIndex == slot }
                val hasPeers = remaining.any { !it.isHost && it.connected && !it.isAiControlled }
                cur.copy(players = remaining, pingMs = if (hasPeers) cur.pingMs else -1)
            }
            refreshHostPingState()
            broadcastLobbyState()
        } else if (st.phase == LanPhase.RACING || st.phase == LanPhase.PAUSED) {
            clientUdpEndpoints.remove(slot)
            lastClientUdpSeq.remove(slot)
            lastClientUdpSeenMs.remove(slot)
            lastTcpFallbackMs.remove(slot)
            if (!player.connected && player.isAiControlled) return
            if (explicitLeave) {
                reconnectTokens.remove(slot)
            }
            val notice = if (explicitLeave) {
                "${player.name} saiu — IA assumiu o carro!"
            } else {
                "${player.name} desconectou — IA assumiu o carro!"
            }
            peerPingMs.remove(slot)
            _state.update { cur ->
                val updated = cur.players.map {
                    if (it.slotIndex == slot) it.copy(connected = false, isAiControlled = true) else it
                }
                val hasPeers = updated.any { !it.isHost && it.connected && !it.isAiControlled }
                cur.copy(
                    players = updated,
                    statusMessage = notice,
                    pingMs = if (hasPeers) cur.pingMs else -1
                )
            }
            refreshHostPingState()
            broadcastToClients(
                JSONObject().put("t", "peer_ai").put("slot", slot).put("msg", notice)
            )
            onPlayerLeftToAi(slot, notice)
        }
    }

    fun updateHostConfig(newConfig: LanRoomConfig) {
        if (_state.value.role != LanRole.HOST || _state.value.phase != LanPhase.LOBBY) return
        val classChanged = newConfig.category != _state.value.config.category
        val fallbackCar = Catalog.getCarsByCategory(newConfig.category).first()
        _state.update { st ->
            val updatedPlayers = st.players.map { p ->
                if (classChanged) {
                    val existing = Catalog.findCarById(p.carId)
                    val safeCarId = if (existing.category == newConfig.category) existing.id else fallbackCar.id
                    p.copy(
                        carId = safeCarId,
                        paletteId = if (safeCarId == p.carId) p.paletteId else null,
                        isReady = p.isHost
                    )
                } else p
            }
            st.copy(config = newConfig, players = updatedPlayers)
        }
        broadcastLobbyState()
    }

    fun kickPlayer(slotIndex: Int) {
        if (_state.value.role != LanRole.HOST || _state.value.phase != LanPhase.LOBBY) return
        if (slotIndex <= 0) return
        reconnectTokens.remove(slotIndex)
        clientUdpEndpoints.remove(slotIndex)
        lastClientUdpSeq.remove(slotIndex)
        lastClientUdpSeenMs.remove(slotIndex)
        lastTcpFallbackMs.remove(slotIndex)
        peerPingMs.remove(slotIndex)
        clientHandlers.remove(slotIndex)?.sendAndClose(
            JSONObject().put("t", "kicked").put("msg", "O líder removeu você da sala.")
        )
        _state.update { st ->
            val remaining = st.players.filterNot { it.slotIndex == slotIndex }
            val hasPeers = remaining.any { !it.isHost && it.connected && !it.isAiControlled }
            st.copy(players = remaining, pingMs = if (hasPeers) st.pingMs else -1)
        }
        refreshHostPingState()
        broadcastLobbyState()
    }

    fun hostStartRace() {
        val st = _state.value
        if (st.role != LanRole.HOST || st.phase != LanPhase.LOBBY) return
        if (!st.allClientsReady) return
        lastClientUdpSeq.clear()
        lastTcpFallbackMs.clear()
        unregisterNsdService()
        _state.update { it.copy(phase = LanPhase.RACING, pausedByName = null, statusMessage = null) }
        val pickupTypes = onHostStartRace(st.config, st.players)
        val startJson = JSONObject().apply {
            put("t", "start")
            put("cfg", LanCodec.encodeConfig(st.config))
            put("players", LanCodec.encodePlayers(st.players))
            put("pups", LanCodec.encodePickupTypes(pickupTypes))
        }
        broadcastToClients(startJson)
    }

    fun recordHostRaceWinner(slotIndex: Int) {
        val st = _state.value
        if (st.role != LanRole.HOST || slotIndex < 0) return
        _state.update { cur ->
            cur.copy(
                players = cur.players.map { p ->
                    if (p.slotIndex == slotIndex) p.copy(wins = p.wins + 1) else p
                }
            )
        }
        if (_state.value.phase == LanPhase.LOBBY) {
            broadcastLobbyState()
        }
    }

    fun notifyHostRaceFinished() {
        val st = _state.value
        if (st.role != LanRole.HOST) return
        if (st.phase == LanPhase.RACING || st.phase == LanPhase.PAUSED) {
            _state.update { it.copy(phase = LanPhase.FINISHED, pausedByName = null) }
        }
    }

    fun returnToLobbyFromRace() {
        val st = _state.value
        if (st.role != LanRole.HOST) return
        lastClientUdpSeq.clear()
        lastTcpFallbackMs.clear()
        val activePlayers = st.players
            .filter { it.isHost || it.connected }
            .map { it.copy(isReady = it.isHost, isAiControlled = false) }
        val nextMsg = "Todos de volta à sala! Escolham seus carros e cliquem em PRONTO."
        _state.update {
            it.copy(
                phase = LanPhase.LOBBY,
                players = activePlayers,
                pausedByName = null,
                statusMessage = nextMsg,
                errorMessage = null
            )
        }
        val cur = _state.value
        broadcastToClients(
            JSONObject().apply {
                put("t", "return_lobby")
                put("roomName", cur.roomName)
                put("cfg", LanCodec.encodeConfig(cur.config))
                put("players", LanCodec.encodePlayers(cur.players))
                put("msg", nextMsg)
            }
        )
        registerNsdService(cur)
    }

    fun setHostPaused(paused: Boolean, byName: String?) {
        val st = _state.value
        if (st.role != LanRole.HOST) return
        val nextPhase = if (paused) LanPhase.PAUSED else LanPhase.RACING
        _state.update { it.copy(phase = nextPhase, pausedByName = if (paused) byName else null) }
        broadcastToClients(
            JSONObject().apply {
                put("t", "pause")
                put("p", paused)
                if (paused && byName != null) put("by", byName) else put("by", JSONObject.NULL)
            }
        )
        onPauseChanged(paused, if (paused) byName else null)
    }

    fun broadcastRaceSnapshot(snapshot: LanRaceSnapshot, includeWorld: Boolean = true) {
        if (_state.value.role != LanRole.HOST || clientHandlers.isEmpty()) return
        val udpSock = hostGameUdpSocket
        val binaryPose = if (!includeWorld && udpSock != null) LanCodec.encodeBinaryPose(snapshot) else null
        val hasFeed = includeWorld && snapshot.feedEvents.isNotEmpty()
        val now = System.currentTimeMillis()
        var cachedJson: JSONObject? = null
        fun json(): JSONObject {
            val c = cachedJson
            if (c != null) return c
            val built = LanCodec.encodeRaceSnapshot(snapshot, includeWorld = includeWorld)
            cachedJson = built
            return built
        }
        clientHandlers.values.forEach { conn ->
            val slot = conn.slotIndex
            val ep = clientUdpEndpoints[slot]
            val seenMs = lastClientUdpSeenMs[slot] ?: 0L
            val udpAlive = ep != null && (now - seenMs) <= 3_500L
            if (udpAlive && udpSock != null && binaryPose != null) {
                // Coalesced non-blocking single-MTU binary UDP pose frame (~542 bytes, zero fragmentation!)
                pendingHostUdpPoses.offer(
                    PendingUdpPose(
                        slot = slot,
                        conn = conn,
                        bytes = binaryPose,
                        ep = ep,
                        fallbackJson = { json() }
                    )
                )
                // Keep queue bounded so stale pose packets never pile up on Wi-Fi hiccups
                val maxQueued = (clientHandlers.size * 2).coerceAtLeast(4)
                while (pendingHostUdpPoses.size > maxQueued) {
                    pendingHostUdpPoses.poll()
                }
                hostUdpSendSignal.trySend(Unit)
            } else if (udpAlive && includeWorld) {
                // World/events packet over TCP so fragmented Wi-Fi frames never drop mines/feed/banners
                conn.sendSnapshotAsync(json())
            } else {
                // Fallback low-rate TCP (~4Hz) until client UDP endpoint is established
                val lastTcp = lastTcpFallbackMs[slot] ?: 0L
                if (hasFeed || includeWorld || (now - lastTcp) >= 220L) {
                    lastTcpFallbackMs[slot] = now
                    conn.sendSnapshotAsync(json())
                }
            }
        }
    }

    private fun startHostGameUdpLoop() {
        runCatching { hostGameUdpSocket?.close() }
        hostGameUdpSocket = null
        hostUdpSendJob?.cancel()
        pendingHostUdpPoses.clear()
        hostUdpSendJob = netIoScope.launch(Dispatchers.IO) {
            while (isActive && running.get()) {
                hostUdpSendSignal.receiveCatching().getOrNull() ?: break
                while (isActive && running.get()) {
                    val item = pendingHostUdpPoses.poll() ?: break
                    val sock = hostGameUdpSocket ?: continue
                    runCatching {
                        sock.send(DatagramPacket(item.bytes, item.bytes.size, item.ep.address, item.ep.port))
                    }.onFailure {
                        item.conn.sendSnapshotAsync(item.fallbackJson())
                    }
                }
            }
        }
        Thread({
            try {
                val udp = DatagramSocket(null).apply {
                    reuseAddress = true
                    receiveBufferSize = 65_536
                    sendBufferSize = 65_536
                    runCatching { trafficClass = 0xB8 } // DSCP EF low-latency Wi-Fi WMM AC_VO/AC_VI
                    bind(InetSocketAddress(LanSecurity.UDP_GAME_PORT))
                    soTimeout = 500
                }
                hostGameUdpSocket = udp
                val buf = ByteArray(4096)
                while (running.get() && _state.value.role == LanRole.HOST) {
                    try {
                        val pkt = DatagramPacket(buf, buf.size)
                        udp.receive(pkt)
                        if (pkt.length <= 0 || pkt.length > 4096) continue
                        val senderIp = pkt.address?.hostAddress ?: continue
                        if (LanCodec.isBinaryInputPacket(pkt.data, pkt.length)) {
                            val bin = LanCodec.decodeBinaryInput(pkt.data, pkt.length) ?: continue
                            val slot = bin.slot
                            if (slot !in 1 until LanSecurity.MAX_PLAYERS) continue
                            val activeConn = clientHandlers[slot] ?: continue
                            if (activeConn.ip != senderIp) continue
                            val expectedToken = reconnectTokens[slot] ?: continue
                            if (!LanSecurity.verifyToken(expectedToken, bin.tokenHex)) continue
                            clientUdpEndpoints[slot] = InetSocketAddress(pkt.address, pkt.port)
                            lastClientUdpSeenMs[slot] = System.currentTimeMillis()
                            if (_state.value.phase == LanPhase.RACING && bin.seq > 0L) {
                                val prevSeq = lastClientUdpSeq[slot] ?: 0L
                                if (bin.seq > prevSeq) {
                                    lastClientUdpSeq[slot] = bin.seq
                                    onRemoteInput(slot, bin.input)
                                }
                            }
                            continue
                        }
                        val text = String(pkt.data, 0, pkt.length, Charsets.UTF_8)
                        val msg = runCatching { JSONObject(text) }.getOrNull() ?: continue
                        if (msg.optString("t") != "u_in") continue
                        val slot = msg.optInt("sl", -1)
                        if (slot !in 1 until LanSecurity.MAX_PLAYERS) continue
                        val activeConn = clientHandlers[slot] ?: continue
                        if (activeConn.ip != senderIp) continue
                        val expectedToken = reconnectTokens[slot] ?: continue
                        val providedToken = msg.optString("tk", "")
                        if (!LanSecurity.verifyToken(expectedToken, providedToken)) continue

                        val seq = msg.optLong("sq", 0L)
                        clientUdpEndpoints[slot] = InetSocketAddress(pkt.address, pkt.port)
                        lastClientUdpSeenMs[slot] = System.currentTimeMillis()
                        if (_state.value.phase == LanPhase.RACING && seq > 0L) {
                            val prevSeq = lastClientUdpSeq[slot] ?: 0L
                            if (seq > prevSeq) {
                                lastClientUdpSeq[slot] = seq
                                onRemoteInput(slot, LanCodec.decodeInput(msg))
                            }
                        }
                    } catch (_: SocketTimeoutException) {
                        // Normal
                    } catch (_: Exception) {
                        // Ignore malformed UDP game packets
                    }
                }
            } catch (_: Exception) {
                // UDP game port unavailable; host falls back seamlessly to TCP snapshots
            } finally {
                runCatching { hostGameUdpSocket?.close() }
                hostGameUdpSocket = null
            }
        }, "LanHostUdpRecv").apply { isDaemon = true }.start()
    }

    fun disbandRoom(reason: String = "O líder encerrou a sala.") {
        if (_state.value.role == LanRole.HOST) {
            val closedJson = JSONObject().put("t", "closed").put("msg", reason)
            val handlers = clientHandlers.values.toList()
            clientHandlers.clear()
            handlers.forEach { it.sendAndClose(closedJson) }
        }
        reconnectTokens.clear()
        clearSavedReconnect()
        stopAllSockets(closeHostHandlers = false)
        _state.update {
            LanUiState(
                localIp = LanSecurity.getLocalWifiIp(context),
                playerName = it.playerName,
                statusMessage = null
            )
        }
        onRoomClosed(reason)
    }

    private fun broadcastLobbyState() {
        val st = _state.value
        broadcastToClients(
            JSONObject().apply {
                put("t", "lobby")
                put("roomName", st.roomName)
                put("cfg", LanCodec.encodeConfig(st.config))
                put("players", LanCodec.encodePlayers(st.players))
            }
        )
    }

    private fun broadcastToClients(obj: JSONObject, excludeSlot: Int = -1) {
        clientHandlers.values.forEach { conn ->
            if (conn.slotIndex != excludeSlot) {
                conn.sendAsync(obj)
            }
        }
    }

    // --- Client Join, Reconnect & Control ---

    /**
     * Procura uma sala pelo código curto de 4 caracteres no Wi-Fi/Hotspot local (instantâneo se já descoberta).
     * Pronto para aceitar sinalização externa (Firebase/SignalingProvider) futuramente.
     */
    fun joinRoomByCode(
        rawCode: String,
        playerName: String,
        password: String,
        carId: String,
        paletteId: String?
    ) {
        val code = rawCode.trim().uppercase()
        if (code.length != 4) {
            _state.update { it.copy(errorMessage = "Digite o código de 4 caracteres (ex.: AB12).") }
            return
        }
        val immediate = discoveredMap.values.firstOrNull { it.roomCode.equals(code, ignoreCase = true) }
        if (immediate != null) {
            joinRoom(immediate.hostIp, immediate.tcpPort, playerName, password, carId, paletteId)
            return
        }
        if (!_state.value.isScanning) {
            startScanning()
        }
        val myGen = clientSessionGen.incrementAndGet()
        _state.update { it.copy(statusMessage = "Buscando sala $code...", errorMessage = null) }
        Thread({
            try {
                var match: LanDiscoveredRoom? = null
                for (attempt in 0 until 24) {
                    if (clientSessionGen.get() != myGen || _state.value.phase != LanPhase.BROWSER) return@Thread
                    match = discoveredMap.values.firstOrNull { it.roomCode.equals(code, ignoreCase = true) }
                    if (match != null) break
                    try {
                        Thread.sleep(150L)
                    } catch (_: InterruptedException) {
                        return@Thread
                    }
                }
                if (clientSessionGen.get() != myGen) return@Thread
                if (match != null) {
                    joinRoom(match.hostIp, match.tcpPort, playerName, password, carId, paletteId)
                } else {
                    _state.update {
                        it.copy(
                            statusMessage = null,
                            errorMessage = "Sala $code não encontrada no Wi-Fi/Hotspot."
                        )
                    }
                }
            } catch (t: Throwable) {
                if (clientSessionGen.get() == myGen) {
                    _state.update {
                        it.copy(
                            statusMessage = null,
                            errorMessage = "Erro ao buscar sala: ${t.javaClass.simpleName}: ${t.localizedMessage ?: "tente pelo IP"}."
                        )
                    }
                }
            }
        }, "LanJoinByCode").apply { isDaemon = true }.start()
    }

    fun joinRoom(
        hostIp: String,
        tcpPort: Int = LanSecurity.TCP_GAME_PORT,
        playerName: String,
        password: String,
        initialCarId: String = "fusca-1600",
        initialPaletteId: String? = null
    ) {
        val trimmedIp = hostIp.trim().substringBefore("%")
        val safePort = if (tcpPort in 1..65535) tcpPort else LanSecurity.TCP_GAME_PORT
        if (trimmedIp.isEmpty()) {
            _state.update { it.copy(errorMessage = "Informe o IP da sala na rede Wi-Fi.") }
            return
        }
        stopAllSockets()
        clearSavedReconnect()
        val myGen = clientSessionGen.incrementAndGet()
        running.set(true)
        val cleanName = LanSecurity.sanitizeName(playerName, LanSecurity.getOrCreateDefaultPlayerName(context))
        LanSecurity.savePlayerName(context, cleanName)
        acquireMulticastLock()
        savedReconnectPlayerName = cleanName
        _state.update {
            it.copy(
                playerName = cleanName,
                statusMessage = "Conectando em $trimmedIp...",
                errorMessage = null,
                isScanning = false,
                canReconnect = false,
                isReconnecting = false,
                reconnectError = null
            )
        }

        Thread({
            try {
                val targetAddr = LanSecurity.parseIpv4Address(trimmedIp) ?: InetAddress.getByName(trimmedIp)
                val sock = Socket()
                sock.connect(InetSocketAddress(targetAddr, safePort), 4000)
                sock.tcpNoDelay = true
                runCatching { sock.trafficClass = 0x10 }
                sock.keepAlive = true
                sock.soTimeout = 10_000
                val reader = BufferedReader(InputStreamReader(sock.getInputStream(), Charsets.UTF_8))
                val writer = BufferedWriter(OutputStreamWriter(sock.getOutputStream(), Charsets.UTF_8))
                if (clientSessionGen.get() != myGen || !running.get()) {
                    runCatching { sock.close() }
                    return@Thread
                }
                clientSocket = sock
                clientWriter = writer

                val joinReq = JSONObject().apply {
                    put("t", "join")
                    put("name", cleanName)
                    put("pw", password)
                    put("carId", initialCarId)
                    if (initialPaletteId != null) put("pal", initialPaletteId) else put("pal", JSONObject.NULL)
                }
                sendClientJson(joinReq)

                val firstLine = reader.readLine() ?: throw IllegalStateException("Sem resposta da sala.")
                if (firstLine.length > LanSecurity.MAX_JSON_LINE_BYTES) throw IllegalStateException("Resposta inválida.")
                val resp = JSONObject(firstLine)
                if (resp.optString("t") != "join_ok") {
                    val errMsg = resp.optString("msg", "Não foi possível entrar na sala.")
                    runCatching { sock.close() }
                    if (clientSessionGen.get() == myGen) {
                        _state.update {
                            it.copy(role = LanRole.NONE, phase = LanPhase.BROWSER, errorMessage = errMsg, statusMessage = null)
                        }
                    }
                    return@Thread
                }

                val slot = resp.optInt("slot", 1)
                val token = resp.optString("token", "")
                val roomId = resp.optString("roomId", "")
                val roomCode = resp.optString("roomCode", roomId.take(4)).uppercase()
                val roomName = resp.optString("roomName", "Sala LAN")
                val cfg = LanCodec.decodeConfig(resp.optJSONObject("cfg") ?: JSONObject())
                val players = LanCodec.decodePlayers(resp.optJSONArray("players"))

                savedReconnectIp = trimmedIp
                savedReconnectPort = safePort
                savedReconnectRoomId = roomId
                savedReconnectRoomName = roomName
                savedReconnectSlot = slot
                savedReconnectToken = token

                runCatching { sock.soTimeout = 8_000 }
                if (clientSessionGen.get() != myGen || !running.get()) {
                    runCatching { sock.close() }
                    return@Thread
                }
                _state.update {
                    it.copy(
                        role = LanRole.CLIENT,
                        phase = LanPhase.LOBBY,
                        localPlayerIndex = slot,
                        roomId = roomId,
                        roomCode = roomCode,
                        roomName = roomName,
                        config = cfg,
                        players = players,
                        statusMessage = "Conectado! Escolha seu carro e clique em PRONTO.",
                        errorMessage = null,
                        canReconnect = false,
                        isReconnecting = false,
                        reconnectHostIp = trimmedIp,
                        reconnectTcpPort = safePort,
                        reconnectError = null
                    )
                }
                startClientHeartbeat(myGen)
                startClientGameUdpLoop(trimmedIp, LanSecurity.UDP_GAME_PORT, myGen)

                runClientReadLoop(reader, myGen, cleanName)
            } catch (t: Throwable) {
                if (clientSessionGen.get() == myGen) {
                    stopAllSockets()
                    _state.update {
                        it.copy(
                            role = LanRole.NONE,
                            phase = LanPhase.BROWSER,
                            statusMessage = null,
                            errorMessage = "Falha ao conectar (${t.javaClass.simpleName}): ${t.localizedMessage ?: "verifique o Wi-Fi"}."
                        )
                    }
                }
            }
        }, "LanClientConn").start()
    }

    fun attemptReconnect() {
        val ip = savedReconnectIp
        val port = savedReconnectPort
        val roomId = savedReconnectRoomId
        val slot = savedReconnectSlot
        val token = savedReconnectToken
        val name = savedReconnectPlayerName
        if (ip.isEmpty() || roomId.isEmpty() || slot <= 0 || token.isEmpty()) {
            _state.update { it.copy(reconnectError = "Dados de reconexão indisponíveis.", isReconnecting = false) }
            return
        }
        stopAllSockets()
        val myGen = clientSessionGen.incrementAndGet()
        running.set(true)
        _state.update {
            it.copy(
                isReconnecting = true,
                reconnectError = null,
                statusMessage = "Tentando reconectar em $ip..."
            )
        }

        Thread({
            try {
                val sock = Socket()
                sock.connect(InetSocketAddress(ip, port), 4000)
                sock.tcpNoDelay = true
                runCatching { sock.trafficClass = 0x10 }
                sock.keepAlive = true
                sock.soTimeout = 6_000
                val reader = BufferedReader(InputStreamReader(sock.getInputStream(), Charsets.UTF_8))
                val writer = BufferedWriter(OutputStreamWriter(sock.getOutputStream(), Charsets.UTF_8))
                if (clientSessionGen.get() != myGen || !running.get()) {
                    runCatching { sock.close() }
                    return@Thread
                }
                clientSocket = sock
                clientWriter = writer

                val req = JSONObject().apply {
                    put("t", "reconnect")
                    put("roomId", roomId)
                    put("slot", slot)
                    put("token", token)
                    put("name", name)
                }
                sendClientJson(req)

                val firstLine = reader.readLine() ?: throw IllegalStateException("Sem resposta da sala.")
                if (firstLine.length > LanSecurity.MAX_JSON_LINE_BYTES) throw IllegalStateException("Resposta inválida.")
                val resp = JSONObject(firstLine)
                if (resp.optString("t") != "reconnect_ok") {
                    val err = resp.optString("msg", "Não foi possível reconectar.")
                    runCatching { sock.close() }
                    if (clientSessionGen.get() == myGen) {
                        _state.update { it.copy(isReconnecting = false, reconnectError = err, statusMessage = null) }
                    }
                    return@Thread
                }

                val rSlot = resp.optInt("slot", slot)
                val cfg = LanCodec.decodeConfig(resp.optJSONObject("cfg") ?: JSONObject())
                val players = LanCodec.decodePlayers(resp.optJSONArray("players"))
                val pickupTypes = LanCodec.decodePickupTypes(resp.optJSONArray("pups"))
                val paused = resp.optBoolean("paused", false)
                val pausedBy = if (resp.isNull("by")) null else resp.optString("by", "").ifEmpty { null }
                val notice = "Reconectado! Você reassumiu o controle do carro."

                if (clientSessionGen.get() != myGen || !running.get()) {
                    runCatching { sock.close() }
                    return@Thread
                }

                runCatching { sock.soTimeout = 8_000 }
                _state.update {
                    it.copy(
                        role = LanRole.CLIENT,
                        phase = if (paused) LanPhase.PAUSED else LanPhase.RACING,
                        localPlayerIndex = rSlot,
                        roomName = resp.optString("roomName", it.roomName),
                        config = cfg,
                        players = players,
                        pausedByName = if (paused) pausedBy else null,
                        canReconnect = false,
                        isReconnecting = false,
                        reconnectError = null,
                        statusMessage = notice,
                        errorMessage = null
                    )
                }

                startClientHeartbeat(myGen)
                startClientGameUdpLoop(ip, LanSecurity.UDP_GAME_PORT, myGen)

                onClientReconnected(rSlot, cfg, players, paused, pausedBy, notice, pickupTypes)
                runClientReadLoop(reader, myGen, name)
            } catch (t: Throwable) {
                if (clientSessionGen.get() == myGen) {
                    stopAllSockets()
                    _state.update {
                        it.copy(
                            role = LanRole.NONE,
                            isReconnecting = false,
                            canReconnect = true,
                            reconnectError = "Falha ao reconectar (${t.javaClass.simpleName}): ${t.localizedMessage ?: "verifique o Wi-Fi"}."
                        )
                    }
                }
            }
        }, "LanClientReconnect").start()
    }

    fun abandonReconnect() {
        clientSessionGen.incrementAndGet()
        stopAllSockets()
        clearSavedReconnect()
        _state.update {
            LanUiState(
                localIp = LanSecurity.getLocalWifiIp(context),
                playerName = it.playerName
            )
        }
    }

    private fun startClientHeartbeat(myGen: Long) {
        val old = synchronized(clientExecLock) {
            clientHeartbeatExec.also { clientHeartbeatExec = null }
        }
        runCatching { old?.shutdownNow() }
        val sched = Executors.newSingleThreadScheduledExecutor { r ->
            Thread(r, "LanClientHeartbeat").apply { isDaemon = true }
        }
        synchronized(clientExecLock) {
            if (clientSessionGen.get() != myGen || !running.get()) {
                runCatching { sched.shutdownNow() }
                return
            }
            clientHeartbeatExec = sched
        }
        runCatching {
            sched.scheduleAtFixedRate({
                try {
                    if (running.get() && clientSessionGen.get() == myGen && _state.value.role == LanRole.CLIENT) {
                        val phase = _state.value.phase
                        // Send timestamped ping across all connected phases for real RTT signal bar
                        sendClientJsonAsync(JSONObject().put("t", "ping").put("ts", SystemClock.elapsedRealtime()))
                        // Keep NAT/ephemeral UDP endpoint registered with Host during lobby & race
                        if (phase == LanPhase.LOBBY || phase == LanPhase.RACING || phase == LanPhase.PAUSED) {
                            sendClientUdpPing()
                        }
                    }
                } catch (_: Throwable) {
                    // Keep heartbeat alive across transient errors
                }
            }, 150L, 1000L, TimeUnit.MILLISECONDS)
        }
    }

    private fun startClientGameUdpLoop(hostIp: String, udpPort: Int, myGen: Long) {
        runCatching { clientGameUdpSocket?.close() }
        clientGameUdpSocket = null
        clientUdpSendJob?.cancel()
        latestClientUdpInput.set(null)
        clientUdpSendJob = netIoScope.launch(Dispatchers.IO) {
            while (isActive && running.get() && clientSessionGen.get() == myGen) {
                clientUdpSendSignal.receiveCatching().getOrNull() ?: break
                val item = latestClientUdpInput.getAndSet(null) ?: continue
                val sock = clientGameUdpSocket ?: continue
                runCatching {
                    val bytes = LanCodec.encodeBinaryInput(item.slot, item.token, item.seq, item.input)
                    sock.send(DatagramPacket(bytes, bytes.size))
                }.onFailure {
                    sendClientJsonAsync(LanCodec.encodeInput(item.input))
                }
            }
        }
        lastHostUdpSeq.set(0L)
        lastHostUdpRecvMs.set(0L)
        clientUdpSeq.set(0L)
        Thread({
            try {
                val hostAddr = LanSecurity.parseIpv4Address(hostIp) ?: InetAddress.getByName(hostIp)
                val udp = DatagramSocket(null).apply {
                    reuseAddress = true
                    receiveBufferSize = 65_536
                    sendBufferSize = 65_536
                    runCatching { trafficClass = 0xB8 } // DSCP EF low-latency
                    bind(InetSocketAddress(0))
                    connect(hostAddr, udpPort)
                    soTimeout = 500
                }
                if (clientSessionGen.get() != myGen || !running.get()) {
                    runCatching { udp.close() }
                    return@Thread
                }
                clientGameUdpSocket = udp
                // Immediately register client's ephemeral UDP port with Host
                sendClientUdpPing()
                val buf = ByteArray(2048)
                while (running.get() && clientSessionGen.get() == myGen && _state.value.role == LanRole.CLIENT) {
                    try {
                        val pkt = DatagramPacket(buf, buf.size)
                        udp.receive(pkt)
                        if (pkt.length <= 0 || pkt.length > 2048) continue
                        if (LanCodec.isBinaryPosePacket(pkt.data, pkt.length)) {
                            val pose = LanCodec.decodeBinaryPose(pkt.data, pkt.length) ?: continue
                            val prev = lastHostUdpSeq.get()
                            if (pose.seq > prev) {
                                lastHostUdpSeq.set(pose.seq)
                                lastHostUdpRecvMs.set(System.currentTimeMillis())
                                if (pose.phase == com.example.combatroad.model.GamePhase.GAMEOVER) {
                                    _state.update { it.copy(phase = LanPhase.FINISHED, pausedByName = null) }
                                }
                                onBinaryPose(pose)
                            }
                        } else {
                            val text = String(pkt.data, 0, pkt.length, Charsets.UTF_8)
                            val msg = runCatching { JSONObject(text) }.getOrNull() ?: continue
                            if (msg.optString("t") != "state") continue
                            val snap = LanCodec.decodeRaceSnapshot(msg)
                            val prev = lastHostUdpSeq.get()
                            if (snap.seq > prev) {
                                lastHostUdpSeq.set(snap.seq)
                                lastHostUdpRecvMs.set(System.currentTimeMillis())
                                if (snap.phase == com.example.combatroad.model.GamePhase.GAMEOVER) {
                                    _state.update { it.copy(phase = LanPhase.FINISHED, pausedByName = null) }
                                }
                                onRaceSnapshot(snap)
                            }
                        }
                    } catch (_: SocketTimeoutException) {
                        // Normal
                    } catch (_: Throwable) {
                        // Ignore malformed UDP snapshot
                    }
                }
            } catch (_: Throwable) {
                // UDP unavailable; TCP fallback remains active
            } finally {
                runCatching { clientGameUdpSocket?.close() }
                if (clientSessionGen.get() == myGen) {
                    clientGameUdpSocket = null
                }
            }
        }, "LanClientUdpRecv").apply { isDaemon = true }.start()
    }

    private fun getOrCreateClientUdpSendExec(): ExecutorService? = synchronized(clientExecLock) {
        if (!running.get()) return null
        clientUdpSendExec?.takeIf { !it.isShutdown } ?: Executors.newSingleThreadExecutor { r ->
            Thread(r, "LanClientUdpSend").apply { isDaemon = true }
        }.also { clientUdpSendExec = it }
    }

    private fun getOrCreateClientSendExec(): ExecutorService? = synchronized(clientExecLock) {
        if (!running.get()) return null
        clientSendExecutor?.takeIf { !it.isShutdown } ?: Executors.newSingleThreadExecutor { r ->
            Thread(r, "LanClientSend").apply { isDaemon = true }
        }.also { clientSendExecutor = it }
    }

    private fun sendClientUdpPing() {
        val sock = clientGameUdpSocket ?: return
        val slot = savedReconnectSlot
        val token = savedReconnectToken
        if (slot <= 0 || token.isEmpty()) return
        val exec = getOrCreateClientUdpSendExec() ?: return
        runCatching {
            exec.execute {
                runCatching {
                    val payload = LanCodec.encodeBinaryInput(slot, token, 0L, LanInputFrame())
                    sock.send(DatagramPacket(payload, payload.size))
                }
            }
        }
    }

    private fun runClientReadLoop(reader: BufferedReader, myGen: Long, cleanName: String) {
        while (running.get() && clientSessionGen.get() == myGen && _state.value.role == LanRole.CLIENT) {
            val line = try {
                reader.readLine()
            } catch (_: SocketTimeoutException) {
                // Lost pings/snapshots from host -> treat as dropped connection
                break
            } catch (_: Exception) {
                // Connection reset or socket closed
                break
            } ?: break
            if (line.length > LanSecurity.MAX_JSON_LINE_BYTES) continue
            val msg = runCatching { JSONObject(line) }.getOrNull() ?: continue
            if (clientSessionGen.get() != myGen) break
            runCatching { handleClientMessageFromHost(msg) }
        }

        if (running.get() && clientSessionGen.get() == myGen && _state.value.role == LanRole.CLIENT) {
            val wasInRace = _state.value.phase == LanPhase.RACING || _state.value.phase == LanPhase.PAUSED
            stopAllSockets()
            if (wasInRace && savedReconnectToken.isNotEmpty() && savedReconnectRoomId.isNotEmpty()) {
                val msg = "Conexão com a sala perdida. Uma IA assumiu seu carro temporariamente."
                _state.update {
                    it.copy(
                        role = LanRole.NONE,
                        canReconnect = true,
                        isReconnecting = false,
                        reconnectHostIp = savedReconnectIp,
                        reconnectTcpPort = savedReconnectPort,
                        reconnectError = null,
                        statusMessage = msg
                    )
                }
                onClientConnectionLost(msg)
            } else {
                clearSavedReconnect()
                _state.update {
                    LanUiState(
                        localIp = LanSecurity.getLocalWifiIp(context),
                        playerName = cleanName,
                        errorMessage = "Conexão com o líder perdida."
                    )
                }
                onRoomClosed("Conexão com o líder perdida.")
            }
        }
    }

    private fun handleClientMessageFromHost(msg: JSONObject) {
        when (msg.optString("t")) {
            "ping" -> {
                if (msg.has("ts")) {
                    val ts = msg.optLong("ts", -1L)
                    if (ts > 0L) {
                        sendClientJsonAsync(JSONObject().put("t", "pong").put("ts", ts))
                    }
                }
            }
            "pong" -> {
                val ts = msg.optLong("ts", -1L)
                if (ts > 0L) {
                    val rtt = (SystemClock.elapsedRealtime() - ts).coerceIn(0L, 9999L).toInt()
                    updateClientPing(rtt)
                }
            }
            "lobby" -> {
                val cfg = LanCodec.decodeConfig(msg.optJSONObject("cfg") ?: JSONObject())
                val players = LanCodec.decodePlayers(msg.optJSONArray("players"))
                _state.update {
                    it.copy(
                        roomName = msg.optString("roomName", it.roomName),
                        config = cfg,
                        players = players
                    )
                }
            }
            "start" -> {
                lastHostUdpSeq.set(0L)
                clientUdpSeq.set(0L)
                val cfg = LanCodec.decodeConfig(msg.optJSONObject("cfg") ?: JSONObject())
                val players = LanCodec.decodePlayers(msg.optJSONArray("players"))
                val pickupTypes = LanCodec.decodePickupTypes(msg.optJSONArray("pups"))
                val slot = _state.value.localPlayerIndex
                _state.update {
                    it.copy(phase = LanPhase.RACING, config = cfg, players = players, pausedByName = null, statusMessage = null)
                }
                sendClientUdpPing()
                onClientStartRace(slot, cfg, players, pickupTypes)
            }
            "return_lobby" -> {
                lastHostUdpSeq.set(0L)
                clientUdpSeq.set(0L)
                val cfg = LanCodec.decodeConfig(msg.optJSONObject("cfg") ?: JSONObject())
                val players = LanCodec.decodePlayers(msg.optJSONArray("players"))
                val notice = msg.optString("msg", "De volta à sala!")
                _state.update {
                    it.copy(
                        phase = LanPhase.LOBBY,
                        roomName = msg.optString("roomName", it.roomName),
                        config = cfg,
                        players = players,
                        pausedByName = null,
                        statusMessage = notice,
                        errorMessage = null
                    )
                }
                onClientReturnToLobby()
            }
            "state" -> {
                val snap = LanCodec.decodeRaceSnapshot(msg)
                if (snap.phase == com.example.combatroad.model.GamePhase.GAMEOVER) {
                    _state.update { it.copy(phase = LanPhase.FINISHED, pausedByName = null) }
                }
                onRaceSnapshot(snap)
            }
            "pause" -> {
                val paused = msg.optBoolean("p", false)
                val by = if (msg.isNull("by")) null else msg.optString("by", "").ifEmpty { null }
                _state.update {
                    it.copy(phase = if (paused) LanPhase.PAUSED else LanPhase.RACING, pausedByName = if (paused) by else null)
                }
                onPauseChanged(paused, by)
            }
            "peer_ai" -> {
                val slot = msg.optInt("slot", -1)
                val notice = msg.optString("msg", "Um jogador saiu — IA assumiu.")
                _state.update { cur ->
                    cur.copy(
                        players = cur.players.map { if (it.slotIndex == slot) it.copy(connected = false, isAiControlled = true) else it },
                        statusMessage = notice
                    )
                }
                onPlayerLeftToAi(slot, notice)
            }
            "peer_reconnected" -> {
                val slot = msg.optInt("slot", -1)
                val notice = msg.optString("msg", "Um jogador reconectou!")
                _state.update { cur ->
                    cur.copy(
                        players = cur.players.map { if (it.slotIndex == slot) it.copy(connected = true, isAiControlled = false) else it },
                        statusMessage = notice
                    )
                }
                onPlayerReconnected(slot, notice)
            }
            "kicked" -> {
                val reason = msg.optString("msg", "Você foi removido pelo líder.")
                clientSessionGen.incrementAndGet()
                clearSavedReconnect()
                stopAllSockets()
                _state.update { LanUiState(localIp = LanSecurity.getLocalWifiIp(context), playerName = it.playerName, errorMessage = reason) }
                onRoomClosed(reason)
            }
            "closed" -> {
                val reason = msg.optString("msg", "O líder encerrou a sala.")
                clientSessionGen.incrementAndGet()
                clearSavedReconnect()
                stopAllSockets()
                _state.update { LanUiState(localIp = LanSecurity.getLocalWifiIp(context), playerName = it.playerName, errorMessage = reason) }
                onRoomClosed(reason)
            }
        }
    }

    fun selectLocalCar(carId: String, paletteId: String?) {
        val st = _state.value
        val car = Catalog.findCarById(carId)
        if (car.category != st.config.category) return
        if (st.role == LanRole.HOST) {
            _state.update { cur ->
                cur.copy(players = cur.players.map {
                    if (it.slotIndex == 0) it.copy(carId = car.id, paletteId = paletteId) else it
                })
            }
            broadcastLobbyState()
        } else if (st.role == LanRole.CLIENT) {
            sendClientJsonAsync(
                JSONObject().apply {
                    put("t", "select_car")
                    put("carId", car.id)
                    if (paletteId != null) put("pal", paletteId) else put("pal", JSONObject.NULL)
                }
            )
        }
    }

    fun toggleClientReady() {
        val st = _state.value
        if (st.role != LanRole.CLIENT) return
        val next = !(st.localSlot?.isReady ?: false)
        sendClientJsonAsync(JSONObject().put("t", "ready").put("r", next))
    }

    fun sendClientInput(input: LanInputFrame) {
        if (_state.value.role != LanRole.CLIENT) return
        val udpSock = clientGameUdpSocket
        val slot = savedReconnectSlot
        val token = savedReconnectToken
        if (udpSock != null && slot > 0 && token.isNotEmpty()) {
            val seq = clientUdpSeq.incrementAndGet()
            // Coalesce latest input via AtomicReference on Dispatchers.IO so stale frames drop cleanly
            latestClientUdpInput.set(PendingClientUdpInput(seq, slot, token, input))
            clientUdpSendSignal.trySend(Unit)
            // If host UDP snapshots haven't arrived yet, also mirror intermittently over TCP
            val udpRecvMs = lastHostUdpRecvMs.get()
            if (udpRecvMs == 0L && (seq % 4L == 1L)) {
                sendClientJsonAsync(LanCodec.encodeInput(input))
            }
        } else {
            sendClientJsonAsync(LanCodec.encodeInput(input))
        }
    }

    fun sendClientSlotChange(pupSlot: Int) {
        if (_state.value.role != LanRole.CLIENT) return
        sendClientJsonAsync(JSONObject().put("t", "pup_slot").put("s", pupSlot.coerceIn(0, 2)))
    }

    fun sendClientPowerUpFire(pupSlot: Int, backward: Boolean?) {
        if (_state.value.role != LanRole.CLIENT) return
        sendClientJsonAsync(JSONObject().apply {
            put("t", "pup_fire")
            put("s", pupSlot.coerceIn(0, 2))
            if (backward != null) put("tb", backward)
        })
    }

    fun sendClientPowerUpDrop(pupSlot: Int) {
        if (_state.value.role != LanRole.CLIENT) return
        sendClientJsonAsync(JSONObject().put("t", "pup_drop").put("s", pupSlot.coerceIn(0, 2)))
    }

    fun requestPauseToggle() {
        val st = _state.value
        if (st.role == LanRole.HOST) {
            if (st.phase == LanPhase.RACING) {
                setHostPaused(true, st.playerName)
            } else if (st.phase == LanPhase.PAUSED) {
                setHostPaused(false, null)
            }
        } else if (st.role == LanRole.CLIENT) {
            val type = if (st.phase == LanPhase.PAUSED) "resume_req" else "pause_req"
            sendClientJsonAsync(JSONObject().put("t", type))
        }
    }

    fun leaveLobbyOrRace() {
        val st = _state.value
        if (st.role == LanRole.HOST) {
            disbandRoom("O líder encerrou a sala.")
            return
        }
        clientSessionGen.incrementAndGet()
        clearSavedReconnect()
        if (st.role == LanRole.CLIENT) {
            val msgType = if (st.phase == LanPhase.LOBBY) "leave_lobby" else "leave_race"
            val w = clientWriter
            val sock = clientSocket
            val udpSock = clientGameUdpSocket
            val exec: ExecutorService?
            val udpExec: ExecutorService?
            val hb: ScheduledExecutorService?
            synchronized(clientExecLock) {
                exec = clientSendExecutor.also { clientSendExecutor = null }
                udpExec = clientUdpSendExec.also { clientUdpSendExec = null }
                hb = clientHeartbeatExec.also { clientHeartbeatExec = null }
            }
            clientWriter = null
            clientSocket = null
            clientGameUdpSocket = null
            running.set(false)
            scanSessionGen.incrementAndGet()
            val releaseGen = lockGen.incrementAndGet()
            Thread({
                runCatching { hb?.shutdownNow() }
                runCatching { udpExec?.shutdownNow() }
                runCatching { exec?.shutdownNow() }
                runCatching { udpSock?.close() }
                if (w != null) {
                    try {
                        synchronized(clientWriterLock) {
                            w.write(JSONObject().put("t", msgType).toString())
                            w.newLine()
                            w.flush()
                        }
                    } catch (_: Throwable) {
                        // Best-effort exit notice
                    }
                }
                runCatching { sock?.close() }
                releaseMulticastLock(expectedGen = releaseGen)
            }, "LanClientLeave").apply { isDaemon = true }.start()
        } else {
            stopAllSockets()
        }
        _state.update { LanUiState(localIp = LanSecurity.getLocalWifiIp(context), playerName = it.playerName) }
    }

    private fun sendClientJsonAsync(obj: JSONObject) {
        val exec = getOrCreateClientSendExec() ?: return
        runCatching { exec.execute { runCatching { sendClientJson(obj) } } }
    }

    private fun sendClientJson(obj: JSONObject) {
        synchronized(clientWriterLock) {
            val w = clientWriter ?: return
            w.write(obj.toString())
            w.newLine()
            w.flush()
        }
    }

    fun stopAllSockets(closeHostHandlers: Boolean = true) {
        running.set(false)
        scanSessionGen.incrementAndGet()
        val releaseGen = lockGen.incrementAndGet()

        val oldNsdReg = nsdRegListener.also { nsdRegListener = null }
        val oldNsdApi34 = nsdApi34Cleanup.also { nsdApi34Cleanup = null }
        val oldNsdDisc = nsdDiscListener.also { nsdDiscListener = null }
        val oldNsdCbExec: ExecutorService?
        val oldClientHb: ScheduledExecutorService?
        val oldClientUdpExec: ExecutorService?
        val oldClientSendExec: ExecutorService?
        synchronized(clientExecLock) {
            oldNsdCbExec = nsdCallbackExecutor.also { nsdCallbackExecutor = null }
            oldClientHb = clientHeartbeatExec.also { clientHeartbeatExec = null }
            oldClientUdpExec = clientUdpSendExec.also { clientUdpSendExec = null }
            oldClientSendExec = clientSendExecutor.also { clientSendExecutor = null }
        }
        nsdResolving.clear()
        nsdResolveQueue.clear()
        nsdResolveActive.set(false)

        val oldHostHb = hostHeartbeatExec.also { hostHeartbeatExec = null }
        val oldServer = serverSocket.also { serverSocket = null }
        val oldHostBcast = hostBroadcastSocket.also { hostBroadcastSocket = null }
        val oldHostUdp = hostGameUdpSocket.also { hostGameUdpSocket = null }
        val oldScanExec = scanProbeExec.also { scanProbeExec = null }
        val oldScanSock = scanSocket.also { scanSocket = null }
        val oldClientUdpSock = clientGameUdpSocket.also { clientGameUdpSocket = null }
        val oldClientSock = clientSocket.also { clientSocket = null }
        clientWriter = null

        hostUdpSendJob?.cancel()
        hostUdpSendJob = null
        pendingHostUdpPoses.clear()
        clientUdpSendJob?.cancel()
        clientUdpSendJob = null
        latestClientUdpInput.set(null)

        clientUdpEndpoints.clear()
        lastClientUdpSeq.clear()
        lastClientUdpSeenMs.clear()
        lastTcpFallbackMs.clear()
        peerPingMs.clear()
        lastHostUdpSeq.set(0L)
        lastHostUdpRecvMs.set(0L)
        clientUdpSeq.set(0L)

        val handlersToClose = if (closeHostHandlers) {
            clientHandlers.values.toList().also { clientHandlers.clear() }
        } else {
            emptyList()
        }

        val closeAction = {
            if (oldNsdReg != null) {
                runCatching { getNsd()?.unregisterService(oldNsdReg) }
            }
            runCatching { oldNsdApi34?.invoke() }
            if (oldNsdDisc != null) {
                runCatching { getNsd()?.stopServiceDiscovery(oldNsdDisc) }
            }
            runCatching { oldNsdCbExec?.shutdownNow() }
            runCatching { oldHostHb?.shutdownNow() }
            runCatching { oldClientHb?.shutdownNow() }
            runCatching { oldScanExec?.shutdownNow() }
            runCatching { oldClientUdpExec?.shutdownNow() }
            runCatching { oldClientSendExec?.shutdownNow() }
            runCatching { oldServer?.close() }
            runCatching { oldHostBcast?.close() }
            runCatching { oldHostUdp?.close() }
            runCatching { oldScanSock?.close() }
            runCatching { oldClientUdpSock?.close() }
            runCatching { oldClientSock?.close() }
            handlersToClose.forEach { runCatching { it.closeNow() } }
            releaseMulticastLock(expectedGen = releaseGen)
        }

        if (Looper.myLooper() == Looper.getMainLooper()) {
            Thread(closeAction, "LanSocketCleanup").apply { isDaemon = true }.start()
        } else {
            closeAction()
        }
    }

    @RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
    private object NsdApi34Helper {
        fun resolveService(
            mgr: NsdManager,
            serviceInfo: NsdServiceInfo,
            svcName: String,
            executor: ExecutorService,
            onCleanupReady: ((() -> Unit)?) -> Unit,
            onResolved: (hostIp: String, port: Int, attrs: Map<String, ByteArray>) -> Unit,
            onDone: () -> Unit
        ) {
            val active = AtomicBoolean(true)
            var cbRef: NsdManager.ServiceInfoCallback? = null

            fun finishOnce() {
                if (!active.compareAndSet(true, false)) return
                val cb = cbRef
                cbRef = null
                onCleanupReady(null)
                if (cb != null) {
                    runCatching { mgr.unregisterServiceInfoCallback(cb) }
                }
                onDone()
            }

            val cb = object : NsdManager.ServiceInfoCallback {
                override fun onServiceInfoCallbackRegistrationFailed(errorCode: Int) {
                    finishOnce()
                }

                override fun onServiceUpdated(info: NsdServiceInfo) {
                    if (!active.get()) return
                    val addrs = runCatching { info.hostAddresses }.getOrNull().orEmpty()
                    val preferred = addrs.firstOrNull { it is Inet4Address && !it.isLoopbackAddress }
                        ?: addrs.firstOrNull { !it.isLoopbackAddress && !it.isLinkLocalAddress }
                    val hostAddr = preferred?.hostAddress?.substringBefore("%")
                    if (hostAddr != null) {
                        val port = info.port.takeIf { it in 1..65535 } ?: LanSecurity.TCP_GAME_PORT
                        val attrs = runCatching { info.attributes }.getOrNull().orEmpty()
                        runCatching { onResolved(hostAddr, port, attrs) }
                    }
                    finishOnce()
                }

                override fun onServiceLost() {
                    finishOnce()
                }

                override fun onServiceInfoCallbackUnregistered() = Unit
            }

            cbRef = cb
            onCleanupReady {
                if (active.compareAndSet(true, false)) {
                    cbRef = null
                    runCatching { mgr.unregisterServiceInfoCallback(cb) }
                }
            }

            runCatching {
                mgr.registerServiceInfoCallback(serviceInfo, executor, cb)
            }.onFailure {
                finishOnce()
            }
        }
    }
}
