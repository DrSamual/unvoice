package com.example.unvoice.data.models

import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class HealthResponse(
    val status: String,
    val database: String = "unknown",
    val turnConfigured: Boolean = false,
    val matchingEnabled: Boolean = true,
    val maintenanceMode: Boolean = false,
    val activeUsers: Int? = null,
    val timestamp: String = ""
)

@JsonClass(generateAdapter = true)
data class PresenceResponse(
    val activeUsers: Int = 0
)

@JsonClass(generateAdapter = true)
data class CreateSessionRequest(
    val policyVersion: String,
    val safetyAcknowledged: Boolean,
    val clientPlatform: String = "android",
    val appVersion: String = "1.0.0"
)

@JsonClass(generateAdapter = true)
data class SessionResponse(
    val sessionRef: String,
    val sessionToken: String,
    val expiresAt: String,
    val displayAlias: String
)

@JsonClass(generateAdapter = true)
data class RefreshSessionResponse(
    val sessionToken: String,
    val expiresAt: String
)

@JsonClass(generateAdapter = true)
data class PreferencesPayload(
    val language: String = "Any Language",
    val interests: List<String> = emptyList(),
    val matchingMode: String = "worldwide"
)

@JsonClass(generateAdapter = true)
data class TurnIceServerDto(
    val urls: List<String>,
    val username: String? = null,
    val credential: String? = null
)

@JsonClass(generateAdapter = true)
data class TurnCredentialsResponse(
    val iceServers: List<TurnIceServerDto>,
    val ttlSeconds: Int = 600,
    val relayOnlyRequired: Boolean = true,
    val provider: String = "configured"
)

@JsonClass(generateAdapter = true)
data class EndCallRequest(
    val roomId: String,
    val reason: String = "user_ended"
)

@JsonClass(generateAdapter = true)
data class ReportRequest(
    val roomId: String?,
    val category: String,
    val details: String
)

@JsonClass(generateAdapter = true)
data class BlockRequest(
    val roomId: String?,
    val reason: String = "user_blocked"
)

@JsonClass(generateAdapter = true)
data class SimpleOkResponse(
    val ok: Boolean,
    val message: String = ""
)

@JsonClass(generateAdapter = true)
data class NoticeResponse(
    val active: Boolean = false,
    val message: String = ""
)

@JsonClass(generateAdapter = true)
data class CallFeedbackRequest(
    val roomId: String,
    val rating: Int
)

@JsonClass(generateAdapter = true)
data class AppUpdateInfo(
    val enabled: Boolean = true,
    val latestVersionCode: Int = 1,
    val latestVersionName: String = "1.0",
    val minSupportedVersionCode: Int = 1,
    val updateUrl: String = "https://t.me/unvoicechat",
    val updateNotes: String = "",
    val telegramChannelUrl: String = "https://t.me/unvoicechat",
    val linkType: String = "telegram"
)

sealed interface ConnectionStatus {
    data object Unconfigured : ConnectionStatus
    data object Checking : ConnectionStatus
    data class Online(
        val databaseStatus: String,
        val turnReady: Boolean,
        val matchingEnabled: Boolean,
        val maintenanceMode: Boolean
    ) : ConnectionStatus
    data class Offline(val reason: String) : ConnectionStatus
}

sealed interface CallState {
    data object Idle : CallState
    data object Connecting : CallState
    data object Connected : CallState
    data object Reconnecting : CallState
    data object NetworkUnstable : CallState
    data object PartnerDisconnected : CallState
    data object CallEnded : CallState
    data class ConnectionFailed(val reason: String) : CallState

    val label: String
        get() = when (this) {
            Idle -> "Idle"
            Connecting -> "Connecting…"
            Connected -> "Connected"
            Reconnecting -> "Reconnecting…"
            NetworkUnstable -> "Network Unstable"
            PartnerDisconnected -> "Partner Disconnected"
            CallEnded -> "Call Ended"
            is ConnectionFailed -> "Connection Failed"
        }
}

sealed interface MatchingState {
    data object Idle : MatchingState
    data class Searching(val statusText: String, val elapsedSeconds: Int = 0) : MatchingState
    data class Matched(val roomId: String, val partnerAlias: String, val isInitiator: Boolean) : MatchingState
    data class TimedOut(val message: String) : MatchingState
    data class Error(val message: String) : MatchingState
}
