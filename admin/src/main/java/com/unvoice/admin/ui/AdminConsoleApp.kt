package com.unvoice.admin.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.unvoice.admin.R
import com.unvoice.admin.theme.AdminAmber
import com.unvoice.admin.theme.AdminBgMid
import com.unvoice.admin.theme.AdminBorderTop
import com.unvoice.admin.theme.AdminCyan
import com.unvoice.admin.theme.AdminEmerald
import com.unvoice.admin.theme.AdminIndigo
import com.unvoice.admin.theme.AdminMuted
import com.unvoice.admin.theme.AdminRose
import com.unvoice.admin.theme.AdminText

@Composable
fun AdminConsoleApp(vm: AdminViewModel) {
    val state by vm.uiState.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }

    LaunchedEffect(state.notice, state.error) {
        val msg = state.error ?: state.notice ?: return@LaunchedEffect
        snackbar.showSnackbar(msg)
        vm.clearMessages()
    }

    if (!state.isAuthenticated) {
        AdminLoginScreen(
            initialUrl = state.backendUrl,
            isLoading = state.isLoading,
            onSignIn = { url, email, pass, totp -> vm.signIn(url, email, pass, totp) },
            snackbarHostState = snackbar
        )
    } else {
        AdminAuthenticatedShell(state, vm, snackbar)
    }
}

@Composable
private fun AdminLoginScreen(
    initialUrl: String,
    isLoading: Boolean,
    onSignIn: (String, String, String, String) -> Unit,
    snackbarHostState: SnackbarHostState
) {
    var url by remember(initialUrl) { mutableStateOf(initialUrl) }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var totp by remember { mutableStateOf("") }

    AdminGlassBackground {
        Scaffold(
            containerColor = Color.Transparent,
            snackbarHost = { SnackbarHost(snackbarHostState) }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                AdminGlassCard(
                    strong = true,
                    padding = 24.dp,
                    modifier = Modifier.fillMaxWidth().widthIn(max = 460.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Image(
                            painter = painterResource(id = R.drawable.ic_admin_logo),
                            contentDescription = "Unvoice Admin Logo",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(54.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .border(1.dp, AdminBorderTop, RoundedCornerShape(16.dp))
                        )
                        Spacer(modifier = Modifier.width(14.dp))
                        Column {
                            Text("Unvoice Admin", style = MaterialTheme.typography.headlineMedium, color = AdminText)
                            Text("Moderation & Infra Console", style = MaterialTheme.typography.bodyMedium, color = AdminMuted)
                        }
                    }
                    Spacer(modifier = Modifier.height(20.dp))
                    OutlinedTextField(
                        value = url,
                        onValueChange = { url = it },
                        label = { Text("Render Backend URL (HTTPS)") },
                        placeholder = { Text("https://unvoice-backend.onrender.com") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("admin_url_input")
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = email,
                        onValueChange = { email = it },
                        label = { Text("Admin Email") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("admin_email_input")
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = { Text("Password") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("admin_password_input")
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = totp,
                        onValueChange = { totp = it },
                        label = { Text("MFA / TOTP Code (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("admin_totp_input")
                    )
                    Spacer(modifier = Modifier.height(18.dp))
                    if (isLoading) {
                        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = AdminCyan)
                        }
                    } else {
                        AdminActionButton(
                            text = "Sign In Securely",
                            onClick = { onSignIn(url, email, password, totp) },
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "admin_login_button"
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        "No credentials are stored in this APK. All admin actions are verified server-side and logged in Neon DB.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = AdminMuted
                    )
                }
            }
        }
    }
}

@Composable
private fun AdminAuthenticatedShell(
    state: AdminUiState,
    vm: AdminViewModel,
    snackbarHostState: SnackbarHostState
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf(
        "Overview" to Icons.Rounded.Dashboard,
        "Reports" to Icons.Rounded.Flag,
        "Sessions" to Icons.Rounded.People,
        "Controls" to Icons.Rounded.Settings
    )

    AdminGlassBackground {
        Scaffold(
            containerColor = Color.Transparent,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                NavigationBar(containerColor = AdminBgMid.copy(alpha = 0.92f)) {
                    tabs.forEachIndexed { index, (label, icon) ->
                        NavigationBarItem(
                            selected = selectedTab == index,
                            onClick = { selectedTab = index },
                            icon = { Icon(icon, contentDescription = label) },
                            label = { Text(label) }
                        )
                    }
                }
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .safeDrawingPadding()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(tabs[selectedTab].first, style = MaterialTheme.typography.headlineMedium, color = AdminText)
                        Text(
                            "${state.adminEmail ?: "Admin"} • ${state.adminRole ?: "moderator"}",
                            style = MaterialTheme.typography.labelSmall,
                            color = AdminCyan
                        )
                    }
                    IconButton(onClick = { vm.refreshAll() }, modifier = Modifier.testTag("admin_refresh_button")) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Refresh", tint = AdminText)
                    }
                    IconButton(onClick = { vm.signOut() }, modifier = Modifier.testTag("admin_logout_button")) {
                        Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = "Sign Out", tint = AdminRose)
                    }
                }

                when (selectedTab) {
                    0 -> OverviewTab(state)
                    1 -> ReportsTab(state, vm)
                    2 -> SessionsTab(state, vm)
                    3 -> ControlsTab(state, vm)
                }
            }
        }
    }
}

@Composable
private fun OverviewTab(state: AdminUiState) {
    val m = state.metrics
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (m == null) {
            AdminGlassCard(strong = true) {
                Text("Waiting for live server metrics", style = MaterialTheme.typography.titleLarge, color = AdminText)
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    "No fabricated statistics are ever shown. Ensure your Render backend & Neon PostgreSQL database are reachable, then tap Refresh.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = AdminMuted
                )
            }
        } else {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricCard("Total Sessions", m.totalSessions.toString(), AdminCyan, Modifier.weight(1f))
                MetricCard("Active Users", m.activeSessions.toString(), AdminEmerald, Modifier.weight(1f))
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricCard("Active Calls", m.activeCalls.toString(), AdminIndigo, Modifier.weight(1f))
                MetricCard("Waiting Queue", m.waitingQueue.toString(), AdminCyan, Modifier.weight(1f))
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricCard("Pending Reports", m.pendingReports.toString(), AdminAmber, Modifier.weight(1f))
                MetricCard("Suspended", m.suspendedSessions.toString(), AdminRose, Modifier.weight(1f))
            }
            AdminGlassCard(strong = true) {
                Text("Infrastructure Health", style = MaterialTheme.typography.titleLarge, color = AdminText)
                Spacer(modifier = Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AdminStatusBadge("API: ${m.backendStatus}", AdminEmerald)
                    AdminStatusBadge("Neon DB: ${m.databaseStatus}", if (m.databaseStatus == "connected") AdminEmerald else AdminRose)
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AdminStatusBadge(
                        "TURN: ${if (m.turnConfigured) m.turnProvider else "Missing"}",
                        if (m.turnConfigured) AdminCyan else AdminAmber
                    )
                    AdminStatusBadge(
                        if (m.matchingEnabled && !m.maintenanceMode) "Matching Live" else "Paused",
                        if (m.matchingEnabled && !m.maintenanceMode) AdminEmerald else AdminAmber
                    )
                }
            }
        }
    }
}

@Composable
private fun MetricCard(label: String, value: String, color: Color, modifier: Modifier) {
    AdminGlassCard(modifier = modifier, strong = true) {
        Text(value, style = MaterialTheme.typography.headlineLarge, color = color)
        Spacer(modifier = Modifier.height(4.dp))
        Text(label, style = MaterialTheme.typography.bodyMedium, color = AdminMuted)
    }
}

@Composable
private fun ReportsTab(state: AdminUiState, vm: AdminViewModel) {
    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 6.dp)) {
            listOf("pending", "reviewed", "resolved").forEach { status ->
                TextButton(
                    onClick = { vm.loadReports(status) },
                    modifier = Modifier.testTag("admin_filter_$status")
                ) {
                    AdminStatusBadge(
                        label = status.replaceFirstChar { it.uppercase() },
                        color = if (state.reportStatusFilter == status) AdminCyan else AdminMuted
                    )
                }
            }
        }
        if (state.reports.isEmpty()) {
            AdminGlassCard(modifier = Modifier.padding(top = 12.dp)) {
                Text("No reports in '${state.reportStatusFilter}' queue.", color = AdminMuted)
            }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(state.reports, key = { it.id }) { report ->
                    AdminGlassCard(strong = report.category == "child_safety") {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(report.category.uppercase(), style = MaterialTheme.typography.labelLarge, color = if (report.category == "child_safety") AdminRose else AdminAmber, modifier = Modifier.weight(1f))
                            AdminStatusBadge(report.status, AdminCyan)
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(report.details.ifBlank { "No notes submitted." }, style = MaterialTheme.typography.bodyMedium, color = AdminText)
                        Spacer(modifier = Modifier.height(6.dp))
                        Text("Reported: ${report.reportedRef ?: "unknown"} • ${report.createdAt}", style = MaterialTheme.typography.labelSmall, color = AdminMuted)
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton(onClick = { vm.resolveReport(report.id, "resolved", "Reviewed in Admin APK") }) {
                                Text("Resolve", color = AdminEmerald)
                            }
                            TextButton(onClick = { vm.resolveReport(report.id, "dismissed", "Dismissed") }) {
                                Text("Dismiss", color = AdminMuted)
                            }
                            report.reportedRef?.let { ref ->
                                TextButton(onClick = { vm.restrictSession(ref, "temp_suspend", "Report ${report.id}") }) {
                                    Text("Suspend 24h", color = AdminRose)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SessionsTab(state: AdminUiState, vm: AdminViewModel) {
    var query by remember { mutableStateOf("") }
    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                label = { Text("Search session ref or alias") },
                singleLine = true,
                modifier = Modifier.weight(1f).testTag("admin_session_search")
            )
            Spacer(modifier = Modifier.width(8.dp))
            IconButton(onClick = { vm.searchSessions(query) }) {
                Icon(Icons.Rounded.Search, contentDescription = "Search", tint = AdminCyan)
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(state.sessions, key = { it.sessionRef }) { s ->
                AdminGlassCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(s.displayAlias, style = MaterialTheme.typography.titleMedium, color = AdminText)
                            Text(s.sessionRef, style = MaterialTheme.typography.labelSmall, color = AdminMuted)
                        }
                        AdminStatusBadge(s.status, if (s.status == "active") AdminEmerald else AdminRose)
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = { vm.restrictSession(s.sessionRef, "temp_suspend", "Manual moderation") }) {
                            Text("Temp Ban", color = AdminAmber)
                        }
                        TextButton(onClick = { vm.restrictSession(s.sessionRef, "perm_suspend", "Severe policy violation") }) {
                            Text("Perm Ban", color = AdminRose)
                        }
                        TextButton(onClick = { vm.restrictSession(s.sessionRef, "unban", "Reinstated") }) {
                            Text("Unban", color = AdminEmerald)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ControlsTab(state: AdminUiState, vm: AdminViewModel) {
    var showShutdownConfirm by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        AdminGlassCard(strong = true) {
            Text("System Controls", style = MaterialTheme.typography.titleLarge, color = AdminText)
            Spacer(modifier = Modifier.height(10.dp))
            var cooldownText by remember(state.settings.skipCooldownSeconds) {
                mutableStateOf(state.settings.skipCooldownSeconds.toString())
            }
            var reportLimitText by remember(state.settings.maxReportsPerHour) {
                mutableStateOf(state.settings.maxReportsPerHour.toString())
            }
            var turnTtlText by remember(state.settings.turnTtlSeconds) {
                mutableStateOf(state.settings.turnTtlSeconds.toString())
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Matching Queue Enabled", modifier = Modifier.weight(1f), color = AdminText)
                Switch(
                    checked = state.settings.matchingEnabled,
                    onCheckedChange = { vm.updateSettings(state.settings.copy(matchingEnabled = it)) }
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Maintenance Mode", modifier = Modifier.weight(1f), color = AdminText)
                Switch(
                    checked = state.settings.maintenanceMode,
                    onCheckedChange = { vm.updateSettings(state.settings.copy(maintenanceMode = it)) }
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = cooldownText,
                    onValueChange = { cooldownText = it.filter(Char::isDigit).take(3) },
                    label = { Text("Skip Cooldown (s)") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = reportLimitText,
                    onValueChange = { reportLimitText = it.filter(Char::isDigit).take(3) },
                    label = { Text("Reports / hr") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = turnTtlText,
                onValueChange = { turnTtlText = it.filter(Char::isDigit).take(4) },
                label = { Text("TURN Credential TTL (seconds)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(10.dp))
            AdminActionButton(
                text = "Save Server Parameters",
                onClick = {
                    vm.updateSettings(
                        state.settings.copy(
                            skipCooldownSeconds = cooldownText.toIntOrNull()?.coerceIn(0, 120) ?: 5,
                            maxReportsPerHour = reportLimitText.toIntOrNull()?.coerceIn(1, 100) ?: 10,
                            turnTtlSeconds = turnTtlText.toIntOrNull()?.coerceIn(60, 3600) ?: 600
                        )
                    )
                },
                modifier = Modifier.fillMaxWidth(),
                testTag = "admin_save_settings_button"
            )
            Spacer(modifier = Modifier.height(10.dp))
            AdminActionButton(
                text = "EMERGENCY SHUTDOWN",
                onClick = { showShutdownConfirm = true },
                colors = listOf(AdminRose, Color(0xFFB91C1C)),
                modifier = Modifier.fillMaxWidth(),
                testTag = "admin_emergency_shutdown"
            )
        }

        AdminGlassCard {
            Text("Recent Audit Logs", style = MaterialTheme.typography.titleLarge, color = AdminText)
            Spacer(modifier = Modifier.height(8.dp))
            if (state.auditLogs.isEmpty()) {
                Text("No audit entries returned yet.", color = AdminMuted, style = MaterialTheme.typography.bodyMedium)
            } else {
                state.auditLogs.take(15).forEach { log ->
                    Column(modifier = Modifier.padding(vertical = 6.dp)) {
                        Text("${log.action} — ${log.summary}", style = MaterialTheme.typography.bodyMedium, color = AdminText)
                        Text("${log.adminEmail} • ${log.createdAt}", style = MaterialTheme.typography.labelSmall, color = AdminMuted)
                    }
                }
            }
        }
    }

    if (showShutdownConfirm) {
        AlertDialog(
            onDismissRequest = { showShutdownConfirm = false },
            title = { Text("Activate Emergency Shutdown?") },
            text = { Text("This immediately disables new matching and enables maintenance mode across the backend.") },
            confirmButton = {
                TextButton(onClick = {
                    showShutdownConfirm = false
                    vm.triggerEmergencyShutdown()
                }) { Text("Shutdown", color = AdminRose) }
            },
            dismissButton = {
                TextButton(onClick = { showShutdownConfirm = false }) { Text("Cancel") }
            }
        )
    }
}
