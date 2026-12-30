package com.example.combatroad.lan

import android.content.Context
import android.util.Log
import org.webrtc.DataChannel
import org.webrtc.IceCandidate
import org.webrtc.MediaConstraints
import org.webrtc.MediaStream
import org.webrtc.PeerConnection
import org.webrtc.PeerConnectionFactory
import org.webrtc.RtpReceiver
import org.webrtc.SdpObserver
import org.webrtc.SessionDescription
import java.nio.ByteBuffer
import java.nio.charset.StandardCharsets
import java.util.Collections
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Lightweight data-only WebRTC P2P transport using free public STUN servers.
 * Uses two DataChannels per peer:
 *  - "control": reliable & ordered (lobby state, config, ready, power-ups, pause, ping)
 *  - "pose": unreliable & unordered (maxRetransmits = 0) for minimal-latency race updates
 */
class WebRtcP2pTransport(
    context: Context,
    private val onControlMessage: (peerUid: String, json: String) -> Unit,
    private val onPoseMessage: (peerUid: String, bytes: ByteArray) -> Unit,
    private val onPeerConnected: (peerUid: String) -> Unit,
    private val onPeerDisconnected: (peerUid: String, reason: String) -> Unit,
    private val onIceCandidateLocal: (peerUid: String, serialized: String) -> Unit,
    private val onIceStateChanged: (peerUid: String, state: PeerConnection.IceConnectionState) -> Unit = { _, _ -> }
) {
    private val appContext = context.applicationContext

    private class PeerSlot(
        val peerUid: String,
        var connection: PeerConnection? = null,
        @Volatile var controlChannel: DataChannel? = null,
        @Volatile var poseChannel: DataChannel? = null,
        val appliedCandidates: MutableSet<String> = ConcurrentHashMap.newKeySet(),
        val pendingRemoteCandidates: MutableList<IceCandidate> = Collections.synchronizedList(mutableListOf()),
        val remoteDescriptionSet: AtomicBoolean = AtomicBoolean(false),
        val notifiedConnected: AtomicBoolean = AtomicBoolean(false),
        val closed: AtomicBoolean = AtomicBoolean(false)
    )

    private val peers = ConcurrentHashMap<String, PeerSlot>()

    private fun ensureFactory(): PeerConnectionFactory {
        synchronized(FACTORY_LOCK) {
            sharedFactory?.let { return it }
            PeerConnectionFactory.initialize(
                PeerConnectionFactory.InitializationOptions.builder(appContext)
                    .setEnableInternalTracer(false)
                    .createInitializationOptions()
            )
            val factory = PeerConnectionFactory.builder().createPeerConnectionFactory()
            sharedFactory = factory
            return factory
        }
    }

    private fun buildIceServers(): List<PeerConnection.IceServer> = listOf(
        PeerConnection.IceServer.builder("stun:stun.l.google.com:19302").createIceServer(),
        PeerConnection.IceServer.builder("stun:stun1.l.google.com:19302").createIceServer(),
        PeerConnection.IceServer.builder("stun:stun2.l.google.com:19302").createIceServer(),
        PeerConnection.IceServer.builder("stun:stun.cloudflare.com:3478").createIceServer(),
        PeerConnection.IceServer.builder("stun:stun.services.mozilla.com:3478").createIceServer(),
        PeerConnection.IceServer.builder("stun:global.stun.twilio.com:3478").createIceServer()
    )

    private fun flushPendingCandidates(slot: PeerSlot, pc: PeerConnection) {
        val queued = synchronized(slot.pendingRemoteCandidates) {
            if (slot.pendingRemoteCandidates.isEmpty()) return
            val copy = slot.pendingRemoteCandidates.toList()
            slot.pendingRemoteCandidates.clear()
            copy
        }
        for (cand in queued) {
            if (slot.closed.get()) break
            runCatching { pc.addIceCandidate(cand) }
        }
    }

    private fun createConnection(slot: PeerSlot): PeerConnection? {
        val factory = ensureFactory()
        val rtcConfig = PeerConnection.RTCConfiguration(buildIceServers()).apply {
            sdpSemantics = PeerConnection.SdpSemantics.UNIFIED_PLAN
            continualGatheringPolicy = PeerConnection.ContinualGatheringPolicy.GATHER_CONTINUALLY
            bundlePolicy = PeerConnection.BundlePolicy.MAXBUNDLE
        }
        val observer = object : PeerConnection.Observer {
            override fun onIceCandidate(candidate: IceCandidate?) {
                if (candidate == null || slot.closed.get()) return
                val mid = candidate.sdpMid ?: "0"
                val encoded = "$mid|${candidate.sdpMLineIndex}|${candidate.sdp}"
                onIceCandidateLocal(slot.peerUid, encoded)
            }

            override fun onIceCandidatesRemoved(candidates: Array<out IceCandidate>?) {}

            override fun onIceConnectionChange(state: PeerConnection.IceConnectionState?) {
                if (state == null || slot.closed.get()) return
                onIceStateChanged(slot.peerUid, state)
                when (state) {
                    PeerConnection.IceConnectionState.CONNECTED,
                    PeerConnection.IceConnectionState.COMPLETED -> {
                        if (slot.controlChannel?.state() == DataChannel.State.OPEN &&
                            slot.notifiedConnected.compareAndSet(false, true)
                        ) {
                            onPeerConnected(slot.peerUid)
                        }
                    }
                    PeerConnection.IceConnectionState.FAILED -> {
                        closePeer(slot.peerUid, "Falha NAT/STUN: rede restritiva impediu conexão direta.")
                    }
                    PeerConnection.IceConnectionState.CLOSED -> {
                        closePeer(slot.peerUid, "Conexão P2P encerrada.")
                    }
                    // DISCONNECTED is transient in WebRTC during ICE nomination or brief network jitter
                    PeerConnection.IceConnectionState.DISCONNECTED -> Unit
                    else -> Unit
                }
            }

            override fun onDataChannel(dc: DataChannel?) {
                if (dc == null || slot.closed.get()) return
                attachDataChannel(slot, dc)
            }

            override fun onSignalingChange(state: PeerConnection.SignalingState?) {}
            override fun onIceConnectionReceivingChange(receiving: Boolean) {}
            override fun onIceGatheringChange(state: PeerConnection.IceGatheringState?) {}
            override fun onAddStream(stream: MediaStream?) {}
            override fun onRemoveStream(stream: MediaStream?) {}
            override fun onRenegotiationNeeded() {}
            override fun onAddTrack(receiver: RtpReceiver?, streams: Array<out MediaStream>?) {}
        }
        return factory.createPeerConnection(rtcConfig, observer)
    }

    private fun attachDataChannel(slot: PeerSlot, dc: DataChannel) {
        val label = dc.label()
        if (label == CHANNEL_CONTROL) {
            slot.controlChannel = dc
        } else if (label == CHANNEL_POSE) {
            slot.poseChannel = dc
        }
        dc.registerObserver(object : DataChannel.Observer {
            override fun onBufferedAmountChange(previousAmount: Long) {}

            override fun onStateChange() {
                if (slot.closed.get()) return
                if (label == CHANNEL_CONTROL && dc.state() == DataChannel.State.OPEN) {
                    if (slot.notifiedConnected.compareAndSet(false, true)) {
                        onPeerConnected(slot.peerUid)
                    }
                } else if (label == CHANNEL_CONTROL && dc.state() == DataChannel.State.CLOSED) {
                    closePeer(slot.peerUid, "Canal de controle fechado.")
                }
            }

            override fun onMessage(buffer: DataChannel.Buffer?) {
                if (buffer == null || slot.closed.get()) return
                val data = buffer.data ?: return
                val bytes = ByteArray(data.remaining())
                data.get(bytes)
                if (label == CHANNEL_CONTROL || !buffer.binary) {
                    val json = String(bytes, StandardCharsets.UTF_8)
                    onControlMessage(slot.peerUid, json)
                } else if (label == CHANNEL_POSE) {
                    onPoseMessage(slot.peerUid, bytes)
                }
            }
        })
        // Guard race where DataChannel opens before registerObserver attaches
        if (!slot.closed.get() && label == CHANNEL_CONTROL && dc.state() == DataChannel.State.OPEN) {
            if (slot.notifiedConnected.compareAndSet(false, true)) {
                onPeerConnected(slot.peerUid)
            }
        }
    }

    fun startClientOffer(
        hostUid: String,
        onOfferCreated: (sdp: String) -> Unit,
        onError: (String) -> Unit
    ) {
        closePeer(hostUid, notify = false)
        val slot = PeerSlot(hostUid)
        peers[hostUid] = slot
        val pc = createConnection(slot) ?: run {
            peers.remove(hostUid)
            onError("Falha ao inicializar WebRTC no dispositivo.")
            return
        }
        slot.connection = pc

        val controlInit = DataChannel.Init().apply { ordered = true }
        val poseInit = DataChannel.Init().apply {
            ordered = false
            maxRetransmits = 0
        }
        attachDataChannel(slot, pc.createDataChannel(CHANNEL_CONTROL, controlInit))
        attachDataChannel(slot, pc.createDataChannel(CHANNEL_POSE, poseInit))

        pc.createOffer(object : SimpleSdpObserver() {
            override fun onCreateSuccess(desc: SessionDescription?) {
                if (desc == null || slot.closed.get()) return
                pc.setLocalDescription(object : SimpleSdpObserver() {
                    override fun onSetSuccess() {
                        if (!slot.closed.get()) onOfferCreated(desc.description)
                    }
                    override fun onSetFailure(error: String?) {
                        onError("Falha ao configurar SDP local: ${error ?: "erro"}")
                    }
                }, desc)
            }
            override fun onCreateFailure(error: String?) {
                onError("Falha ao criar oferta P2P: ${error ?: "erro"}")
            }
        }, MediaConstraints())
    }

    fun acceptClientOfferAndCreateAnswer(
        peerUid: String,
        offerSdp: String,
        onAnswerCreated: (sdp: String) -> Unit,
        onError: (String) -> Unit
    ) {
        closePeer(peerUid, notify = false)
        val slot = PeerSlot(peerUid)
        peers[peerUid] = slot
        val pc = createConnection(slot) ?: run {
            peers.remove(peerUid)
            onError("Falha ao criar conexão P2P para $peerUid.")
            return
        }
        slot.connection = pc

        val remoteOffer = SessionDescription(SessionDescription.Type.OFFER, offerSdp)
        pc.setRemoteDescription(object : SimpleSdpObserver() {
            override fun onSetSuccess() {
                if (slot.closed.get()) return
                slot.remoteDescriptionSet.set(true)
                flushPendingCandidates(slot, pc)
                pc.createAnswer(object : SimpleSdpObserver() {
                    override fun onCreateSuccess(desc: SessionDescription?) {
                        if (desc == null || slot.closed.get()) return
                        pc.setLocalDescription(object : SimpleSdpObserver() {
                            override fun onSetSuccess() {
                                if (!slot.closed.get()) onAnswerCreated(desc.description)
                            }
                            override fun onSetFailure(error: String?) {
                                onError("Falha ao salvar resposta P2P: ${error ?: "erro"}")
                            }
                        }, desc)
                    }
                    override fun onCreateFailure(error: String?) {
                        onError("Falha ao criar resposta P2P: ${error ?: "erro"}")
                    }
                }, MediaConstraints())
            }
            override fun onSetFailure(error: String?) {
                onError("Falha ao aplicar oferta P2P: ${error ?: "erro"}")
            }
        }, remoteOffer)
    }

    fun applyRemoteAnswer(peerUid: String, answerSdp: String) {
        val slot = peers[peerUid] ?: return
        val pc = slot.connection ?: return
        if (slot.closed.get() || pc.signalingState() != PeerConnection.SignalingState.HAVE_LOCAL_OFFER) return
        val remoteAnswer = SessionDescription(SessionDescription.Type.ANSWER, answerSdp)
        pc.setRemoteDescription(object : SimpleSdpObserver() {
            override fun onSetSuccess() {
                if (slot.closed.get()) return
                slot.remoteDescriptionSet.set(true)
                flushPendingCandidates(slot, pc)
            }
            override fun onSetFailure(error: String?) {
                Log.w("WebRtcP2p", "setRemoteDescription answer failed: $error")
            }
        }, remoteAnswer)
    }

    fun addRemoteCandidates(peerUid: String, serializedCandidates: List<String>) {
        val slot = peers[peerUid] ?: return
        val pc = slot.connection ?: return
        if (slot.closed.get()) return
        for (raw in serializedCandidates) {
            if (!slot.appliedCandidates.add(raw)) continue
            val parts = raw.split("|", limit = 3)
            if (parts.size < 3) continue
            val lineIdx = parts[1].toIntOrNull() ?: continue
            val cand = IceCandidate(parts[0], lineIdx, parts[2])
            if (slot.remoteDescriptionSet.get()) {
                runCatching { pc.addIceCandidate(cand) }
            } else {
                slot.pendingRemoteCandidates.add(cand)
            }
        }
    }

    fun sendControl(peerUid: String, json: String): Boolean {
        val slot = peers[peerUid] ?: return false
        val dc = slot.controlChannel ?: return false
        if (slot.closed.get() || dc.state() != DataChannel.State.OPEN) return false
        val bytes = json.toByteArray(StandardCharsets.UTF_8)
        return runCatching { dc.send(DataChannel.Buffer(ByteBuffer.wrap(bytes), false)) }.getOrDefault(false)
    }

    fun broadcastControl(json: String) {
        val bytes = json.toByteArray(StandardCharsets.UTF_8)
        peers.values.forEach { slot ->
            val dc = slot.controlChannel ?: return@forEach
            if (!slot.closed.get() && dc.state() == DataChannel.State.OPEN) {
                runCatching { dc.send(DataChannel.Buffer(ByteBuffer.wrap(bytes), false)) }
            }
        }
    }

    fun sendPose(peerUid: String, payload: ByteArray): Boolean {
        val slot = peers[peerUid] ?: return false
        val dc = slot.poseChannel ?: return false
        if (slot.closed.get() || dc.state() != DataChannel.State.OPEN) return false
        if (dc.bufferedAmount() > MAX_POSE_BUFFER_BYTES) return false
        return runCatching { dc.send(DataChannel.Buffer(ByteBuffer.wrap(payload), true)) }.getOrDefault(false)
    }

    fun broadcastPose(payload: ByteArray) {
        peers.values.forEach { slot ->
            val dc = slot.poseChannel ?: return@forEach
            if (!slot.closed.get() && dc.state() == DataChannel.State.OPEN && dc.bufferedAmount() <= MAX_POSE_BUFFER_BYTES) {
                runCatching { dc.send(DataChannel.Buffer(ByteBuffer.wrap(payload), true)) }
            }
        }
    }

    fun closePeer(peerUid: String, reason: String = "Desconectado", notify: Boolean = true) {
        val slot = peers.remove(peerUid) ?: return
        if (!slot.closed.compareAndSet(false, true)) return
        runCatching { slot.poseChannel?.close() }
        runCatching { slot.controlChannel?.close() }
        runCatching { slot.connection?.close() }
        runCatching { slot.connection?.dispose() }
        if (notify) {
            onPeerDisconnected(peerUid, reason)
        }
    }

    fun closeAll() {
        val keys = peers.keys.toList()
        keys.forEach { closePeer(it, notify = false) }
    }

    private open class SimpleSdpObserver : SdpObserver {
        override fun onCreateSuccess(desc: SessionDescription?) {}
        override fun onSetSuccess() {}
        override fun onCreateFailure(error: String?) {}
        override fun onSetFailure(error: String?) {}
    }

    companion object {
        private const val CHANNEL_CONTROL = "control"
        private const val CHANNEL_POSE = "pose"
        private const val MAX_POSE_BUFFER_BYTES = 16_384L
        private val FACTORY_LOCK = Any()
        @Volatile private var sharedFactory: PeerConnectionFactory? = null
    }
}
