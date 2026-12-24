package com.unvoice.admin.ui

import android.app.Application
import android.media.AudioManager
import android.media.ToneGenerator
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.unvoice.admin.data.AddModeratorRequest
import com.unvoice.admin.data.AdminAnalyticsResponse
import com.unvoice.admin.data.AdminApiFactory
import com.unvoice.admin.data.AdminDashboardMetrics
import com.unvoice.admin.data.AdminLoginRequest
import com.unvoice.admin.data.AdminReportItem
import com.unvoice.admin.data.AdminSessionItem
import com.unvoice.admin.data.AdminTokenVault
import com.unvoice.admin.data.AuditLogItem
import com.unvoice.admin.data.ChangePasswordRequest
import com.unvoice.admin.data.ResolveReportRequest
import com.unvoice.admin.data.RestrictSessionRequest
import com.unvoice.admin.data.SystemSettingsDto
import com.unvoice.admin.data.UnvoiceAdminApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class AdminUiState(
    val backendUrl: String = AdminTokenVault.DEFAULT_BACKEND_URL,
    val isAuthenticated: Boolean = false,
    val adminEmail: String? = null,
    val adminRole: String? = null,
    val isLoading: Boolean = false,
    val error: String? = null,
    val notice: String? = null,
    val metrics: AdminDashboardMetrics? = null,
    val reports: List<AdminReportItem> = emptyList(),
    val reportStatusFilter: String = "pending",
    val sessions: List<AdminSessionItem> = emptyList(),
    val sessionQuery: String = "",
    val settings: SystemSettingsDto = SystemSettingsDto(),
    val auditLogs: List<AuditLogItem> = emptyList(),
    val analytics: AdminAnalyticsResponse? = null
)

class AdminViewModel(application: Application) : AndroidViewModel(application) {
    private val vault = AdminTokenVault(application.applicationContext)
    private val _uiState = MutableStateFlow(
        AdminUiState(
            backendUrl = vault.readBackendUrl(),
            isAuthenticated = !vault.readToken().isNullOrBlank(),
            adminEmail = vault.readEmail(),
            adminRole = vault.readRole()
        )
    )
    val uiState: StateFlow<AdminUiState> = _uiState.asStateFlow()
    private var lastUrgentCount = 0

    private fun api(): UnvoiceAdminApi? =
        AdminApiFactory.build(_uiState.value.backendUrl) { vault.readToken() }

    init {
        if (_uiState.value.isAuthenticated && _uiState.value.backendUrl.isNotBlank()) {
            refreshAll()
        }
    }

    fun signIn(url: String, email: String, password: String, totp: String) {
        val cleanUrl = url.trim().trimEnd('/').ifBlank { AdminTokenVault.DEFAULT_BACKEND_URL }
        if (!cleanUrl.startsWith("https://")) {
            _uiState.update { it.copy(error = "Server URL must start with https://") }
            return
        }
        if (email.isBlank() || password.isBlank()) {
            _uiState.update { it.copy(error = "Please enter both email and password.") }
            return
        }
        vault.saveBackendUrl(cleanUrl)
        viewModelScope.launch {
            _uiState.update { it.copy(backendUrl = cleanUrl, isLoading = true, error = null) }
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val client = AdminApiFactory.build(cleanUrl) { null }
                        ?: throw IllegalStateException("Invalid server URL.")
                    client.login(AdminLoginRequest(email.trim(), password, totp.trim().ifBlank { null }))
                }
            }
            result.onSuccess { res ->
                vault.saveAdminSession(res.token, res.adminEmail, res.role)
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        isAuthenticated = true,
                        adminEmail = res.adminEmail,
                        adminRole = res.role,
                        notice = "Signed in."
                    )
                }
                refreshAll()
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        error = friendlyError(err, "Sign-in failed. Check your email, password, or internet.")
                    )
                }
            }
        }
    }

    fun signOut() {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { runCatching { api()?.logout() } }
            vault.clearSession()
            _uiState.update {
                AdminUiState(backendUrl = vault.readBackendUrl())
            }
        }
    }

    fun refreshAll() {
        val client = api() ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }
            withContext(Dispatchers.IO) {
                val metricsRes = runCatching { client.getDashboard() }
                val reportsRes = runCatching { client.getReports(_uiState.value.reportStatusFilter) }
                val sessionsRes = runCatching { client.searchSessions(_uiState.value.sessionQuery.trim()) }
                val settingsRes = runCatching { client.getSettings() }
                val logsRes = runCatching { client.getAuditLogs() }
                val analyticsRes = runCatching { client.getAnalytics() }
                val nextAnalytics = analyticsRes.getOrNull()
                if (nextAnalytics != null && nextAnalytics.urgentPending > lastUrgentCount && nextAnalytics.urgentPending > 0) {
                    playUrgentBeaconChime()
                }
                if (nextAnalytics != null) {
                    lastUrgentCount = nextAnalytics.urgentPending
                }
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        metrics = metricsRes.getOrNull() ?: it.metrics,
                        reports = reportsRes.getOrDefault(it.reports),
                        sessions = sessionsRes.getOrDefault(it.sessions),
                        settings = settingsRes.getOrNull() ?: it.settings,
                        auditLogs = logsRes.getOrDefault(it.auditLogs),
                        analytics = nextAnalytics ?: it.analytics,
                        error = metricsRes.exceptionOrNull()?.let { err ->
                            friendlyError(err, "Could not reach the server. Tap Refresh to try again.")
                        }
                    )
                }
            }
        }
    }

    fun loadReports(status: String) {
        val client = api() ?: return
        _uiState.update { it.copy(reportStatusFilter = status) }
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) { runCatching { client.getReports(status) } }
            res.onSuccess { list -> _uiState.update { it.copy(reports = list) } }
                .onFailure { e -> _uiState.update { it.copy(error = friendlyError(e, "Could not load reports.")) } }
        }
    }

    fun resolveReport(id: String, status: String, notes: String) {
        val client = api() ?: return
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                runCatching { client.resolveReport(id, ResolveReportRequest(status, notes)) }
            }
            res.onSuccess {
                _uiState.update { it.copy(notice = "Report marked as $status.") }
                refreshAll()
            }.onFailure { e -> _uiState.update { it.copy(error = friendlyError(e, "Could not update report.")) } }
        }
    }

    fun searchSessions(query: String) {
        val client = api() ?: return
        _uiState.update { it.copy(sessionQuery = query) }
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) { runCatching { client.searchSessions(query.trim()) } }
            res.onSuccess { list -> _uiState.update { it.copy(sessions = list) } }
                .onFailure { e -> _uiState.update { it.copy(error = friendlyError(e, "Could not load users.")) } }
        }
    }

    fun restrictSession(ref: String, action: String, reason: String) {
        val client = api() ?: return
        val label = when (action) {
            "temp_suspend" -> "Suspended for 24 hours."
            "perm_suspend" -> "Permanently banned."
            "unban" -> "User unbanned."
            else -> "Action applied."
        }
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                runCatching {
                    client.restrictSession(ref, RestrictSessionRequest(action = action, reason = reason))
                }
            }
            res.onSuccess {
                _uiState.update { it.copy(notice = label) }
                refreshAll()
            }.onFailure { e -> _uiState.update { it.copy(error = friendlyError(e, "Could not update user status.")) } }
        }
    }

    fun updateSettings(next: SystemSettingsDto) {
        val client = api() ?: return
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) { runCatching { client.updateSettings(next) } }
            res.onSuccess {
                _uiState.update { it.copy(settings = next, notice = "Saved.") }
                refreshAll()
            }.onFailure { e -> _uiState.update { it.copy(error = friendlyError(e, "Could not save settings.")) } }
        }
    }

    fun triggerEmergencyShutdown() {
        val client = api() ?: return
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) { runCatching { client.emergencyShutdown() } }
            res.onSuccess {
                _uiState.update { it.copy(notice = "Voice matching paused.") }
                refreshAll()
            }.onFailure { e -> _uiState.update { it.copy(error = friendlyError(e, "Could not pause service.")) } }
        }
    }

    fun changePassword(currentPassword: String, newPassword: String) {
        val client = api() ?: return
        if (currentPassword.length < 8 || newPassword.length < 8) {
            _uiState.update { it.copy(error = "Both passwords must be at least 8 characters.") }
            return
        }
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                runCatching { client.changePassword(ChangePasswordRequest(currentPassword, newPassword)) }
            }
            res.onSuccess { ok ->
                _uiState.update { it.copy(notice = ok.message.ifBlank { "Password updated." }) }
                refreshAll()
            }.onFailure { e ->
                _uiState.update { it.copy(error = friendlyError(e, "Could not update password.")) }
            }
        }
    }

    fun addModerator(email: String, password: String, role: String) {
        val client = api() ?: return
        if (email.isBlank() || !email.contains("@") || password.length < 8) {
            _uiState.update { it.copy(error = "Enter a valid email and an 8+ character password.") }
            return
        }
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                runCatching { client.addModerator(AddModeratorRequest(email.trim(), password, role)) }
            }
            res.onSuccess { ok ->
                _uiState.update { it.copy(notice = ok.message.ifBlank { "Team member added." }) }
                refreshAll()
            }.onFailure { e ->
                _uiState.update { it.copy(error = friendlyError(e, "Could not add team member.")) }
            }
        }
    }

    fun runPurgeVault() {
        val client = api() ?: return
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) { runCatching { client.runCleanup() } }
            res.onSuccess { ok ->
                _uiState.update { it.copy(notice = ok.message.ifBlank { "Old records cleared." }) }
                refreshAll()
            }.onFailure { e ->
                _uiState.update { it.copy(error = friendlyError(e, "Could not clean database.")) }
            }
        }
    }

    private fun playUrgentBeaconChime() {
        runCatching {
            val tone = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 45)
            tone.startTone(ToneGenerator.TONE_PROP_BEEP2, 220)
        }
    }

    fun reportError(message: String) {
        _uiState.update { it.copy(error = message) }
    }

    fun reportError(message: String) {
        _uiState.update { it.copy(error = message) }
    }

    fun clearMessages() {
        _uiState.update { it.copy(error = null, notice = null) }
    }

    private fun friendlyError(err: Throwable, fallback: String): String {
        val msg = err.message.orEmpty()
        return when {
            msg.contains("401") -> "Session expired or wrong login details."
            msg.contains("503") -> "Server is starting up or database is not ready yet."
            msg.contains("Unable to resolve host") || msg.contains("timeout", ignoreCase = true) ->
                "Cannot reach server. Check your internet connection."
            msg.isNotBlank() -> msg
            else -> fallback
        }
    }
}
