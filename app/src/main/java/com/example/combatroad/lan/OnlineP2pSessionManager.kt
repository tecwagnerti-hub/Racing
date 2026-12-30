package com.example.combatroad.lan

import android.content.Context
import android.os.SystemClock
import com.example.combatroad.model.CarCategoryId
import com.example.combatroad.model.PowerUpType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.util.Collections
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong

/**
 * Coordinates phone-hosted Internet P2P multiplayer sessions using:
 *  - Firestore signaling (`online_rooms` + `peers`) for discovery & WebRTC handshake
 *  - WebRTC DataChannels (`control` reliable JSON + `pose` unreliable binary via LanCodec)
 */
class OnlineP2pSessionManager(
    private val context: Context,
    private val onHostStartRace: (LanRoomConfig, List<LanPlayerSlot>) -> List<PowerUpType>,
    private val onClientStartRace: (Int, LanRoomConfig, List<LanPlayerSlot>, List<PowerUpType>) -> Unit,
    private val onRemoteInput: (Int, LanInputFrame) -> Unit,
    private val onRemotePowerUpAction: (Int, String, Int, Boolean?) -> Unit,
    private val onRaceSnapshot: (LanRaceSnapshot) -> Unit,
    private val onPauseChanged: (Boolean, String?) -> Unit,
    private val onPlayerLeftToAi: (Int, String) -> Unit,
    private val onClientConnectionLost: (String) -> Unit,
    private val onClientReturnToLobby: () -> Unit,
    private val onHostGetPickupTypes: () -> List<PowerUpType>,
    private val onRoomClosed: (String) -> Unit,
    private val onBinaryPose: (LanCodec.BinaryPosePacket) -> Unit = {}
) {
    private val signaling = OnlineRoomSignaling(context)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _state = MutableStateFlow(
        LanUiState(
            transportMode = NetworkTransportMode.INTERNET_P2P,
            playerName = LanSecurity.getOrCreateDefaultPlayerName(context)
        )
    )
    val state: StateFlow<LanUiState> = _state.asStateFlow()

    private var scanJob: Job? = null
    private var signalJob: Job? = null
    private var pingJob: Job? = null
    private var heartbeatJob: Job? = null
    private var connectTimeoutJob: Job? = null

    private val peerUidToSlot = ConcurrentHashMap<String, Int>()
    private val slotToPeerUid = ConcurrentHashMap<Int, String>()
    private val peerTokens = ConcurrentHashMap<Int, String>()
    private val peerPingMs = ConcurrentHashMap<Int, Int>()
    // Track handled offer SDP hash per peerUid so retries with a fresh offer are always answered
    private val handledOfferHashByPeer = ConcurrentHashMap<String, Int>()
    private val localCandidatesByPeer = ConcurrentHashMap<String, MutableList<String>>()
    private val candidateWriteReadyByPeer = ConcurrentHashMap<String, Boolean>()

    private val clientInputSeq = AtomicLong(0L)
    private var clientHostUid: String = ""
    private var clientPendingName: String = ""
    private var clientPendingCarId: String = ""
    private var clientPendingPaletteId: String? = null
    private var clientPendingPassword: String = ""
    @Volatile private var clientAnswerReceived: Boolean = false
    private var hostPasswordSalt: String = ""
    private var hostPasswordHash: String = ""
    private var raceActive: Boolean = false
    private var hostPausedBy: String? = null

    private val transport = WebRtcP2pTransport(
        context = context,
        onControlMessage = { peerUid, json -> handleControlMessage(peerUid, json) },
        onPoseMessage = { peerUid, bytes -> handlePoseMessage(peerUid, bytes) },
        onPeerConnected = { peerUid -> handlePeerConnected(peerUid) },
        onPeerDisconnected = { peerUid, reason -> handlePeerDisconnected(peerUid, reason) },
        onIceCandidateLocal = { peerUid, cand -> handleLocalCandidate(peerUid, cand) }
    )

    fun refreshAvailability() {
        val reason = signaling.unavailableReason()
        val signedIn = signaling.isReady()
        _state.update {
            it.copy(
                requiresGoogleSignIn = reason == null && !signedIn,
                errorMessage = when {
                    reason != null -> reason
                    !signedIn -> "Entre com sua Conta Google para jogar pela Internet."
                    else -> null
                }
            )
        }
    }

    fun startScanning() {
        stopScanning()
        if (!signaling.isReady()) {
            refreshAvailability()
            return
        }
        _state.update { it.copy(isScanning = true, requiresGoogleSignIn = false, errorMessage = null) }
        scanJob = scope.launch {
            signaling.observeOpenRooms()
                .catch { e ->
                    _state.update {
                        it.copy(
                            isScanning = false,
                            errorMessage = "Falha ao buscar salas online: ${e.localizedMessage ?: "verifique sua rede"}"
                        )
                    }
                }
                .collect { docs ->
                    val currentRoomId = _state.value.roomId
                    val rooms = docs
                        .filter { it.roomId != currentRoomId }
                        .map { d ->
                            LanDiscoveredRoom(
                                roomId = d.roomId,
                                roomCode = d.roomCode,
                                roomName = d.roomName,
                                hostName = d.hostName,
                                hostIp = "P2P",
                                tcpPort = 0,
                                playerCount = d.playerCount,
                                maxPlayers = d.maxPlayers,
                                hasPassword = d.hasPassword,
                                category = CarCategoryId.fromId(d.categoryId),
                                trackId = d.trackId,
                                lastSeenMs = SystemClock.elapsedRealtime(),
                                isOnlineRoom = true,
                                hostUid = d.hostUid
                            )
                        }
                    _state.update { it.copy(discoveredRooms = rooms, isScanning = true) }
                }
        }
    }

    fun stopScanning() {
        scanJob?.cancel()
        scanJob = null
        _state.update { it.copy(isScanning = false) }
    }

    fun createRoom(roomName: String, playerName: String, password: String, carId: String, paletteId: String?) {
        if (!signaling.isReady()) {
            refreshAvailability()
            return
        }
        val uid = signaling.currentUserId() ?: return
        stopAll()
        LanSecurity.savePlayerName(context, playerName)
        val cleanHostName = LanSecurity.sanitizeName(playerName, "Piloto")
        val cleanRoomName = LanSecurity.sanitizeName(roomName, "Sala Online", 28)
        val roomId = "on_${UUID.randomUUID().toString().replace("-", "").take(12)}"
        val roomCode = generateRoomCode()
        val hasPass = password.isNotBlank()
        if (hasPass) {
            hostPasswordSalt = LanSecurity.generateSaltHex()
            hostPasswordHash = LanSecurity.hashPassword(hostPasswordSalt, password)
        } else {
            hostPasswordSalt = ""
            hostPasswordHash = ""
        }
        val cfg = LanRoomConfig()
        val hostSlot = LanPlayerSlot(
            slotIndex = 0,
            name = cleanHostName,
            carId = carId,
            paletteId = paletteId,
            isHost = true,
            isReady = true,
            connected = true
        )
        raceActive = false
        hostPausedBy = null

        _state.update {
            it.copy(
                role = LanRole.HOST,
                phase = LanPhase.LOBBY,
                localPlayerIndex = 0,
                roomId = roomId,
                roomCode = roomCode,
                roomName = cleanRoomName,
                playerName = cleanHostName,
                hasPassword = hasPass,
                players = listOf(hostSlot),
                config = cfg,
                errorMessage = null,
                statusMessage = "Publicando sala online...",
                requiresGoogleSignIn = false,
                pingMs = -1
            )
        }

        scope.launch {
            val res = signaling.publishRoom(
                roomId = roomId,
                roomCode = roomCode,
                roomName = cleanRoomName,
                hostName = cleanHostName,
                trackId = cfg.trackId,
                categoryId = cfg.category.id,
                hasPassword = hasPass
            )
            if (res.isFailure) {
                val detail = res.exceptionOrNull()?.localizedMessage?.take(120)
                _state.update {
                    it.copy(
                        role = LanRole.NONE,
                        phase = LanPhase.BROWSER,
                        statusMessage = null,
                        errorMessage = if (!detail.isNullOrBlank()) {
                            "Erro ao publicar sala online: $detail"
                        } else {
                            "Não foi possível publicar sala online. Verifique conexão."
                        }
                    )
                }
                return@launch
            }
            _state.update { it.copy(statusMessage = null) }
            listenForIncomingPeers(roomId, uid)
            startHeartbeatLoop(roomId)
            startPingLoop()
        }
    }

    private fun snapshotCandidates(peerUid: String): List<String> {
        val list = localCandidatesByPeer[peerUid] ?: return emptyList()
        return synchronized(list) { list.toList() }
    }

    private fun listenForIncomingPeers(roomId: String, hostUid: String) {
        signalJob?.cancel()
        signalJob = scope.launch {
            signaling.observeHostPeers(roomId, hostUid)
                .catch { err ->
                    _state.update {
                        it.copy(
                            errorMessage = "Erro ao monitorar jogadores: ${err.localizedMessage ?: "falha na nuvem"}"
                        )
                    }
                }
                .collect { peerDocs ->
                    peerDocs.forEach { p ->
                        if (p.peerUid == hostUid || p.offerSdp.isBlank()) return@forEach
                        val offerHash = p.offerSdp.hashCode()
                        val prevHash = handledOfferHashByPeer.put(p.peerUid, offerHash)
                        if (prevHash != offerHash) {
                            candidateWriteReadyByPeer[p.peerUid] = false
                            localCandidatesByPeer[p.peerUid] = Collections.synchronizedList(mutableListOf())
                            transport.acceptClientOfferAndCreateAnswer(
                                peerUid = p.peerUid,
                                offerSdp = p.offerSdp,
                                onAnswerCreated = { answerSdp ->
                                    scope.launch {
                                        val cands = snapshotCandidates(p.peerUid)
                                        val ansRes = signaling.writeHostAnswer(roomId, p.peerUid, answerSdp, cands)
                                        if (ansRes.isFailure) {
                                            handledOfferHashByPeer.remove(p.peerUid, offerHash)
                                            _state.update {
                                                it.copy(
                                                    errorMessage = "Erro ao responder jogador: ${ansRes.exceptionOrNull()?.localizedMessage ?: "tente novamente"}"
                                                )
                                            }
                                        } else {
                                            candidateWriteReadyByPeer[p.peerUid] = true
                                            val latest = snapshotCandidates(p.peerUid)
                                            if (latest.size > cands.size) {
                                                signaling.updatePeerCandidates(roomId, p.peerUid, isHost = true, latest)
                                            }
                                        }
                                    }
                                },
                                onError = { err ->
                                    handledOfferHashByPeer.remove(p.peerUid, offerHash)
                                    _state.update { it.copy(errorMessage = err) }
                                }
                            )
                        }
                        if (p.offerCandidates.isNotEmpty()) {
                            transport.addRemoteCandidates(p.peerUid, p.offerCandidates)
                        }
                    }
                }
        }
    }

    fun joinRoomByDiscovered(room: LanDiscoveredRoom, playerName: String, password: String, carId: String, paletteId: String?) {
        joinRoom(room.roomId, room.hostUid, room.roomName, playerName, password, carId, paletteId)
    }

    fun joinRoomByCode(code: String, playerName: String, password: String, carId: String, paletteId: String?) {
        if (!signaling.isReady()) {
            refreshAvailability()
            return
        }
        val clean = code.trim().uppercase().filter { it.isLetterOrDigit() }
        if (clean.length < 4) {
            _state.update { it.copy(errorMessage = "Digite o código completo de 4 dígitos.") }
            return
        }
        _state.update { it.copy(errorMessage = null, statusMessage = "Buscando sala $clean...") }
        scope.launch {
            val res = signaling.findRoomByCode(clean)
            if (res.isFailure) {
                val detail = res.exceptionOrNull()?.localizedMessage?.take(120)
                _state.update {
                    it.copy(
                        statusMessage = null,
                        errorMessage = "Erro ao buscar sala '$clean': ${detail ?: "verifique sua conexão."}"
                    )
                }
                return@launch
            }
            val room = res.getOrNull()
            if (room == null) {
                _state.update {
                    it.copy(
                        statusMessage = null,
                        errorMessage = "Sala online com código '$clean' não encontrada."
                    )
                }
                return@launch
            }
            if (room.status != "lobby") {
                _state.update {
                    it.copy(
                        statusMessage = null,
                        errorMessage = "A sala '$clean' já está em corrida ou foi encerrada."
                    )
                }
                return@launch
            }
            _state.update { it.copy(statusMessage = null) }
            joinRoom(room.roomId, room.hostUid, room.roomName, playerName, password, carId, paletteId)
        }
    }

    private fun joinRoom(
        roomId: String,
        hostUid: String,
        roomName: String,
        playerName: String,
        password: String,
        carId: String,
        paletteId: String?
    ) {
        if (!signaling.isReady()) {
            refreshAvailability()
            return
        }
        val myUid = signaling.currentUserId() ?: return
        if (hostUid == myUid) {
            _state.update {
                it.copy(
                    statusMessage = null,
                    errorMessage = "Esta sala foi criada com a mesma Conta Google deste aparelho. Use outra conta no segundo celular."
                )
            }
            return
        }
        stopAll()
        LanSecurity.savePlayerName(context, playerName)
        clientHostUid = hostUid
        clientPendingName = LanSecurity.sanitizeName(playerName, "Piloto")
        clientPendingCarId = carId
        clientPendingPaletteId = paletteId
        clientPendingPassword = password
        clientAnswerReceived = false
        candidateWriteReadyByPeer[hostUid] = false
        localCandidatesByPeer[hostUid] = Collections.synchronizedList(mutableListOf())

        _state.update {
            it.copy(
                role = LanRole.CLIENT,
                phase = LanPhase.BROWSER,
                roomId = roomId,
                roomName = roomName,
                playerName = clientPendingName,
                errorMessage = null,
                statusMessage = "Enviando convite para a sala..."
            )
        }
        startClientConnectTimeout(roomId, myUid)

        transport.startClientOffer(
            hostUid = hostUid,
            onOfferCreated = { offerSdp ->
                scope.launch {
                    if (_state.value.role != LanRole.CLIENT || _state.value.roomId != roomId) return@launch
                    val cands = snapshotCandidates(hostUid)
                    val res = signaling.writePeerOffer(roomId, hostUid, clientPendingName, offerSdp, cands)
                    if (res.isFailure) {
                        val detail = res.exceptionOrNull()?.localizedMessage?.take(120)
                        failPendingConnect(
                            roomId,
                            myUid,
                            "Erro ao enviar sinalização da sala: ${detail ?: "verifique sua conexão."}"
                        )
                        return@launch
                    }
                    candidateWriteReadyByPeer[hostUid] = true
                    val latestAfterCreate = snapshotCandidates(hostUid)
                    if (latestAfterCreate.size > cands.size) {
                        signaling.updatePeerCandidates(roomId, myUid, isHost = false, latestAfterCreate)
                    }
                    _state.update {
                        if (it.role == LanRole.CLIENT && it.phase == LanPhase.BROWSER) {
                            it.copy(statusMessage = "Aguardando resposta do líder...")
                        } else it
                    }
                    signalJob?.cancel()
                    signalJob = scope.launch {
                        signaling.observePeerDoc(roomId, myUid)
                            .catch { err ->
                                failPendingConnect(
                                    roomId,
                                    myUid,
                                    "Erro ao aguardar resposta da sala: ${err.localizedMessage ?: "verifique sua internet."}"
                                )
                            }
                            .collect { doc ->
                                if (doc == null) return@collect
                                if (doc.answerSdp.isNotBlank()) {
                                    if (!clientAnswerReceived) {
                                        clientAnswerReceived = true
                                        _state.update {
                                            if (it.role == LanRole.CLIENT && it.phase == LanPhase.BROWSER) {
                                                it.copy(statusMessage = "Estabelecendo túnel P2P...")
                                            } else it
                                        }
                                        startClientConnectTimeout(roomId, myUid, waitingForTunnel = true)
                                    }
                                    transport.applyRemoteAnswer(hostUid, doc.answerSdp)
                                }
                                if (doc.answerCandidates.isNotEmpty()) {
                                    transport.addRemoteCandidates(hostUid, doc.answerCandidates)
                                }
                            }
                    }
                }
            },
            onError = { err ->
                failPendingConnect(roomId, myUid, err)
            }
        )
    }

    private fun startClientConnectTimeout(roomId: String, myUid: String, waitingForTunnel: Boolean = false) {
        connectTimeoutJob?.cancel()
        connectTimeoutJob = scope.launch {
            delay(if (waitingForTunnel) 14_000L else 12_000L)
            val st = _state.value
            if (st.role == LanRole.CLIENT && st.phase == LanPhase.BROWSER && st.roomId == roomId) {
                val msg = if (waitingForTunnel) {
                    "Não foi possível conectar direto entre os aparelhos (rede/NAT restritivo). Tente no mesmo Wi-Fi ou use Rede Local."
                } else {
                    "O líder da sala não respondeu. Ele pode ter saído ou fechado o app."
                }
                failPendingConnect(roomId, myUid, msg)
            }
        }
    }

    private fun failPendingConnect(roomId: String, myUid: String, reason: String) {
        connectTimeoutJob?.cancel(); connectTimeoutJob = null
        signalJob?.cancel(); signalJob = null
        if (roomId.isNotBlank() && myUid.isNotBlank()) {
            scope.launch { signaling.deletePeer(roomId, myUid) }
        }
        stopAll()
        _state.update { it.copy(errorMessage = reason, statusMessage = null) }
        startScanning()
    }

    fun cancelPendingConnect() {
        val st = _state.value
        val roomId = st.roomId
        val myUid = signaling.currentUserId()
        if (st.role == LanRole.CLIENT && st.phase == LanPhase.BROWSER && roomId.isNotBlank() && !myUid.isNullOrBlank()) {
            scope.launch { signaling.deletePeer(roomId, myUid) }
        }
        stopAll()
        _state.update { it.copy(statusMessage = null) }
        startScanning()
    }

    private fun handleLocalCandidate(peerUid: String, serialized: String) {
        val list = localCandidatesByPeer.getOrPut(peerUid) { Collections.synchronizedList(mutableListOf()) }
        val snapshot = synchronized(list) {
            if (list.size >= 30) return
            list.add(serialized)
            list.toList()
        }
        // Wait until offer/answer doc exists in Firestore before patching candidates to avoid NOT_FOUND races
        if (candidateWriteReadyByPeer[peerUid] != true) return
        val roomId = _state.value.roomId
        val myUid = signaling.currentUserId() ?: return
        if (roomId.isBlank()) return
        val isHost = _state.value.isHost
        val targetPeerDoc = if (isHost) peerUid else myUid
        scope.launch {
            signaling.updatePeerCandidates(roomId, targetPeerDoc, isHost, snapshot)
        }
    }

    private fun handlePeerConnected(peerUid: String) {
        val st = _state.value
        if (st.role == LanRole.CLIENT && peerUid == clientHostUid) {
            connectTimeoutJob?.cancel(); connectTimeoutJob = null
            _state.update {
                if (it.role == LanRole.CLIENT && it.phase == LanPhase.BROWSER) {
                    it.copy(statusMessage = "Entrando na sala...")
                } else it
            }
            val joinObj = JSONObject().apply {
                put("t", "join")
                put("name", clientPendingName)
                put("carId", clientPendingCarId)
                if (clientPendingPaletteId != null) put("pal", clientPendingPaletteId)
                put("pw", clientPendingPassword)
            }
            transport.sendControl(peerUid, joinObj.toString())
            startPingLoop()
        }
    }

    private fun handlePeerDisconnected(peerUid: String, reason: String) {
        val st = _state.value
        if (st.isHost) {
            val slotIdx = peerUidToSlot.remove(peerUid) ?: return
            slotToPeerUid.remove(slotIdx)
            peerTokens.remove(slotIdx)
            peerPingMs.remove(slotIdx)
            handledOfferHashByPeer.remove(peerUid)
            candidateWriteReadyByPeer.remove(peerUid)
            localCandidatesByPeer.remove(peerUid)
            val removedName = st.players.firstOrNull { it.slotIndex == slotIdx }?.name ?: "Piloto"
            val updated = if (raceActive) {
                st.players.map { if (it.slotIndex == slotIdx) it.copy(connected = false, isAiControlled = true) else it }
            } else {
                st.players.filterNot { it.slotIndex == slotIdx }
            }
            _state.update { it.copy(players = updated, pingMs = computeHostAvgPing()) }
            broadcastLobbyState()
            if (raceActive) onPlayerLeftToAi(slotIdx, removedName)
            scope.launch { signaling.updateRoom(st.roomId, playerCount = updated.count { it.connected }) }
        } else if (st.role == LanRole.CLIENT && peerUid == clientHostUid) {
            if (raceActive) {
                onClientConnectionLost(reason)
                stopAll()
            } else if (st.phase == LanPhase.BROWSER) {
                val myUid = signaling.currentUserId().orEmpty()
                failPendingConnect(st.roomId, myUid, reason)
            } else {
                onRoomClosed(reason)
                stopAll()
                _state.update { it.copy(errorMessage = reason) }
            }
        }
    }

    private fun handlePoseMessage(peerUid: String, bytes: ByteArray) {
        val st = _state.value
        if (st.isHost) {
            LanCodec.decodeBinaryInput(bytes, bytes.size)?.let { pkt ->
                if (peerUidToSlot[peerUid] == pkt.slot) {
                    onRemoteInput(pkt.slot, pkt.input)
                }
            }
        } else if (st.role == LanRole.CLIENT) {
            LanCodec.decodeBinaryPose(bytes, bytes.size)?.let { pkt ->
                onBinaryPose(pkt)
            }
        }
    }

    private fun handleControlMessage(peerUid: String, json: String) {
        val obj = runCatching { JSONObject(json) }.getOrNull() ?: return
        val type = obj.optString("t", "")
        if (_state.value.isHost) {
            handleHostControl(peerUid, type, obj)
        } else {
            handleClientControl(peerUid, type, obj)
        }
    }

    private fun handleHostControl(peerUid: String, type: String, obj: JSONObject) {
        when (type) {
            "join" -> {
                if (_state.value.hasPassword) {
                    val pw = obj.optString("pw", "")
                    if (!LanSecurity.verifyPassword(hostPasswordSalt, hostPasswordHash, pw)) {
                        transport.sendControl(peerUid, JSONObject().put("t", "err").put("m", "Senha incorreta.").toString())
                        return
                    }
                }
                val st = _state.value
                val used = st.players.map { it.slotIndex }.toSet()
                val slot = (1 until LanSecurity.MAX_PLAYERS).firstOrNull { it !in used } ?: run {
                    transport.sendControl(peerUid, JSONObject().put("t", "err").put("m", "Sala lotada (4/4).").toString())
                    return
                }
                val name = LanSecurity.sanitizeName(obj.optString("name", "Piloto"), "Piloto")
                val carId = obj.optString("carId", "fusca-1600")
                val pal = if (obj.isNull("pal")) null else obj.optString("pal", "").ifEmpty { null }
                val token = LanSecurity.generateReconnectTokenHex()
                peerUidToSlot[peerUid] = slot
                slotToPeerUid[slot] = peerUid
                peerTokens[slot] = token
                val newPlayers = st.players + LanPlayerSlot(slot, name, carId, pal, isHost = false, isReady = false, connected = true)
                _state.update { it.copy(players = newPlayers) }
                transport.sendControl(
                    peerUid,
                    JSONObject().apply {
                        put("t", "welcome")
                        put("slot", slot)
                        put("tk", token)
                        put("roomId", st.roomId)
                        put("roomCode", st.roomCode)
                        put("roomName", st.roomName)
                        put("cfg", LanCodec.encodeConfig(st.config))
                        put("players", LanCodec.encodePlayers(newPlayers))
                    }.toString()
                )
                broadcastLobbyState()
                scope.launch { signaling.updateRoom(st.roomId, playerCount = newPlayers.count { it.connected }) }
            }
            "ready" -> {
                val slot = peerUidToSlot[peerUid] ?: return
                val updated = _state.value.players.map { if (it.slotIndex == slot) it.copy(isReady = !it.isReady) else it }
                _state.update { it.copy(players = updated) }
                broadcastLobbyState()
            }
            "car" -> {
                val slot = peerUidToSlot[peerUid] ?: return
                val carId = obj.optString("carId", "fusca-1600")
                val pal = if (obj.isNull("pal")) null else obj.optString("pal", "").ifEmpty { null }
                val updated = _state.value.players.map { if (it.slotIndex == slot) it.copy(carId = carId, paletteId = pal) else it }
                _state.update { it.copy(players = updated) }
                broadcastLobbyState()
            }
            "input" -> {
                val slot = peerUidToSlot[peerUid] ?: return
                onRemoteInput(slot, LanCodec.decodeInput(obj))
            }
            "pu" -> {
                val slot = peerUidToSlot[peerUid] ?: return
                val action = obj.optString("a", "fire")
                val slotIdx = obj.optInt("s", 0).coerceIn(0, 2)
                val back = if (obj.has("b")) obj.optBoolean("b") else null
                onRemotePowerUpAction(slot, action, slotIdx, back)
            }
            "pause" -> {
                val slot = peerUidToSlot[peerUid] ?: return
                val pName = _state.value.players.firstOrNull { it.slotIndex == slot }?.name ?: "Piloto"
                val nextPaused = hostPausedBy == null
                hostPausedBy = if (nextPaused) pName else null
                _state.update { it.copy(phase = if (nextPaused) LanPhase.PAUSED else LanPhase.RACING, pausedByName = hostPausedBy) }
                onPauseChanged(nextPaused, hostPausedBy)
                broadcastControlJson(JSONObject().put("t", "pause").put("p", nextPaused).put("by", hostPausedBy ?: ""))
            }
            "ping" -> {
                val ts = obj.optLong("ts", 0L)
                transport.sendControl(peerUid, JSONObject().put("t", "pong").put("ts", ts).toString())
            }
            "pong" -> {
                val rtt = (SystemClock.elapsedRealtime() - obj.optLong("ts", 0L)).toInt().coerceIn(1, 9999)
                val slot = peerUidToSlot[peerUid] ?: return
                peerPingMs[slot] = rtt
                _state.update { it.copy(pingMs = computeHostAvgPing()) }
            }
        }
    }

    private fun handleClientControl(peerUid: String, type: String, obj: JSONObject) {
        when (type) {
            "welcome" -> {
                val slot = obj.optInt("slot", 1)
                val tk = obj.optString("tk", "")
                peerTokens[slot] = tk
                _state.update {
                    it.copy(
                        role = LanRole.CLIENT,
                        phase = LanPhase.LOBBY,
                        localPlayerIndex = slot,
                        roomId = obj.optString("roomId", it.roomId),
                        roomCode = obj.optString("roomCode", it.roomCode),
                        roomName = obj.optString("roomName", it.roomName),
                        config = obj.optJSONObject("cfg")?.let { c -> LanCodec.decodeConfig(c) } ?: it.config,
                        players = LanCodec.decodePlayers(obj.optJSONArray("players")),
                        statusMessage = null,
                        errorMessage = null
                    )
                }
            }
            "err" -> {
                _state.update { it.copy(role = LanRole.NONE, statusMessage = null, errorMessage = obj.optString("m", "Erro na sala")) }
                transport.closeAll()
            }
            "lobby" -> {
                val cfg = obj.optJSONObject("cfg")?.let { LanCodec.decodeConfig(it) } ?: _state.value.config
                val players = LanCodec.decodePlayers(obj.optJSONArray("players"))
                _state.update { it.copy(phase = LanPhase.LOBBY, config = cfg, players = players, pausedByName = null) }
                if (raceActive) {
                    raceActive = false
                    onClientReturnToLobby()
                }
            }
            "start" -> {
                val cfg = obj.optJSONObject("cfg")?.let { LanCodec.decodeConfig(it) } ?: _state.value.config
                val players = LanCodec.decodePlayers(obj.optJSONArray("players"))
                val pickups = LanCodec.decodePickupTypes(obj.optJSONArray("pk"))
                raceActive = true
                _state.update { it.copy(phase = LanPhase.RACING, config = cfg, players = players, pausedByName = null) }
                onClientStartRace(_state.value.localPlayerIndex, cfg, players, pickups)
            }
            "state" -> {
                onRaceSnapshot(LanCodec.decodeRaceSnapshot(obj))
            }
            "pause" -> {
                val paused = obj.optBoolean("p", false)
                val by = obj.optString("by", "").ifEmpty { null }
                _state.update { it.copy(phase = if (paused) LanPhase.PAUSED else LanPhase.RACING, pausedByName = by) }
                onPauseChanged(paused, by)
            }
            "closed" -> {
                val msg = obj.optString("m", "Sala encerrada pelo líder.")
                stopAll()
                onRoomClosed(msg)
            }
            "ping" -> {
                transport.sendControl(peerUid, JSONObject().put("t", "pong").put("ts", obj.optLong("ts", 0L)).toString())
            }
            "pong" -> {
                val rtt = (SystemClock.elapsedRealtime() - obj.optLong("ts", 0L)).toInt().coerceIn(1, 9999)
                _state.update { it.copy(pingMs = rtt) }
            }
        }
    }

    fun updateHostConfig(config: LanRoomConfig) {
        if (!_state.value.isHost) return
        _state.update { it.copy(config = config) }
        broadcastLobbyState()
        scope.launch {
            signaling.updateRoom(_state.value.roomId, trackId = config.trackId, categoryId = config.category.id)
        }
    }

    fun selectLocalCar(carId: String, paletteId: String?) {
        val st = _state.value
        if (st.isHost) {
            val updated = st.players.map { if (it.slotIndex == 0) it.copy(carId = carId, paletteId = paletteId) else it }
            _state.update { it.copy(players = updated) }
            broadcastLobbyState()
        } else if (st.role == LanRole.CLIENT) {
            transport.sendControl(
                clientHostUid,
                JSONObject().put("t", "car").put("carId", carId).apply {
                    if (paletteId != null) put("pal", paletteId)
                }.toString()
            )
        }
    }

    fun toggleClientReady() {
        if (_state.value.role != LanRole.CLIENT) return
        transport.sendControl(clientHostUid, JSONObject().put("t", "ready").toString())
    }

    fun kickPlayer(slotIndex: Int) {
        if (!_state.value.isHost || slotIndex == 0) return
        val peerUid = slotToPeerUid[slotIndex] ?: return
        transport.sendControl(peerUid, JSONObject().put("t", "closed").put("m", "Removido pelo líder.").toString())
        transport.closePeer(peerUid)
    }

    fun hostStartRace() {
        val st = _state.value
        if (!st.isHost) return
        val pickups = onHostStartRace(st.config, st.players)
        raceActive = true
        hostPausedBy = null
        _state.update { it.copy(phase = LanPhase.RACING, pausedByName = null) }
        broadcastControlJson(
            JSONObject().apply {
                put("t", "start")
                put("cfg", LanCodec.encodeConfig(st.config))
                put("players", LanCodec.encodePlayers(st.players))
                put("pk", LanCodec.encodePickupTypes(pickups))
            }
        )
        scope.launch { signaling.updateRoom(st.roomId, status = "racing") }
    }

    fun broadcastRaceSnapshot(snap: LanRaceSnapshot, includeWorld: Boolean = true) {
        if (!_state.value.isHost) return
        if (includeWorld) {
            broadcastControlJson(LanCodec.encodeRaceSnapshot(snap, includeWorld = true))
        } else {
            transport.broadcastPose(LanCodec.encodeBinaryPose(snap))
        }
    }

    fun sendClientInput(frame: LanInputFrame) {
        val st = _state.value
        if (st.role != LanRole.CLIENT) return
        val tk = peerTokens[st.localPlayerIndex] ?: ""
        val bytes = LanCodec.encodeBinaryInput(st.localPlayerIndex, tk, clientInputSeq.incrementAndGet(), frame)
        transport.sendPose(clientHostUid, bytes)
    }

    fun sendClientPowerUpFire(slot: Int, backward: Boolean?) {
        if (_state.value.role != LanRole.CLIENT) return
        val obj = JSONObject().put("t", "pu").put("a", "fire").put("s", slot)
        backward?.let { obj.put("b", it) }
        transport.sendControl(clientHostUid, obj.toString())
    }

    fun sendClientPowerUpDrop(slot: Int) {
        if (_state.value.role != LanRole.CLIENT) return
        transport.sendControl(clientHostUid, JSONObject().put("t", "pu").put("a", "drop").put("s", slot).toString())
    }

    fun requestPauseToggle() {
        val st = _state.value
        if (st.isHost) {
            val nextPaused = hostPausedBy == null
            hostPausedBy = if (nextPaused) st.playerName else null
            _state.update { it.copy(phase = if (nextPaused) LanPhase.PAUSED else LanPhase.RACING, pausedByName = hostPausedBy) }
            onPauseChanged(nextPaused, hostPausedBy)
            broadcastControlJson(JSONObject().put("t", "pause").put("p", nextPaused).put("by", hostPausedBy ?: ""))
        } else if (st.role == LanRole.CLIENT) {
            transport.sendControl(clientHostUid, JSONObject().put("t", "pause").toString())
        }
    }

    fun returnToLobbyFromRace() {
        val st = _state.value
        if (!st.isHost) return
        raceActive = false
        hostPausedBy = null
        val cleaned = st.players.filter { it.connected }.map { it.copy(isAiControlled = false, isReady = it.isHost) }
        _state.update { it.copy(phase = LanPhase.LOBBY, players = cleaned, pausedByName = null) }
        broadcastLobbyState()
        scope.launch { signaling.updateRoom(st.roomId, status = "lobby", playerCount = cleaned.size) }
    }

    fun clearError() {
        _state.update { it.copy(errorMessage = null) }
    }

    fun leaveLobbyOrRace() {
        val st = _state.value
        val roomId = st.roomId
        val isHost = st.isHost
        val myUid = signaling.currentUserId()
        if (isHost && roomId.isNotBlank()) {
            broadcastControlJson(JSONObject().put("t", "closed").put("m", "O líder encerrou a sala."))
            scope.launch { signaling.deleteRoom(roomId) }
        } else if (st.role == LanRole.CLIENT && roomId.isNotBlank() && myUid != null) {
            scope.launch { signaling.deletePeer(roomId, myUid) }
        }
        stopAll()
    }

    fun stopAll() {
        stopScanning()
        signalJob?.cancel(); signalJob = null
        pingJob?.cancel(); pingJob = null
        heartbeatJob?.cancel(); heartbeatJob = null
        connectTimeoutJob?.cancel(); connectTimeoutJob = null
        transport.closeAll()
        peerUidToSlot.clear()
        slotToPeerUid.clear()
        peerTokens.clear()
        peerPingMs.clear()
        handledOfferHashByPeer.clear()
        localCandidatesByPeer.clear()
        candidateWriteReadyByPeer.clear()
        clientAnswerReceived = false
        raceActive = false
        hostPausedBy = null
        clientHostUid = ""
        _state.update {
            it.copy(
                role = LanRole.NONE,
                phase = LanPhase.BROWSER,
                roomId = "",
                roomCode = "",
                players = emptyList(),
                pausedByName = null,
                statusMessage = null,
                pingMs = -1
            )
        }
    }

    private fun startHeartbeatLoop(roomId: String) {
        heartbeatJob?.cancel()
        heartbeatJob = scope.launch {
            while (isActive) {
                delay(25_000L)
                val st = _state.value
                if (!st.isHost || st.roomId != roomId) break
                signaling.touchRoom(roomId)
            }
        }
    }

    private fun startPingLoop() {
        pingJob?.cancel()
        pingJob = scope.launch {
            while (isActive) {
                val ts = SystemClock.elapsedRealtime()
                val msg = JSONObject().put("t", "ping").put("ts", ts).toString()
                if (_state.value.isHost) {
                    transport.broadcastControl(msg)
                } else if (_state.value.role == LanRole.CLIENT && clientHostUid.isNotBlank()) {
                    transport.sendControl(clientHostUid, msg)
                }
                delay(1800L)
            }
        }
    }

    private fun broadcastLobbyState() {
        val st = _state.value
        broadcastControlJson(
            JSONObject().apply {
                put("t", "lobby")
                put("cfg", LanCodec.encodeConfig(st.config))
                put("players", LanCodec.encodePlayers(st.players))
            }
        )
    }

    private fun broadcastControlJson(obj: JSONObject) {
        transport.broadcastControl(obj.toString())
    }

    private fun computeHostAvgPing(): Int {
        val vals = peerPingMs.values.filter { it > 0 }
        return if (vals.isEmpty()) -1 else vals.sum() / vals.size
    }

    private fun generateRoomCode(): String {
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        return (1..4).map { chars[(Math.random() * chars.length).toInt()] }.joinToString("")
    }
}
