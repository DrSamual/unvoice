package com.example.unvoice.data.repository

import com.example.unvoice.core.config.AppConfig
import com.example.unvoice.core.security.SecureTokenStore
import com.example.unvoice.data.models.AppUpdateInfo
import com.example.unvoice.data.models.BlockRequest
import com.example.unvoice.data.models.CallFeedbackRequest
import com.example.unvoice.data.models.ConnectionStatus
import com.example.unvoice.data.models.CreateSessionRequest
import com.example.unvoice.data.models.EndCallRequest
import com.example.unvoice.data.models.NoticeResponse
import com.example.unvoice.data.models.PreferencesPayload
import com.example.unvoice.data.models.ReportRequest
import com.example.unvoice.data.models.SessionResponse
import com.example.unvoice.data.models.TurnCredentialsResponse
import com.example.unvoice.data.remote.UnvoiceApi
import com.example.unvoice.data.remote.UnvoiceApiClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class UnvoiceRepository(val tokenStore: SecureTokenStore) {

    @Volatile
    private var cachedUrl: String = ""
    @Volatile
    private var cachedApi: UnvoiceApi? = null

    private fun apiFor(baseUrl: String): UnvoiceApi? {
        val clean = baseUrl.trim().trimEnd('/')
        if (!UnvoiceApiClient.isValidHttpsUrl(clean)) return null
        if (clean != cachedUrl || cachedApi == null) {
            cachedUrl = clean
            cachedApi = UnvoiceApiClient.build(clean) { tokenStore.readSessionToken() }
        }
        return cachedApi
    }

    suspend fun checkHealth(baseUrl: String): ConnectionStatus = withContext(Dispatchers.IO) {
        if (baseUrl.isBlank()) return@withContext ConnectionStatus.Unconfigured
        val api = apiFor(baseUrl)
            ?: return@withContext ConnectionStatus.Offline("Backend URL must start with https://")
        return@withContext try {
            val health = api.getHealth()
            ConnectionStatus.Online(
                databaseStatus = health.database,
                turnReady = health.turnConfigured,
                matchingEnabled = health.matchingEnabled,
                maintenanceMode = health.maintenanceMode
            )
        } catch (e: Exception) {
            ConnectionStatus.Offline(
                "Server unreachable (Render free tier may be waking up). Tap to retry."
            )
        }
    }

    suspend fun fetchActiveUsers(baseUrl: String): Int? = withContext(Dispatchers.IO) {
        val api = apiFor(baseUrl) ?: return@withContext null
        runCatching { api.getPresence().activeUsers }.getOrNull()
            ?: runCatching { api.getHealth().activeUsers }.getOrNull()
    }

    suspend fun fetchNotice(baseUrl: String): NoticeResponse? = withContext(Dispatchers.IO) {
        val api = apiFor(baseUrl) ?: return@withContext null
        runCatching { api.getNotice() }.getOrNull()
    }

    suspend fun fetchAppUpdate(baseUrl: String): Result<AppUpdateInfo> = withContext(Dispatchers.IO) {
        val api = apiFor(baseUrl)
            ?: return@withContext Result.failure(IllegalStateException("Update service unavailable."))
        runCatching { api.getAppUpdate() }
    }

    suspend fun sendCallFeedback(baseUrl: String, roomId: String, rating: Int) = withContext(Dispatchers.IO) {
        val api = apiFor(baseUrl) ?: return@withContext
        runCatching { api.sendCallFeedback(CallFeedbackRequest(roomId = roomId, rating = rating)) }
    }

    suspend fun ensureSession(baseUrl: String): Result<SessionResponse> = withContext(Dispatchers.IO) {
        val api = apiFor(baseUrl)
            ?: return@withContext Result.failure(IllegalStateException("Configure your HTTPS backend URL in Settings first."))

        val existingToken = tokenStore.readSessionToken()
        val existingRef = tokenStore.readSessionRef()
        val existingAlias = tokenStore.readDisplayAlias()
        val existingExp = tokenStore.readExpiresAt()

        if (!existingToken.isNullOrBlank() && !existingRef.isNullOrBlank()) {
            val refreshed = runCatching { api.refreshSession() }.getOrNull()
            if (refreshed != null) {
                tokenStore.saveSession(
                    refreshed.sessionToken,
                    existingRef,
                    existingAlias ?: "Guest Voice",
                    refreshed.expiresAt
                )
                return@withContext Result.success(
                    SessionResponse(existingRef, refreshed.sessionToken, refreshed.expiresAt, existingAlias ?: "Guest Voice")
                )
            }
            if (!existingExp.isNullOrBlank()) {
                // Token might still be invalid on server; fall through to create a fresh one
                tokenStore.clearSession()
            }
        }

        return@withContext runCatching {
            val created = api.createSession(
                CreateSessionRequest(
                    policyVersion = AppConfig.POLICY_VERSION,
                    safetyAcknowledged = true,
                    appVersion = AppConfig.APP_VERSION
                )
            )
            tokenStore.saveSession(
                created.sessionToken,
                created.sessionRef,
                created.displayAlias,
                created.expiresAt
            )
            created
        }
    }

    suspend fun syncPreferences(
        baseUrl: String,
        language: String,
        interests: Set<String>,
        matchingMode: AppConfig.MatchingMode
    ) = withContext(Dispatchers.IO) {
        tokenStore.setLanguage(language)
        tokenStore.setInterests(interests)
        tokenStore.setMatchingMode(matchingMode)
        val api = apiFor(baseUrl) ?: return@withContext
        if (tokenStore.readSessionToken().isNullOrBlank()) return@withContext
        runCatching {
            api.updatePreferences(
                PreferencesPayload(
                    language = language,
                    interests = interests.toList(),
                    matchingMode = matchingMode.apiValue
                )
            )
        }
    }

    suspend fun fetchTurnCredentials(baseUrl: String): Result<TurnCredentialsResponse> = withContext(Dispatchers.IO) {
        val api = apiFor(baseUrl)
            ?: return@withContext Result.failure(IllegalStateException("Backend URL not configured."))
        runCatching { api.getTurnCredentials() }
    }

    suspend fun notifyCallEnded(baseUrl: String, roomId: String, reason: String) = withContext(Dispatchers.IO) {
        val api = apiFor(baseUrl) ?: return@withContext
        runCatching { api.endCall(EndCallRequest(roomId = roomId, reason = reason)) }
    }

    suspend fun submitReport(
        baseUrl: String,
        roomId: String?,
        category: String,
        details: String
    ): Result<String> = withContext(Dispatchers.IO) {
        val api = apiFor(baseUrl)
            ?: return@withContext Result.failure(IllegalStateException("Backend not connected. Connect server in Settings."))
        return@withContext try {
            val res = api.submitReport(ReportRequest(roomId, category, details))
            Result.success(res.message.ifBlank { "Report submitted for safety review." })
        } catch (e: retrofit2.HttpException) {
            if (e.code() == 409) {
                Result.failure(IllegalStateException("You already reported this user. Each person can only report once."))
            } else {
                Result.failure(e)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun submitBlock(baseUrl: String, roomId: String?): Result<String> = withContext(Dispatchers.IO) {
        val api = apiFor(baseUrl)
            ?: return@withContext Result.failure(IllegalStateException("Backend not connected."))
        runCatching {
            val res = api.submitBlock(BlockRequest(roomId = roomId))
            res.message.ifBlank { "User blocked. You will not be matched again." }
        }
    }

    suspend fun revokeAndClearLocal(baseUrl: String) = withContext(Dispatchers.IO) {
        val api = apiFor(baseUrl)
        if (api != null && !tokenStore.readSessionToken().isNullOrBlank()) {
            runCatching { api.revokeSession() }
        }
        tokenStore.clearAllLocalData()
    }
}
