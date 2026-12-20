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
 * Reports real audio levels from WebRTC inbound/outbound RTP stats for the live waveform.
 */
class WebRtcCallEngine(
    private val context: Context,
    private val onLocalOffer: (sdp: String) -> Unit,
    private val onLocalAnswer: (sdp: String) -> Unit,
    private val onIceCandidate: (sdpMid: String, sdpMLineIndex: Int, candidate: String) -> Unit,
    private val onCallStateChanged: (CallState) -> Unit
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var factory: PeerConnectionFactory? = null
    private var peerConnection: PeerConnection? = null
    private var audioSource: AudioSource? = null
    private var localAudioTrack: AudioTrack? = null
    private var statsJob: Job? = null

    private val _audioLevel = MutableStateFlow(0f)
    val audioLevel: StateFlow<Float> = _audioLevel.asStateFlow()

    var hardwareAecSupported: Boolean = false
        private set
    var hardwareNsSupported: Boolean = false
        private set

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
        releaseCall()
        onCallStateChanged(CallState.Connecting)

        if (relayOnly && iceServers.none { s -> s.urls.any { it.startsWith("turn:") || it.startsWith("turns:") } }) {
            onCallStateChanged(
                CallState.ConnectionFailed("TURN relay credentials unavailable. Direct P2P is disabled for privacy.")
            )
            return
        }

        val pcFactory = ensureFactory()
        val rtcConfig = IceConfiguration.buildRtcConfig(iceServers, relayOnly)

        val pc = pcFactory.createPeerConnection(rtcConfig, object : PeerConnection.Observer {
            override fun onSignalingChange(state: PeerConnection.SignalingState?) = Unit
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
                        onCallStateChanged(CallState.ConnectionFailed("Relay connection failed. Try again."))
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
            onCallStateChanged(CallState.ConnectionFailed("Unable to initialize WebRTC PeerConnection."))
            return
        }
        peerConnection = pc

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
                        onCallStateChanged(CallState.ConnectionFailed("Failed to apply local offer."))
                    }
                }, desc)
            }
            override fun onCreateFailure(error: String?) {
                onCallStateChanged(CallState.ConnectionFailed("Failed to create WebRTC offer."))
            }
        }, constraints)
    }

    fun handleRemoteOffer(sdp: String) {
        val pc = peerConnection ?: return
        val remote = SessionDescription(SessionDescription.Type.OFFER, sdp)
        pc.setRemoteDescription(object : SimpleSdpObserver() {
            override fun onSetSuccess() {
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
                        }, answer)
                    }
                    override fun onCreateFailure(error: String?) {
                        onCallStateChanged(CallState.ConnectionFailed("Failed to create WebRTC answer."))
                    }
                }, constraints)
            }
        }, remote)
    }

    fun handleRemoteAnswer(sdp: String) {
        val pc = peerConnection ?: return
        val remote = SessionDescription(SessionDescription.Type.ANSWER, sdp)
        pc.setRemoteDescription(SimpleSdpObserver(), remote)
    }

    fun addRemoteIceCandidate(sdpMid: String, sdpMLineIndex: Int, candidate: String) {
        peerConnection?.addIceCandidate(IceCandidate(sdpMid, sdpMLineIndex, candidate))
    }

    fun setMuted(muted: Boolean) {
        localAudioTrack?.setEnabled(!muted)
    }

    fun attemptIceRestart() {
        val pc = peerConnection ?: return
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
                val pc = peerConnection ?: break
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

    fun releaseCall() {
        stopAudioStatsPolling()
        runCatching { localAudioTrack?.setEnabled(false) }
        runCatching { localAudioTrack?.dispose() }
        localAudioTrack = null
        runCatching { audioSource?.dispose() }
        audioSource = null
        runCatching { peerConnection?.close() }
        runCatching { peerConnection?.dispose() }
        peerConnection = null
    }

    fun shutdown() {
        releaseCall()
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
