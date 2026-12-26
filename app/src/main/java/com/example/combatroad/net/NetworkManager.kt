package com.example.combatroad.net

import com.example.combatroad.model.CarSpec
import com.example.combatroad.game.Catalog
import com.example.combatroad.model.RacerState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.SocketTimeoutException
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.SecureRandom
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.random.Random

/**
 * Snapshot imutável dos 5 valores 3D recebidos/enviados em cada pacote UDP de 20 bytes.
 * Publicado via AtomicReference para leitura livre de race conditions e sem tearing na thread OpenGL.
 */
data class RemoteCarPose(
    val x: Float,
    val y: Float,
    val z: Float,
    val heading: Float,
    val speed: Float,
    val timestampNs: Long = System.nanoTime()
)

enum class P2pStatus {
    IDLE,
    HOSTING,
    JOINING,
    CONNECTED,
    ERROR
}

data class P2pUiState(
    val status: P2pStatus = P2pStatus.IDLE,
    val roomCode: String = "",
    val publicEndpoint: String = "",
    val message: String = ""
)

/**
 * Hook opcional para sinalização HTTP/Firebase leve usada apenas no momento de conectar pela internet.
 * Permite mapear um código curto de 4 caracteres ("AB12") -> "ipPublico:porta".
 */
interface SignalingProvider {
    suspend fun publishRoom(code: String, endpoint: String): Boolean
    suspend fun lookupRoom(code: String): String?
}

/**
 * Gerenciador de multiplayer P2P 100% Kotlin nativo sobre UDP puro (DatagramSocket).
 *
 * Garantias de performance e segurança:
 * - Zero WebView / Zero JS / Zero PeerJS / Zero dependências externas pesadas.
 * - Pacote de estado com EXATAMENTE 20 bytes (5 Floats Little-Endian: x, y, z, heading, speed).
 * - Buffers ByteBuffer e DatagramPacket pré-alocados e reutilizados no loop fixo de 30Hz (33ms).
 * - Toda I/O de rede isolada em Dispatchers.IO.
 * - Transferência thread-safe para a thread OpenGL via AtomicReference + @Volatile.
 * - Descoberta instantânea na rede local via UDP broadcast e suporte a STUN (RFC 5389) +
 *   sinalização opcional/IP direto para conexões pela internet (NAT traversal / hole punching).
 */
class NetworkManager(
    private val signaling: SignalingProvider? = null
) {
    companion object {
        const val STATE_PACKET_BYTES = 20 // 5 Floats * 4 bytes
        const val SEND_INTERVAL_MS = 33L  // ~30 envios por segundo
        const val DEFAULT_PORT = 47921
        private const val STUN_HOST = "stun.l.google.com"
        private const val STUN_PORT = 19302
        private const val STUN_MAGIC_COOKIE = 0x2112A442
        private const val DISCONNECT_TIMEOUT_MS = 5000L
        private const val KEEPALIVE_INTERVAL_MS = 1000L
        private const val CONTROL_PREFIX = "CR2P|"
        private const val ROOM_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"

        /**
         * Descoberta STUN (RFC 5389) reutilizável por LanNetworkManager ou Firebase signaling futuro.
         * Executa em socket efêmero sem interferir na sala local.
         */
        fun discoverStunEndpointOnce(): String? {
            return try {
                DatagramSocket().use { sock ->
                    sock.soTimeout = 900
                    val req = ByteBuffer.allocate(20).order(ByteOrder.BIG_ENDIAN)
                    req.putShort(0x0001.toShort())
                    req.putShort(0x0000.toShort())
                    req.putInt(STUN_MAGIC_COOKIE)
                    val txId = ByteArray(12)
                    Random.nextBytes(txId)
                    req.put(txId)
                    val stunAddr = InetSocketAddress(InetAddress.getByName(STUN_HOST), STUN_PORT)
                    sock.send(DatagramPacket(req.array(), 20, stunAddr))

                    val respBytes = ByteArray(256)
                    val respPacket = DatagramPacket(respBytes, respBytes.size)
                    sock.receive(respPacket)
                    val bb = ByteBuffer.wrap(respBytes, 0, respPacket.length).order(ByteOrder.BIG_ENDIAN)
                    if (respPacket.length < 20 || bb.getShort().toInt() != 0x0101) return null
                    val msgLen = bb.getShort().toInt() and 0xFFFF
                    if (bb.getInt() != STUN_MAGIC_COOKIE) return null
                    bb.position(20)
                    var offset = 20
                    while (offset + 4 <= 20 + msgLen && offset + 4 <= respPacket.length) {
                        val attrType = bb.getShort().toInt() and 0xFFFF
                        val attrLen = bb.getShort().toInt() and 0xFFFF
                        offset += 4
                        if (attrType == 0x0020 && attrLen >= 8) {
                            bb.get()
                            val family = bb.get().toInt() and 0xFF
                            if (family == 0x01) {
                                val port = (bb.getShort().toInt() and 0xFFFF) xor (STUN_MAGIC_COOKIE ushr 16)
                                val xIp = bb.getInt() xor STUN_MAGIC_COOKIE
                                val a = (xIp ushr 24) and 0xFF
                                val b = (xIp ushr 16) and 0xFF
                                val c = (xIp ushr 8) and 0xFF
                                val d = xIp and 0xFF
                                return "$a.$b.$c.$d:$port"
                            }
                        }
                        val padded = (attrLen + 3) and 3.inv()
                        offset += padded
                        if (offset <= bb.limit()) bb.position(offset) else break
                    }
                    null
                }
            } catch (_: Exception) {
                null
            }
        }
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var socket: DatagramSocket? = null
    private var sendJob: Job? = null
    private var recvJob: Job? = null

    // Estado exposto para UI Compose
    private val _uiState = MutableStateFlow(P2pUiState())
    val uiState: StateFlow<P2pUiState> = _uiState.asStateFlow()

    // Flags leves e thread-safe para leitura direta no loop de jogo / renderização
    @Volatile var isConnected: Boolean = false
        private set
    @Volatile var roomCode: String = ""
        private set
    @Volatile var publicEndpoint: String = ""
        private set
    @Volatile private var remoteAddress: InetSocketAddress? = null
    @Volatile private var lastPacketReceivedMs: Long = 0L
    @Volatile private var isHostRole: Boolean = false

    // AtomicReference garante leitura atômica e consistente dos 5 valores (sem misturar frames)
    private val localPoseRef = AtomicReference<RemoteCarPose?>(null)
    private val remotePoseRef = AtomicReference<RemoteCarPose?>(null)

    // Objeto visual isolado (sem física/colisão pesada) — atualizado e lido exclusivamente na thread OpenGL
    @Volatile var remoteOpponent: RacerState? = null
        private set
    @Volatile private var opponentCarSpec: CarSpec = Catalog.findCarById("sakura-drift")

    // Callback opcional disparado quando um novo pacote de oponente chega (em Dispatchers.IO)
    private var opponentCallback: ((RemoteCarPose) -> Unit)? = null

    // Buffers reutilizáveis para envio (exclusivo da sendJob) — zero alocação no loop de 30Hz
    private val sendBytes = ByteArray(STATE_PACKET_BYTES)
    private val sendBuffer: ByteBuffer = ByteBuffer.wrap(sendBytes).order(ByteOrder.LITTLE_ENDIAN)
    private val sendPacket = DatagramPacket(sendBytes, STATE_PACKET_BYTES)

    // Buffer reutilizável para recebimento (exclusivo da recvJob)
    private val recvBytes = ByteArray(128)
    private val recvBuffer: ByteBuffer = ByteBuffer.wrap(recvBytes).order(ByteOrder.LITTLE_ENDIAN)
    private val recvPacket = DatagramPacket(recvBytes, recvBytes.size)

    fun onOpponentUpdate(listener: (RemoteCarPose) -> Unit) {
        opponentCallback = listener
    }

    /**
     * Define o modelo visual usado para desenhar o carro do oponente (chamado apenas quando conecta/muda carro).
     */
    fun setOpponentCar(carSpec: CarSpec, colorHex: Int = carSpec.primaryHex) {
        opponentCarSpec = carSpec
        val existing = remoteOpponent
        remoteOpponent = RacerState(
            id = "p2p_remote_opponent",
            name = "RIVAL",
            isPlayer = false,
            isRemoteLanHuman = true,
            carSpec = carSpec,
            colorHex = colorHex,
            x = existing?.x ?: 0f,
            y = existing?.y ?: 0f,
            z = existing?.z ?: 0f,
            heading = existing?.heading ?: 0f,
            speed = existing?.speed ?: 0f
        )
    }

    /**
     * Injeção ultra-leve chamada dentro de CombatRoadEngine.stepFrame.
     * Apenas publica a última pose local em memória (sem bloquear I/O nem tocar em sockets).
     */
    fun sendMyState(x: Float, y: Float, z: Float, heading: Float, speed: Float) {
        if (!isConnected) return
        localPoseRef.set(RemoteCarPose(x, y, z, heading, speed))
    }

    /**
     * Chamado na thread OpenGL dentro de stepFrame para interpolar suavemente (lerp)
     * o objeto visual remoteOpponent nos 3 eixos (x, y, z) e no ângulo (heading).
     * Retorna null se ainda não houver conexão ou pacote recebido.
     */
    fun stepRemoteVisual(dt: Float): RacerState? {
        if (!isConnected) return null
        val target = remotePoseRef.get() ?: return null
        var visual = remoteOpponent
        if (visual == null) {
            visual = RacerState(
                id = "p2p_remote_opponent",
                name = "RIVAL",
                isPlayer = false,
                isRemoteLanHuman = true,
                carSpec = opponentCarSpec,
                colorHex = opponentCarSpec.primaryHex,
                x = target.x,
                y = target.y,
                z = target.z,
                heading = target.heading,
                speed = target.speed
            )
            remoteOpponent = visual
            return visual
        }

        val errDist = hypot(target.x - visual.x, target.z - visual.z)
        if (errDist > 22f) {
            // Salto muito grande (ex.: início de corrida/respawn): encaixa direto sem arrastar pela pista
            visual.x = target.x
            visual.y = target.y
            visual.z = target.z
            visual.heading = target.heading
        } else {
            // Suavização exponencial independente de FPS (equivalente a lerp suave)
            val rate = if (errDist > 4f) 18f else 13f
            val alpha = (1f - exp(-rate * dt.coerceIn(0.001f, 0.05f))).coerceIn(0.05f, 1f)
            visual.x += (target.x - visual.x) * alpha
            visual.y += (target.y - visual.y) * alpha
            visual.z += (target.z - visual.z) * alpha
            visual.heading = normalizeAngle(visual.heading + normalizeAngle(target.heading - visual.heading) * alpha)
        }

        visual.speed = target.speed
        visual.wheelSpin = (visual.wheelSpin + (visual.speed / 0.36f) * dt) % (2f * PI.toFloat())
        return visual
    }

    /**
     * Cria uma sala P2P, gera código curto de 4 caracteres, abre o socket UDP e tenta descobrir
     * o endpoint público via STUN (para internet) enquanto também responde broadcast na rede local.
     */
    fun createRoom() {
        close()
        val code = generateRoomCode()
        roomCode = code
        isHostRole = true
        _uiState.value = P2pUiState(
            status = P2pStatus.HOSTING,
            roomCode = code,
            message = "Aguardando jogador..."
        )

        scope.launch {
            try {
                val sock = DatagramSocket(DEFAULT_PORT).apply {
                    broadcast = true
                    soTimeout = 400
                }
                socket = sock

                // Descobre IP:Porta público via STUN para conexão pela internet (opcional, sem bloquear LAN)
                val stunEndpoint = discoverPublicEndpoint(sock)
                if (stunEndpoint != null) {
                    publicEndpoint = stunEndpoint
                    signaling?.publishRoom(code, stunEndpoint)
                }
                _uiState.value = P2pUiState(
                    status = P2pStatus.HOSTING,
                    roomCode = code,
                    publicEndpoint = publicEndpoint,
                    message = if (publicEndpoint.isNotEmpty()) "Sala $code ($publicEndpoint)" else "Sala $code pronta"
                )

                startReceiveLoop(sock)
                startSendLoop(sock)
            } catch (e: Exception) {
                _uiState.value = P2pUiState(
                    status = P2pStatus.ERROR,
                    roomCode = code,
                    message = "Falha ao abrir sala UDP: ${e.message ?: "erro"}"
                )
            }
        }
    }

    /**
     * Entra em uma sala usando código curto de 4 caracteres.
     * - Na rede local (Wi-Fi/Hotspot): encontra automaticamente por broadcast UDP.
     * - Na internet: usa signalingProvider (se configurado) ou directEndpoint ("ip:porta").
     */
    fun joinRoom(rawCode: String, directEndpoint: String? = null) {
        val code = rawCode.trim().uppercase()
        if (code.length != 4 && directEndpoint.isNullOrBlank()) {
            _uiState.value = P2pUiState(
                status = P2pStatus.ERROR,
                message = "Digite o código de 4 caracteres."
            )
            return
        }

        close()
        roomCode = code
        isHostRole = false
        _uiState.value = P2pUiState(
            status = P2pStatus.JOINING,
            roomCode = code,
            message = "Conectando à sala $code..."
        )

        scope.launch {
            try {
                val sock = DatagramSocket().apply {
                    broadcast = true
                    soTimeout = 400
                }
                socket = sock

                val stunEndpoint = discoverPublicEndpoint(sock)
                if (stunEndpoint != null) {
                    publicEndpoint = stunEndpoint
                }

                // Resolve alvo via IP direto, sinalização externa (se fornecida) ou broadcast LAN
                val resolved = directEndpoint?.trim()?.takeIf { it.isNotEmpty() }
                    ?: signaling?.lookupRoom(code)
                val targetAddr = resolved?.let { parseEndpoint(it, DEFAULT_PORT) }
                if (targetAddr != null) {
                    remoteAddress = targetAddr
                }

                startReceiveLoop(sock)
                startSendLoop(sock)

                // Envia pacotes de handshake/hole-punching até receber ACK ou timeout
                val joinMsg = "${CONTROL_PREFIX}JOIN|$code".toByteArray(Charsets.UTF_8)
                val broadcastTargets = collectBroadcastAddresses(DEFAULT_PORT)
                var attempts = 0
                while (isActive && !isConnected && attempts < 20) {
                    val directTarget = remoteAddress
                    if (directTarget != null) {
                        try {
                            sock.send(DatagramPacket(joinMsg, joinMsg.size, directTarget))
                        } catch (_: Exception) {
                            // Continua tentando em caso de perda momentânea de rede
                        }
                    } else {
                        for (bcast in broadcastTargets) {
                            try {
                                sock.send(DatagramPacket(joinMsg, joinMsg.size, bcast))
                            } catch (_: Exception) {
                            }
                        }
                    }
                    attempts++
                    delay(300L)
                }

                if (!isConnected && isActive) {
                    _uiState.value = P2pUiState(
                        status = P2pStatus.ERROR,
                        roomCode = code,
                        publicEndpoint = publicEndpoint,
                        message = "Sala não encontrada."
                    )
                }
            } catch (e: Exception) {
                _uiState.value = P2pUiState(
                    status = P2pStatus.ERROR,
                    roomCode = code,
                    message = "Erro ao conectar: ${e.message ?: "erro"}"
                )
            }
        }
    }

    /**
     * Loop de envio fixo a 30Hz (33ms), enviando exclusivamente um ByteBuffer de 20 bytes
     * com [x, y, z, heading, speed] diretamente via UDP puro (zero JSON, zero GC).
     */
    private fun startSendLoop(sock: DatagramSocket) {
        sendJob?.cancel()
        sendJob = scope.launch {
            var lastKeepAliveMs = System.currentTimeMillis()
            val pingBytes = "${CONTROL_PREFIX}PING".toByteArray(Charsets.UTF_8)

            while (isActive && !sock.isClosed) {
                val peer = remoteAddress
                val pose = localPoseRef.get()
                if (peer != null && pose != null) {
                    sendBuffer.clear()
                    sendBuffer.putFloat(pose.x)
                    sendBuffer.putFloat(pose.y)
                    sendBuffer.putFloat(pose.z)
                    sendBuffer.putFloat(pose.heading)
                    sendBuffer.putFloat(pose.speed)
                    sendPacket.setSocketAddress(peer)
                    sendPacket.length = STATE_PACKET_BYTES
                    try {
                        sock.send(sendPacket)
                    } catch (_: Exception) {
                        // UDP estilo fire-and-forget: nunca congela esperando reenvio
                    }
                } else if (peer != null) {
                    // Mantém mapeamento NAT vivo antes da corrida começar
                    val now = System.currentTimeMillis()
                    if (now - lastKeepAliveMs >= KEEPALIVE_INTERVAL_MS) {
                        lastKeepAliveMs = now
                        try {
                            sock.send(DatagramPacket(pingBytes, pingBytes.size, peer))
                        } catch (_: Exception) {
                        }
                    }
                }

                // Detecta desconexão silenciosa se parar de receber pacotes por 5s
                if (isConnected && lastPacketReceivedMs > 0L) {
                    if (System.currentTimeMillis() - lastPacketReceivedMs > DISCONNECT_TIMEOUT_MS) {
                        markDisconnected("Oponente desconectou.")
                    }
                }

                delay(SEND_INTERVAL_MS)
            }
        }
    }

    /**
     * Loop de recebimento assíncrono em Dispatchers.IO.
     * Pacotes de exatamente 20 bytes são decodificados diretamente como 5 Floats.
     * Qualquer outro tamanho é tratado como mensagem leve de controle (JOIN/ACK/PING).
     */
    private fun startReceiveLoop(sock: DatagramSocket) {
        recvJob?.cancel()
        recvJob = scope.launch {
            val ackBytes = "${CONTROL_PREFIX}ACK|${roomCode}".toByteArray(Charsets.UTF_8)

            while (isActive && !sock.isClosed) {
                try {
                    recvPacket.length = recvBytes.size
                    sock.receive(recvPacket)
                    val len = recvPacket.length
                    val sender = InetSocketAddress(recvPacket.address, recvPacket.port)

                    if (len == STATE_PACKET_BYTES) {
                        recvBuffer.clear()
                        recvBuffer.limit(STATE_PACKET_BYTES)
                        val x = recvBuffer.getFloat()
                        val y = recvBuffer.getFloat()
                        val z = recvBuffer.getFloat()
                        val heading = recvBuffer.getFloat()
                        val speed = recvBuffer.getFloat()

                        if (remoteAddress == null) remoteAddress = sender
                        lastPacketReceivedMs = System.currentTimeMillis()
                        if (!isConnected) markConnected(sender)

                        val pose = RemoteCarPose(x, y, z, heading, speed)
                        remotePoseRef.set(pose)
                        opponentCallback?.invoke(pose)
                    } else if (len > CONTROL_PREFIX.length) {
                        val msg = String(recvBytes, 0, len, Charsets.UTF_8)
                        when {
                            msg.startsWith("${CONTROL_PREFIX}JOIN|") && isHostRole -> {
                                val reqCode = msg.substringAfter("${CONTROL_PREFIX}JOIN|").trim().uppercase()
                                if (reqCode == roomCode) {
                                    remoteAddress = sender
                                    lastPacketReceivedMs = System.currentTimeMillis()
                                    markConnected(sender)
                                    sock.send(DatagramPacket(ackBytes, ackBytes.size, sender))
                                }
                            }
                            msg.startsWith("${CONTROL_PREFIX}ACK|") && !isHostRole -> {
                                remoteAddress = sender
                                lastPacketReceivedMs = System.currentTimeMillis()
                                markConnected(sender)
                            }
                            msg == "${CONTROL_PREFIX}PING" -> {
                                if (sender == remoteAddress) {
                                    lastPacketReceivedMs = System.currentTimeMillis()
                                }
                            }
                        }
                    }
                } catch (_: SocketTimeoutException) {
                    // Timeout normal para manter o loop responsivo ao cancelamento
                } catch (_: Exception) {
                    if (!isActive || sock.isClosed) break
                }
            }
        }
    }

    private fun markConnected(peer: InetSocketAddress) {
        isConnected = true
        lastPacketReceivedMs = System.currentTimeMillis()
        _uiState.value = P2pUiState(
            status = P2pStatus.CONNECTED,
            roomCode = roomCode,
            publicEndpoint = publicEndpoint,
            message = "Conectado (${peer.address.hostAddress ?: "peer"})"
        )
    }

    private fun markDisconnected(reason: String) {
        isConnected = false
        remotePoseRef.set(null)
        remoteOpponent = null
        _uiState.value = P2pUiState(
            status = P2pStatus.IDLE,
            roomCode = "",
            publicEndpoint = publicEndpoint,
            message = reason
        )
    }

    /**
     * Descoberta leve de IP:Porta público via STUN (RFC 5389) usando o próprio DatagramSocket.
     * Falha silenciosamente em redes fechadas para manter LAN 100% funcional.
     */
    private fun discoverPublicEndpoint(sock: DatagramSocket): String? {
        return try {
            val req = ByteBuffer.allocate(20).order(ByteOrder.BIG_ENDIAN)
            req.putShort(0x0001.toShort()) // Binding Request
            req.putShort(0x0000.toShort()) // Message length = 0
            req.putInt(STUN_MAGIC_COOKIE)
            val txId = ByteArray(12)
            Random.nextBytes(txId)
            req.put(txId)

            val stunAddr = InetSocketAddress(InetAddress.getByName(STUN_HOST), STUN_PORT)
            sock.send(DatagramPacket(req.array(), 20, stunAddr))

            val prevTimeout = sock.soTimeout
            sock.soTimeout = 900
            val respBytes = ByteArray(256)
            val respPacket = DatagramPacket(respBytes, respBytes.size)
            sock.receive(respPacket)
            sock.soTimeout = prevTimeout

            val bb = ByteBuffer.wrap(respBytes, 0, respPacket.length).order(ByteOrder.BIG_ENDIAN)
            if (respPacket.length < 20 || bb.getShort().toInt() != 0x0101) return null
            val msgLen = bb.getShort().toInt() and 0xFFFF
            if (bb.getInt() != STUN_MAGIC_COOKIE) return null
            bb.position(20)

            var offset = 20
            while (offset + 4 <= 20 + msgLen && offset + 4 <= respPacket.length) {
                val attrType = bb.getShort().toInt() and 0xFFFF
                val attrLen = bb.getShort().toInt() and 0xFFFF
                offset += 4
                if (attrType == 0x0020 && attrLen >= 8) { // XOR-MAPPED-ADDRESS (IPv4)
                    bb.get() // reserved
                    val family = bb.get().toInt() and 0xFF
                    if (family == 0x01) {
                        val xPort = bb.getShort().toInt() and 0xFFFF
                        val port = xPort xor (STUN_MAGIC_COOKIE ushr 16)
                        val xIp = bb.getInt() xor STUN_MAGIC_COOKIE
                        val a = (xIp ushr 24) and 0xFF
                        val b = (xIp ushr 16) and 0xFF
                        val c = (xIp ushr 8) and 0xFF
                        val d = xIp and 0xFF
                        return "$a.$b.$c.$d:$port"
                    }
                }
                val padded = (attrLen + 3) and 3.inv()
                offset += padded
                if (offset <= bb.limit()) bb.position(offset) else break
            }
            null
        } catch (_: Exception) {
            null
        }
    }

    private fun collectBroadcastAddresses(port: Int): List<InetSocketAddress> {
        val targets = LinkedHashSet<InetSocketAddress>()
        try {
            val ifaces = NetworkInterface.getNetworkInterfaces()
            while (ifaces != null && ifaces.hasMoreElements()) {
                val iface = ifaces.nextElement()
                if (!iface.isUp || iface.isLoopback) continue
                for (ia in iface.interfaceAddresses) {
                    val bcast = ia.broadcast ?: continue
                    targets.add(InetSocketAddress(bcast, port))
                }
            }
        } catch (_: Exception) {
        }
        try {
            targets.add(InetSocketAddress(InetAddress.getByName("255.255.255.255"), port))
        } catch (_: Exception) {
        }
        return targets.toList()
    }

    private fun parseEndpoint(raw: String, fallbackPort: Int): InetSocketAddress? {
        return try {
            val parts = raw.trim().split(":")
            val host = parts[0].trim()
            if (host.isEmpty()) return null
            val port = parts.getOrNull(1)?.trim()?.toIntOrNull() ?: fallbackPort
            InetSocketAddress(InetAddress.getByName(host), port.coerceIn(1, 65535))
        } catch (_: Exception) {
            null
        }
    }

    private fun generateRoomCode(): String {
        val rng = SecureRandom()
        return buildString(4) {
            repeat(4) { append(ROOM_CHARS[rng.nextInt(ROOM_CHARS.length)]) }
        }
    }

    private fun normalizeAngle(angle: Float): Float {
        var a = angle
        while (a > PI.toFloat()) a -= 2f * PI.toFloat()
        while (a < -PI.toFloat()) a += 2f * PI.toFloat()
        return a
    }

    /**
     * Fecha socket e cancela coroutines de rede sem afetar o loop principal do jogo.
     */
    fun close() {
        isConnected = false
        remoteAddress = null
        lastPacketReceivedMs = 0L
        localPoseRef.set(null)
        remotePoseRef.set(null)
        remoteOpponent = null
        sendJob?.cancel()
        sendJob = null
        recvJob?.cancel()
        recvJob = null
        try {
            socket?.close()
        } catch (_: Exception) {
        }
        socket = null
        _uiState.value = P2pUiState(status = P2pStatus.IDLE)
    }

    fun release() {
        close()
        scope.cancel()
    }
}
