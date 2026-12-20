package com.unvoice.admin.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.unvoice.admin.data.AdminApiFactory
import com.unvoice.admin.data.AdminDashboardMetrics
import com.unvoice.admin.data.AdminLoginRequest
import com.unvoice.admin.data.AdminReportItem
import com.unvoice.admin.data.AdminSessionItem
import com.unvoice.admin.data.AdminTokenVault
import com.unvoice.admin.data.AuditLogItem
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
    val backendUrl: String = "",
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
    val settings: SystemSettingsDto = SystemSettingsDto(),
    val auditLogs: List<AuditLogItem> = emptyList()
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

    private fun api(): UnvoiceAdminApi? =
        AdminApiFactory.build(_uiState.value.backendUrl) { vault.readToken() }

    init {
        if (_uiState.value.isAuthenticated && _uiState.value.backendUrl.isNotBlank()) {
            refreshAll()
        }
    }

    fun signIn(url: String, email: String, password: String, totp: String) {
        val cleanUrl = url.trim().trimEnd('/')
        if (!cleanUrl.startsWith("https://")) {
            _uiState.update { it.copy(error = "Render backend URL must start with https://") }
            return
        }
        if (email.isBlank() || password.isBlank()) {
            _uiState.update { it.copy(error = "Enter your administrator email and password.") }
            return
        }
        vault.saveBackendUrl(cleanUrl)
        viewModelScope.launch {
            _uiState.update { it.copy(backendUrl = cleanUrl, isLoading = true, error = null) }
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val client = AdminApiFactory.build(cleanUrl) { null }
                        ?: throw IllegalStateException("Invalid backend URL.")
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
                        notice = "Signed in as ${res.role}"
                    )
                }
                refreshAll()
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        error = err.message ?: "Authentication failed. Verify credentials and server URL."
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
                val settingsRes = runCatching { client.getSettings() }
                val logsRes = runCatching { client.getAuditLogs() }
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        metrics = metricsRes.getOrNull() ?: it.metrics,
                        reports = reportsRes.getOrDefault(emptyList()),
                        settings = settingsRes.getOrNull() ?: it.settings,
                        auditLogs = logsRes.getOrDefault(emptyList()),
                        error = metricsRes.exceptionOrNull()?.message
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
                .onFailure { e -> _uiState.update { it.copy(error = e.message) } }
        }
    }

    fun resolveReport(id: String, status: String, notes: String) {
        val client = api() ?: return
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                runCatching { client.resolveReport(id, ResolveReportRequest(status, notes)) }
            }
            res.onSuccess {
                _uiState.update { it.copy(notice = "Report updated to $status.") }
                refreshAll()
            }.onFailure { e -> _uiState.update { it.copy(error = e.message) } }
        }
    }

    fun searchSessions(query: String) {
        val client = api() ?: return
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) { runCatching { client.searchSessions(query.trim()) } }
            res.onSuccess { list -> _uiState.update { it.copy(sessions = list) } }
                .onFailure { e -> _uiState.update { it.copy(error = e.message) } }
        }
    }

    fun restrictSession(ref: String, action: String, reason: String) {
        val client = api() ?: return
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                runCatching {
                    client.restrictSession(ref, RestrictSessionRequest(action = action, reason = reason))
                }
            }
            res.onSuccess {
                _uiState.update { it.copy(notice = "Action '$action' applied to $ref.") }
                refreshAll()
            }.onFailure { e -> _uiState.update { it.copy(error = e.message) } }
        }
    }

    fun updateSettings(next: SystemSettingsDto) {
        val client = api() ?: return
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) { runCatching { client.updateSettings(next) } }
            res.onSuccess {
                _uiState.update { it.copy(settings = next, notice = "System settings saved.") }
                refreshAll()
            }.onFailure { e -> _uiState.update { it.copy(error = e.message) } }
        }
    }

    fun triggerEmergencyShutdown() {
        val client = api() ?: return
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) { runCatching { client.emergencyShutdown() } }
            res.onSuccess {
                _uiState.update { it.copy(notice = "Emergency shutdown activated. Matching disabled.") }
                refreshAll()
            }.onFailure { e -> _uiState.update { it.copy(error = e.message) } }
        }
    }

    fun clearMessages() {
        _uiState.update { it.copy(error = null, notice = null) }
    }
}
