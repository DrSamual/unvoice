package com.example.unvoice.voice

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Build
import com.example.unvoice.core.config.AppConfig

/**
 * Manages Android audio focus, speakerphone, earpiece, and Bluetooth routing
 * cleanly for ongoing WebRTC voice calls.
 */
class AudioDeviceManager(private val context: Context) {

    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private var previousMode: Int = AudioManager.MODE_NORMAL
    private var previousSpeaker: Boolean = false
    private var focusRequest: AudioFocusRequest? = null
    private var isActive = false

    fun acquireForCall(initialOutput: AppConfig.AudioOutputMode) {
        if (isActive) return
        previousMode = audioManager.mode
        @Suppress("DEPRECATION")
        previousSpeaker = audioManager.isSpeakerphoneOn

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val attrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build()
            val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
                .setAudioAttributes(attrs)
                .setOnAudioFocusChangeListener { }
                .build()
            focusRequest = req
            audioManager.requestAudioFocus(req)
        } else {
            @Suppress("DEPRECATION")
            audioManager.requestAudioFocus(
                null,
                AudioManager.STREAM_VOICE_CALL,
                AudioManager.AUDIOFOCUS_GAIN_TRANSIENT
            )
        }

        audioManager.mode = AudioManager.MODE_IN_COMMUNICATION
        applyOutputMode(initialOutput)
        isActive = true
    }

    fun isBluetoothAvailable(): Boolean {
        return audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS).any { dev ->
            dev.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
                (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                    dev.type == AudioDeviceInfo.TYPE_BLE_HEADSET)
        }
    }

    fun applyOutputMode(mode: AppConfig.AudioOutputMode): AppConfig.AudioOutputMode {
        val effective = if (mode == AppConfig.AudioOutputMode.BLUETOOTH && !isBluetoothAvailable()) {
            AppConfig.AudioOutputMode.SPEAKER
        } else {
            mode
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val desiredType = when (effective) {
                AppConfig.AudioOutputMode.SPEAKER -> AudioDeviceInfo.TYPE_BUILTIN_SPEAKER
                AppConfig.AudioOutputMode.EARPIECE -> AudioDeviceInfo.TYPE_BUILTIN_EARPIECE
                AppConfig.AudioOutputMode.BLUETOOTH -> AudioDeviceInfo.TYPE_BLUETOOTH_SCO
            }
            val match = audioManager.availableCommunicationDevices.firstOrNull {
                it.type == desiredType ||
                    (effective == AppConfig.AudioOutputMode.BLUETOOTH && it.type == AudioDeviceInfo.TYPE_BLE_HEADSET)
            }
            if (match != null) {
                audioManager.setCommunicationDevice(match)
            }
        } else {
            @Suppress("DEPRECATION")
            when (effective) {
                AppConfig.AudioOutputMode.SPEAKER -> {
                    audioManager.stopBluetoothSco()
                    audioManager.isBluetoothScoOn = false
                    audioManager.isSpeakerphoneOn = true
                }
                AppConfig.AudioOutputMode.EARPIECE -> {
                    audioManager.stopBluetoothSco()
                    audioManager.isBluetoothScoOn = false
                    audioManager.isSpeakerphoneOn = false
                }
                AppConfig.AudioOutputMode.BLUETOOTH -> {
                    audioManager.isSpeakerphoneOn = false
                    audioManager.startBluetoothSco()
                    audioManager.isBluetoothScoOn = true
                }
            }
        }
        return effective
    }

    fun release() {
        if (!isActive) return
        isActive = false
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                audioManager.clearCommunicationDevice()
            } else {
                @Suppress("DEPRECATION")
                audioManager.stopBluetoothSco()
                @Suppress("DEPRECATION")
                audioManager.isBluetoothScoOn = false
                @Suppress("DEPRECATION")
                audioManager.isSpeakerphoneOn = previousSpeaker
            }
            audioManager.mode = previousMode
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                focusRequest?.let { audioManager.abandonAudioFocusRequest(it) }
                focusRequest = null
            } else {
                @Suppress("DEPRECATION")
                audioManager.abandonAudioFocus(null)
            }
        }
    }
}
