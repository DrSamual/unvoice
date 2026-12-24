package com.example.unvoice.voice

import android.content.Context
import android.media.audiofx.AcousticEchoCanceler
import android.media.audiofx.NoiseSuppressor
import com.example.unvoice.data.models.CallState
import com.example.unvoice.data.models.TurnIceServerDto
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.webrtc.AudioSource
import org.webrtc.AudioTrack
import org.webrtc.DataChannel
import org.webrtc.IceCandidate
import org.webrtc.MediaConstraints
import org.webrtc.MediaStream
import org.webrtc.PeerConnection
import org.webrtc.PeerConnectionFactory
import org.webrtc.RtpReceiver
import org.webrtc.SdpObserver
import org.webrtc.SessionDescription
import org.webrtc.audio.JavaAudioDeviceModule

/**
 * Real WebRTC audio engine powered by stream-webrtc-android (DTLS-SRTP encrypted).
 * Buffers early remote SDP/ICE messages to prevent race conditions during async TURN setup.
 */
class WebRtcCallEngine(
    private val context: Context,
    private val onLocalOffer: (sdp: String) -> Unit,
    private val onLocalAnswer: (sdp: String) -> Unit,
    private val onIceCandidate: (sdpMid: String, sdpMLineIndex: Int, candidate: String) -> Unit,
    private val onCallStateChanged: (CallState) -> Unit
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val lock = Any()
    private var factory: PeerConnectionFactory? = null
    private var peerConnection: PeerConnection? = null
    private var audioSource: AudioSource? = null
    private var localAudioTrack: AudioTrack? = null
    private var statsJob: Job? = null

    // Signal buffering to prevent dropped offers/ICE when one peer finishes TURN setup first
    private var pendingRemoteOffer: String? = null
    private var pendingRemoteAnswer: String? = null
    private val pendingIceCandidates = mutableListOf<IceCandidate>()
    private var hasRemoteDescription = false

    private val _audioLevel = MutableStateFlow(0f)
    val audioLevel: StateFlow<Float> = _audioLevel.asStateFlow()

    var hardwareAecSupported: Boolean = false
        private set
    var hardwareNsSupported: Boolean = false
        private set

    fun hasActivePeerConnection(): Boolean = synchronized(lock) { peerConnection != null }

    private fun ensureFactory(): PeerConnectionFactory {
        factory?.let { return it }
        val initOptions = PeerConnectionFactory.InitializationOptions.builder(context)
            .setEnableInternalTracer(false)
            .createInitializationOptions()
        PeerConnectionFactory.initialize(initOptions)

        hardwareAecSupported = runCatching { AcousticEchoCanceler.isAvailable() }.getOrDefault(false)
        hardwareNsSupported = runCatching { NoiseSuppressor.isAvailable() }.getOrDefault(false)

        val adm = JavaAudioDeviceModule.builder(context)
            .setUseHardwareAcousticEchoCanceler(hardwareAecSupported)
            .setUseHardwareNoiseSuppressor(hardwareNsSupported)
            .createAudioDeviceModule()

        val built = PeerConnectionFactory.builder()
            .setAudioDeviceModule(adm)
            .createPeerConnectionFactory()
        adm.release()
        factory = built
        return built
    }

    fun startCall(
        iceServers: List<TurnIceServerDto>,
        relayOnly: Boolean,
        isInitiator: Boolean
    ) {
        // Preserve any SDP/ICE that already arrived while this peer was fetching TURN credentials
        val savedOffer: String?
        val savedAnswer: String?
        val savedIce: List<IceCandidate>
        synchronized(lock) {
            savedOffer = pendingRemoteOffer
            savedAnswer = pendingRemoteAnswer
            savedIce = pendingIceCandidates.toList()
        }

        releaseCall(clearPendingSignals = false)
        synchronized(lock) {
            hasRemoteDescription = false
            pendingRemoteOffer = savedOffer
            pendingRemoteAnswer = savedAnswer
            pendingIceCandidates.clear()
            pendingIceCandidates.addAll(savedIce)
        }

        onCallStateChanged(CallState.Connecting)

        if (relayOnly && iceServers.none { s -> s.urls.any { it.startsWith("turn:") || it.startsWith("turns:") } }) {
            onCallStateChanged(
                CallState.ConnectionFailed("Voice relay is unavailable right now. Please try again.")
            )
            return
        }

        val pcFactory = ensureFactory()
        val rtcConfig = IceConfiguration.buildRtcConfig(iceServers, relayOnly)

        val pc = pcFactory.createPeerConnection(rtcConfig, object : PeerConnection.Observer {
            override fun onSignalingChange(state: PeerConnection.SignalingState?) = Unit

            override fun onConnectionChange(newState: PeerConnection.PeerConnectionState?) {
                when (newState) {
                    PeerConnection.PeerConnectionState.CONNECTED -> {
                        onCallStateChanged(CallState.Connected)
                        startAudioStatsPolling()
                    }
                    PeerConnection.PeerConnectionState.FAILED -> {
                        onCallStateChanged(CallState.ConnectionFailed("Could not connect. Check your internet and retry."))
                        stopAudioStatsPolling()
                    }
                    else -> Unit
                }
            }

            override fun onIceConnectionChange(state: PeerConnection.IceConnectionState?) {
                when (state) {
                    PeerConnection.IceConnectionState.CONNECTED,
                    PeerConnection.IceConnectionState.COMPLETED -> {
                        onCallStateChanged(CallState.Connected)
                        startAudioStatsPolling()
                    }
                    PeerConnection.IceConnectionState.DISCONNECTED -> {
                        onCallStateChanged(CallState.Reconnecting)
                    }
                    PeerConnection.IceConnectionState.FAILED -> {
                        onCallStateChanged(CallState.ConnectionFailed("Could not connect. Check your internet and retry."))
                        stopAudioStatsPolling()
                    }
                    PeerConnection.IceConnectionState.CLOSED -> {
                        stopAudioStatsPolling()
                    }
                    else -> Unit
                }
            }
            override fun onIceConnectionReceivingChange(receiving: Boolean) {
                if (!receiving && peerConnection != null) {
                    onCallStateChanged(CallState.NetworkUnstable)
                }
            }
            override fun onIceGatheringChange(state: PeerConnection.IceGatheringState?) = Unit
            override fun onIceCandidate(candidate: IceCandidate?) {
                candidate ?: return
                onIceCandidate(candidate.sdpMid ?: "", candidate.sdpMLineIndex, candidate.sdp)
            }
            override fun onIceCandidatesRemoved(candidates: Array<out IceCandidate>?) = Unit
            override fun onAddStream(stream: MediaStream?) = Unit
            override fun onRemoveStream(stream: MediaStream?) = Unit
            override fun onDataChannel(channel: DataChannel?) = Unit
            override fun onRenegotiationNeeded() = Unit
            override fun onAddTrack(receiver: RtpReceiver?, streams: Array<out MediaStream>?) = Unit
        })

        if (pc == null) {
            onCallStateChanged(CallState.ConnectionFailed("Unable to start voice engine."))
            return
        }
        synchronized(lock) {
            peerConnection = pc
        }

        val audioConstraints = MediaConstraints().apply {
            mandatory.add(MediaConstraints.KeyValuePair("googEchoCancellation", "true"))
            mandatory.add(MediaConstraints.KeyValuePair("googNoiseSuppression", "true"))
            mandatory.add(MediaConstraints.KeyValuePair("googAutoGainControl", "true"))
        }
        val source = pcFactory.createAudioSource(audioConstraints)
        val track = pcFactory.createAudioTrack("unvoice_audio_0", source)
        track.setEnabled(true)
        audioSource = source
        localAudioTrack = track
        pc.addTrack(track, listOf("unvoice_stream_0"))

        if (isInitiator) {
            createAndSendOffer(pc)
            savedAnswer?.let {
                synchronized(lock) { pendingRemoteAnswer = null }
                handleRemoteAnswer(it)
            }
        } else {
            // If partner's offer already arrived while we were fetching TURN creds, process it right now!
            savedOffer?.let {
                synchronized(lock) { pendingRemoteOffer = null }
                handleRemoteOffer(it)
            }
        }
    }

    private fun createAndSendOffer(pc: PeerConnection) {
        val constraints = MediaConstraints().apply {
            mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"))
            mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveVideo", "false"))
        }
        pc.createOffer(object : SimpleSdpObserver() {
            override fun onCreateSuccess(desc: SessionDescription?) {
                desc ?: return
                pc.setLocalDescription(object : SimpleSdpObserver() {
                    override fun onSetSuccess() {
                        onLocalOffer(desc.description)
                    }
                    override fun onSetFailure(error: String?) {
                        onCallStateChanged(CallState.ConnectionFailed("Could not prepare voice connection."))
                    }
                }, desc)
            }
            override fun onCreateFailure(error: String?) {
                onCallStateChanged(CallState.ConnectionFailed("Could not create voice offer."))
            }
        }, constraints)
    }

    fun handleRemoteOffer(sdp: String) {
        val pc = synchronized(lock) {
            val current = peerConnection
            if (current == null) {
                pendingRemoteOffer = sdp
                return
            }
            current
        }
        val remote = SessionDescription(SessionDescription.Type.OFFER, sdp)
        pc.setRemoteDescription(object : SimpleSdpObserver() {
            override fun onSetSuccess() {
                flushPendingIceCandidates(pc)
                val constraints = MediaConstraints().apply {
                    mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"))
                    mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveVideo", "false"))
                }
                pc.createAnswer(object : SimpleSdpObserver() {
                    override fun onCreateSuccess(answer: SessionDescription?) {
                        answer ?: return
                        pc.setLocalDescription(object : SimpleSdpObserver() {
                            override fun onSetSuccess() {
                                onLocalAnswer(answer.description)
                            }
                            override fun onSetFailure(error: String?) {
                                onCallStateChanged(CallState.ConnectionFailed("Could not complete voice handshake."))
                            }
                        }, answer)
                    }
                    override fun onCreateFailure(error: String?) {
                        onCallStateChanged(CallState.ConnectionFailed("Could not answer voice call."))
                    }
                }, constraints)
            }
            override fun onSetFailure(error: String?) {
                onCallStateChanged(CallState.ConnectionFailed("Could not sync voice call."))
            }
        }, remote)
    }

    fun handleRemoteAnswer(sdp: String) {
        val pc = synchronized(lock) {
            val current = peerConnection
            if (current == null) {
                pendingRemoteAnswer = sdp
                return
            }
            current
        }
        val remote = SessionDescription(SessionDescription.Type.ANSWER, sdp)
        pc.setRemoteDescription(object : SimpleSdpObserver() {
            override fun onSetSuccess() {
                flushPendingIceCandidates(pc)
            }
        }, remote)
    }

    fun addRemoteIceCandidate(sdpMid: String, sdpMLineIndex: Int, candidate: String) {
        val ice = IceCandidate(sdpMid, sdpMLineIndex, candidate)
        val pcToUse = synchronized(lock) {
            val current = peerConnection
            if (current == null || !hasRemoteDescription) {
                pendingIceCandidates.add(ice)
                null
            } else {
                current
            }
        }
        pcToUse?.addIceCandidate(ice)
    }

    private fun flushPendingIceCandidates(pc: PeerConnection) {
        val queued = synchronized(lock) {
            hasRemoteDescription = true
            val list = pendingIceCandidates.toList()
            pendingIceCandidates.clear()
            list
        }
        queued.forEach { pc.addIceCandidate(it) }
    }

    fun setMuted(muted: Boolean) {
        localAudioTrack?.setEnabled(!muted)
    }

    fun attemptIceRestart() {
        val pc = synchronized(lock) { peerConnection } ?: return
        val constraints = MediaConstraints().apply {
            mandatory.add(MediaConstraints.KeyValuePair("IceRestart", "true"))
            mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"))
        }
        onCallStateChanged(CallState.Reconnecting)
        pc.createOffer(object : SimpleSdpObserver() {
            override fun onCreateSuccess(desc: SessionDescription?) {
                desc ?: return
                pc.setLocalDescription(object : SimpleSdpObserver() {
                    override fun onSetSuccess() {
                        onLocalOffer(desc.description)
                    }
                }, desc)
            }
        }, constraints)
    }

    private fun startAudioStatsPolling() {
        stopAudioStatsPolling()
        statsJob = scope.launch {
            while (isActive) {
                val pc = synchronized(lock) { peerConnection } ?: break
                pc.getStats { report ->
                    var maxLevel = 0f
                    report.statsMap.values.forEach { stat ->
                        val lvl = (stat.members["audioLevel"] as? Number)?.toFloat()
                        if (lvl != null && lvl > maxLevel) {
                            maxLevel = lvl
                        }
                    }
                    _audioLevel.value = maxLevel.coerceIn(0f, 1f)
                }
                delay(120L)
            }
        }
    }

    private fun stopAudioStatsPolling() {
        statsJob?.cancel()
        statsJob = null
        _audioLevel.value = 0f
    }

    fun releaseCall(clearPendingSignals: Boolean = true) {
        stopAudioStatsPolling()
        synchronized(lock) {
            hasRemoteDescription = false
            if (clearPendingSignals) {
                pendingRemoteOffer = null
                pendingRemoteAnswer = null
                pendingIceCandidates.clear()
            }
        }
        runCatching { localAudioTrack?.setEnabled(false) }
        runCatching { localAudioTrack?.dispose() }
        localAudioTrack = null
        runCatching { audioSource?.dispose() }
        audioSource = null
        val oldPc = synchronized(lock) {
            val prev = peerConnection
            peerConnection = null
            prev
        }
        runCatching { oldPc?.close() }
        runCatching { oldPc?.dispose() }
    }

    fun shutdown() {
        releaseCall(clearPendingSignals = true)
        runCatching { factory?.dispose() }
        factory = null
    }

    private open class SimpleSdpObserver : SdpObserver {
        override fun onCreateSuccess(desc: SessionDescription?) = Unit
        override fun onSetSuccess() = Unit
        override fun onCreateFailure(error: String?) = Unit
        override fun onSetFailure(error: String?) = Unit
    }
}
