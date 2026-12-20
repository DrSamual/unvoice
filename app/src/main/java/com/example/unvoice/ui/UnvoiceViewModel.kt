package com.example.unvoice.ui

import android.app.Application
import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ui.theme.ThemeMode
import com.example.unvoice.core.config.AppConfig
import com.example.unvoice.core.security.SecureTokenStore
import com.example.unvoice.data.models.CallState
import com.example.unvoice.data.models.MatchingState
import com.example.unvoice.data.repository.UnvoiceRepository
import com.example.unvoice.matching.MatchingSocket
import com.example.unvoice.matching.SignalingListener
import com.example.unvoice.service.VoiceCallService
import com.example.unvoice.voice.AudioDeviceManager
import com.example.unvoice.voice.WebRtcCallEngine
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class UnvoiceUiState(
    val isSplashComplete: Boolean = false,
    val safetyAccepted: Boolean = false,
    val themeMode: ThemeMode = ThemeMode.LIGHT,
    val sessionAlias: String? = null,
    val language: String = AppConfig.SUPPORTED_LANGUAGES.first(),
    val interests: Set<String> = emptySet(),
    val matchingMode: AppConfig.MatchingMode = AppConfig.MatchingMode.WORLDWIDE_RANDOM,
    val audioOutput: AppConfig.AudioOutputMode = AppConfig.AudioOutputMode.SPEAKER,
    val bluetoothAvailable: Boolean = false,
    val matchingState: MatchingState = MatchingState.Idle,
    val callState: CallState = CallState.Idle,
    val activeRoomId: String? = null,
    val partnerAlias: String = "Guest Voice",
    val isMuted: Boolean = false,
    val callDurationSeconds: Int = 0,
    val audioLevel: Float = 0f,
    val statusBanner: String? = null,
    val isBusy: Boolean = false,
    val activeUsersCount: Int? = null
)

class UnvoiceViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val tokenStore = SecureTokenStore(appContext)
    private val repository = UnvoiceRepository(tokenStore)
    private val audioManager = AudioDeviceManager(appContext)

    // Backend endpoint is managed purely at build/admin level — never exposed in User UI.
    private val serviceEndpoint: String = AppConfig.DEFAULT_BACKEND_URL

    private val _uiState = MutableStateFlow(UnvoiceUiState())
    val uiState: StateFlow<UnvoiceUiState> = _uiState.asStateFlow()

    private var timerJob: Job? = null
    private var searchTimerJob: Job? = null
    private var pendingJoinOnConnect = false
    private lateinit var webRtcEngine: WebRtcCallEngine

    private val matchingSocket: MatchingSocket = MatchingSocket(object : SignalingListener {
        override fun onConnected() {
            if (pendingJoinOnConnect) {
                pendingJoinOnConnect = false
                val st = _uiState.value
                matchingSocket.joinQueue(st.language, st.interests, st.matchingMode.apiValue)
            }
        }

        override fun onDisconnected(reason: String) {
            if (_uiState.value.matchingState is MatchingState.Searching) {
                _uiState.update {
                    it.copy(matchingState = MatchingState.Error("Connection lost. Please try again."))
                }
                stopSearchTimer()
            }
        }

        override fun onQueueJoined(statusText: String) {
            val elapsed = (_uiState.value.matchingState as? MatchingState.Searching)?.elapsedSeconds ?: 0
            _uiState.update {
                it.copy(matchingState = MatchingState.Searching("Finding someone new…", elapsed))
            }
        }

        override fun onMatched(roomId: String, partnerAlias: String, isInitiator: Boolean) {
            stopSearchTimer()
            vibrateLight()
            _uiState.update {
                it.copy(
                    matchingState = MatchingState.Matched(roomId, partnerAlias, isInitiator),
                    activeRoomId = roomId,
                    partnerAlias = partnerAlias,
                    callState = CallState.Connecting,
                    isMuted = false,
                    callDurationSeconds = 0
                )
            }
            beginWebRtcCall(roomId, partnerAlias, isInitiator)
        }

        override fun onWebRtcOffer(roomId: String, sdp: String) {
            if (_uiState.value.activeRoomId == roomId) webRtcEngine.handleRemoteOffer(sdp)
        }

        override fun onWebRtcAnswer(roomId: String, sdp: String) {
            if (_uiState.value.activeRoomId == roomId) webRtcEngine.handleRemoteAnswer(sdp)
        }

        override fun onWebRtcIceCandidate(roomId: String, sdpMid: String, sdpMLineIndex: Int, candidate: String) {
            if (_uiState.value.activeRoomId == roomId) {
                webRtcEngine.addRemoteIceCandidate(sdpMid, sdpMLineIndex, candidate)
            }
        }

        override fun onPartnerDisconnected(roomId: String) {
            if (_uiState.value.activeRoomId == roomId) {
                webRtcEngine.releaseCall()
                audioManager.release()
                stopCallTimer()
                VoiceCallService.stop(appContext)
                _uiState.update { it.copy(callState = CallState.PartnerDisconnected) }
            }
        }

        override fun onServerError(message: String) {
            stopSearchTimer()
            _uiState.update {
                it.copy(
                    matchingState = MatchingState.Error("Matching is temporarily unavailable. Please try again soon."),
                    statusBanner = "Service temporarily unavailable."
                )
            }
        }

        override fun onPresenceUpdated(activeUsers: Int) {
            _uiState.update { it.copy(activeUsersCount = activeUsers) }
        }
    })

    init {
        webRtcEngine = WebRtcCallEngine(
            context = appContext,
            onLocalOffer = { sdp ->
                val roomId = _uiState.value.activeRoomId ?: return@WebRtcCallEngine
                matchingSocket.sendOffer(roomId, sdp)
            },
            onLocalAnswer = { sdp ->
                val roomId = _uiState.value.activeRoomId ?: return@WebRtcCallEngine
                matchingSocket.sendAnswer(roomId, sdp)
            },
            onIceCandidate = { mid, idx, cand ->
                val roomId = _uiState.value.activeRoomId ?: return@WebRtcCallEngine
                matchingSocket.sendIceCandidate(roomId, mid, idx, cand)
            },
            onCallStateChanged = { newState ->
                _uiState.update { it.copy(callState = newState) }
                when (newState) {
                    CallState.Connected -> {
                        startCallTimer()
                        vibrateLight()
                        VoiceCallService.update(
                            appContext,
                            _uiState.value.partnerAlias,
                            "Connected",
                            _uiState.value.isMuted
                        )
                    }
                    CallState.CallEnded,
                    CallState.PartnerDisconnected,
                    is CallState.ConnectionFailed -> {
                        stopCallTimer()
                        VoiceCallService.stop(appContext)
                    }
                    else -> Unit
                }
            }
        )

        VoiceCallService.onEndCallRequested = { endCurrentCall(reason = "notification_ended") }

        viewModelScope.launch {
            combine(
                tokenStore.safetyAcceptedFlow,
                tokenStore.themeModeFlow,
                tokenStore.languageFlow,
                tokenStore.interestsFlow,
                tokenStore.matchingModeFlow
            ) { safety, theme, lang, interests, mode ->
                listOf(safety, theme, lang, interests, mode)
            }.combine(tokenStore.audioOutputFlow) { list, audio ->
                list to audio
            }.collect { (list, audio) ->
                @Suppress("UNCHECKED_CAST")
                _uiState.update {
                    it.copy(
                        safetyAccepted = list[0] as Boolean,
                        themeMode = list[1] as ThemeMode,
                        language = list[2] as String,
                        interests = list[3] as Set<String>,
                        matchingMode = list[4] as AppConfig.MatchingMode,
                        audioOutput = audio,
                        sessionAlias = tokenStore.readDisplayAlias(),
                        bluetoothAvailable = audioManager.isBluetoothAvailable()
                    )
                }
            }
        }

        viewModelScope.launch {
            webRtcEngine.audioLevel.collect { level ->
                _uiState.update { it.copy(audioLevel = level) }
            }
        }

        viewModelScope.launch {
            delay(1500L)
            _uiState.update { it.copy(isSplashComplete = true) }
        }

        viewModelScope.launch {
            while (isActive) {
                val count = repository.fetchActiveUsers(serviceEndpoint)
                if (count != null) {
                    _uiState.update { it.copy(activeUsersCount = count) }
                }
                delay(25_000L)
            }
        }
    }

    fun acceptSafetyPledge() {
        viewModelScope.launch {
            tokenStore.setSafetyAccepted(true)
            _uiState.update { it.copy(safetyAccepted = true) }
            if (serviceEndpoint.isNotBlank()) {
                repository.ensureSession(serviceEndpoint).onSuccess { session ->
                    _uiState.update { it.copy(sessionAlias = session.displayAlias) }
                }
            }
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { tokenStore.setThemeMode(mode) }
    }

    fun savePreferences(language: String, interests: Set<String>, mode: AppConfig.MatchingMode) {
        viewModelScope.launch {
            repository.syncPreferences(serviceEndpoint, language, interests, mode)
            _uiState.update {
                it.copy(
                    language = language,
                    interests = interests,
                    matchingMode = mode,
                    statusBanner = "Preferences updated."
                )
            }
        }
    }

    fun setAudioOutput(mode: AppConfig.AudioOutputMode) {
        viewModelScope.launch {
            val applied = if (_uiState.value.callState == CallState.Connected || _uiState.value.callState == CallState.Connecting) {
                audioManager.applyOutputMode(mode)
            } else {
                mode
            }
            tokenStore.setAudioOutput(applied)
            _uiState.update { it.copy(audioOutput = applied) }
        }
    }

    fun cycleAudioOutput() {
        val current = _uiState.value.audioOutput
        val hasBt = audioManager.isBluetoothAvailable()
        val next = when (current) {
            AppConfig.AudioOutputMode.SPEAKER -> AppConfig.AudioOutputMode.EARPIECE
            AppConfig.AudioOutputMode.EARPIECE -> if (hasBt) AppConfig.AudioOutputMode.BLUETOOTH else AppConfig.AudioOutputMode.SPEAKER
            AppConfig.AudioOutputMode.BLUETOOTH -> AppConfig.AudioOutputMode.SPEAKER
        }
        setAudioOutput(next)
    }

    fun startMatching() {
        if (serviceEndpoint.isBlank()) {
            _uiState.update {
                it.copy(
                    matchingState = MatchingState.Error(
                        "Voice matching is currently offline. Please try again later."
                    )
                )
            }
            return
        }

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isBusy = true,
                    matchingState = MatchingState.Searching("Preparing private voice session…", 0),
                    callState = CallState.Idle
                )
            }
            val sessionRes = repository.ensureSession(serviceEndpoint)
            if (sessionRes.isFailure) {
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        matchingState = MatchingState.Error("Unable to connect right now. Please try again shortly.")
                    )
                }
                return@launch
            }
            val session = sessionRes.getOrThrow()
            _uiState.update { it.copy(isBusy = false, sessionAlias = session.displayAlias) }

            startSearchTimer()
            pendingJoinOnConnect = true
            matchingSocket.connect(serviceEndpoint, session.sessionToken)
        }
    }

    fun cancelMatching() {
        pendingJoinOnConnect = false
        stopSearchTimer()
        matchingSocket.leaveQueue()
        matchingSocket.disconnect()
        _uiState.update { it.copy(matchingState = MatchingState.Idle) }
    }

    private fun beginWebRtcCall(roomId: String, partnerAlias: String, isInitiator: Boolean) {
        viewModelScope.launch {
            val turnRes = repository.fetchTurnCredentials(serviceEndpoint)
            if (turnRes.isFailure) {
                _uiState.update {
                    it.copy(callState = CallState.ConnectionFailed("Could not establish a private voice channel."))
                }
                return@launch
            }
            val turn = turnRes.getOrThrow()
            audioManager.acquireForCall(_uiState.value.audioOutput)
            VoiceCallService.start(appContext, partnerAlias, "Connecting…", false)
            // Always enforce privacy-first relay-only ICE in user app
            webRtcEngine.startCall(
                iceServers = turn.iceServers,
                relayOnly = true,
                isInitiator = isInitiator
            )
        }
    }

    fun toggleMute() {
        val nextMuted = !_uiState.value.isMuted
        webRtcEngine.setMuted(nextMuted)
        _uiState.update { it.copy(isMuted = nextMuted) }
        if (_uiState.value.callState == CallState.Connected) {
            VoiceCallService.update(appContext, _uiState.value.partnerAlias, "Connected", nextMuted)
        }
    }

    fun retryIce() {
        webRtcEngine.attemptIceRestart()
    }

    fun endCurrentCall(reason: String = "user_ended") {
        val roomId = _uiState.value.activeRoomId
        stopCallTimer()
        webRtcEngine.releaseCall()
        audioManager.release()
        VoiceCallService.stop(appContext)
        if (!roomId.isNullOrBlank()) {
            matchingSocket.leaveCall(roomId)
            viewModelScope.launch { repository.notifyCallEnded(serviceEndpoint, roomId, reason) }
        }
        matchingSocket.disconnect()
        _uiState.update {
            it.copy(
                callState = CallState.CallEnded,
                matchingState = MatchingState.Idle,
                isMuted = false,
                activeRoomId = null
            )
        }
    }

    fun nextPartner() {
        endCurrentCall(reason = "user_next")
        startMatching()
    }

    fun reportPartner(category: String, details: String, onComplete: (String) -> Unit) {
        val roomId = _uiState.value.activeRoomId
        viewModelScope.launch {
            val res = repository.submitReport(serviceEndpoint, roomId, category, details)
            val msg = res.getOrElse { "Could not send report right now. Please try again." }
            _uiState.update { it.copy(statusBanner = msg) }
            onComplete(msg)
        }
    }

    fun blockPartnerAndLeave(onComplete: (String) -> Unit) {
        val roomId = _uiState.value.activeRoomId
        viewModelScope.launch {
            val res = repository.submitBlock(serviceEndpoint, roomId)
            val msg = res.getOrElse { "Call ended safely." }
            endCurrentCall(reason = "user_blocked")
            _uiState.update { it.copy(statusBanner = msg) }
            onComplete(msg)
        }
    }

    fun deleteAllLocalData() {
        viewModelScope.launch {
            endCurrentCall(reason = "session_deleted")
            repository.revokeAndClearLocal(serviceEndpoint)
            _uiState.update {
                UnvoiceUiState(
                    isSplashComplete = true,
                    statusBanner = "Your local data has been cleared."
                )
            }
        }
    }

    fun clearBanner() {
        _uiState.update { it.copy(statusBanner = null) }
    }

    private fun startCallTimer() {
        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            while (isActive) {
                delay(1000L)
                _uiState.update { it.copy(callDurationSeconds = it.callDurationSeconds + 1) }
            }
        }
    }

    private fun stopCallTimer() {
        timerJob?.cancel()
        timerJob = null
    }

    private fun startSearchTimer() {
        searchTimerJob?.cancel()
        searchTimerJob = viewModelScope.launch {
            var secs = 0
            while (isActive) {
                delay(1000L)
                secs++
                val current = _uiState.value.matchingState
                if (current is MatchingState.Searching) {
                    if (secs >= 60) {
                        cancelMatching()
                        _uiState.update {
                            it.copy(matchingState = MatchingState.TimedOut("No one matched just yet. Tap retry to try again."))
                        }
                        break
                    } else {
                        _uiState.update { it.copy(matchingState = current.copy(elapsedSeconds = secs)) }
                    }
                } else {
                    break
                }
            }
        }
    }

    private fun stopSearchTimer() {
        searchTimerJob?.cancel()
        searchTimerJob = null
    }

    private fun vibrateLight() {
        runCatching {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                (appContext.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager).defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                appContext.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createOneShot(35L, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(35L)
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        stopCallTimer()
        stopSearchTimer()
        matchingSocket.disconnect()
        webRtcEngine.shutdown()
        audioManager.release()
        VoiceCallService.stop(appContext)
        VoiceCallService.onEndCallRequested = null
    }
}
