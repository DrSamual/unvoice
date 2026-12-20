package com.unvoice.admin.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.unvoice.admin.R
import com.unvoice.admin.data.AdminSessionItem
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
    var showPassword by remember { mutableStateOf(false) }
    var totp by remember { mutableStateOf("") }
    var showAdvanced by remember { mutableStateOf(false) }

    AdminGlassBackground {
        Scaffold(
            containerColor = Color.Transparent,
            snackbarHost = { SnackbarHost(snackbarHostState) }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(24.dp)
                    .verticalScroll(rememberScrollState()),
                contentAlignment = Alignment.Center
            ) {
                AdminGlassCard(
                    strong = true,
                    padding = 24.dp,
                    modifier = Modifier.fillMaxWidth().widthIn(max = 440.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Image(
                            painter = painterResource(id = R.drawable.ic_admin_logo),
                            contentDescription = "Unvoice Admin Logo",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(52.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .border(1.dp, AdminBorderTop, RoundedCornerShape(16.dp))
                        )
                        Spacer(modifier = Modifier.width(14.dp))
                        Column {
                            Text("Unvoice Admin", style = MaterialTheme.typography.headlineMedium, color = AdminText)
                            Text("Simple Control Panel", style = MaterialTheme.typography.bodyMedium, color = AdminMuted)
                        }
                    }

                    Spacer(modifier = Modifier.height(24.dp))

                    OutlinedTextField(
                        value = email,
                        onValueChange = { email = it },
                        label = { Text("Email") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("admin_email_input")
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = { Text("Password") },
                        visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { showPassword = !showPassword }) {
                                Icon(
                                    imageVector = if (showPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                    contentDescription = if (showPassword) "Hide password" else "Show password"
                                )
                            }
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("admin_password_input")
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    TextButton(
                        onClick = { showAdvanced = !showAdvanced },
                        modifier = Modifier.align(Alignment.Start)
                    ) {
                        Text(if (showAdvanced) "Hide advanced options" else "Advanced options", color = AdminMuted)
                        Icon(
                            imageVector = if (showAdvanced) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = null,
                            tint = AdminMuted,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    AnimatedVisibility(visible = showAdvanced) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = url,
                                onValueChange = { url = it },
                                label = { Text("Server URL") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("admin_url_input")
                            )
                            OutlinedTextField(
                                value = totp,
                                onValueChange = { totp = it },
                                label = { Text("2FA Code (if enabled)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("admin_totp_input")
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    if (isLoading) {
                        Box(modifier = Modifier.fillMaxWidth().height(50.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = AdminIndigo, modifier = Modifier.size(28.dp))
                        }
                    } else {
                        AdminActionButton(
                            text = "Sign In",
                            onClick = { onSignIn(url, email, password, totp) },
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "admin_login_button"
                        )
                    }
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
    val pendingCount = state.metrics?.pendingReports ?: 0
    val tabs = listOf(
        "Home" to Icons.Rounded.Home,
        "Reports" to Icons.Rounded.Flag,
        "Users" to Icons.Rounded.People
    )

    BackHandler(enabled = selectedTab != 0) {
        selectedTab = 0
    }

    AdminGlassBackground {
        Scaffold(
            containerColor = Color.Transparent,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                NavigationBar(containerColor = AdminBgMid.copy(alpha = 0.94f)) {
                    tabs.forEachIndexed { index, (label, icon) ->
                        NavigationBarItem(
                            selected = selectedTab == index,
                            onClick = { selectedTab = index },
                            icon = {
                                if (index == 1 && pendingCount > 0) {
                                    BadgedBox(badge = { Badge { Text("$pendingCount") } }) {
                                        Icon(icon, contentDescription = label)
                                    }
                                } else {
                                    Icon(icon, contentDescription = label)
                                }
                            },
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
                        if (!state.adminEmail.isNullOrBlank()) {
                            Text(state.adminEmail, style = MaterialTheme.typography.bodyMedium, color = AdminMuted)
                        }
                    }
                    if (state.isLoading) {
                        CircularProgressIndicator(
                            color = AdminIndigo,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(22.dp).padding(end = 2.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                    IconButton(onClick = { vm.refreshAll() }, modifier = Modifier.testTag("admin_refresh_button")) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Refresh", tint = AdminText)
                    }
                    IconButton(onClick = { vm.signOut() }, modifier = Modifier.testTag("admin_logout_button")) {
                        Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = "Sign Out", tint = AdminRose)
                    }
                }

                when (selectedTab) {
                    0 -> HomeTab(state, vm, onOpenReports = { selectedTab = 1 })
                    1 -> ReportsTab(state, vm)
                    2 -> UsersAndSettingsTab(state, vm)
                }
            }
        }
    }
}

@Composable
private fun HomeTab(
    state: AdminUiState,
    vm: AdminViewModel,
    onOpenReports: () -> Unit
) {
    val m = state.metrics
    var showPauseConfirm by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Big clear service status card
        val isLive = m != null && m.matchingEnabled && !m.maintenanceMode && m.databaseStatus == "connected"
        val statusColor = when {
            m == null -> AdminMuted
            m.databaseStatus != "connected" || !m.turnConfigured -> AdminAmber
            isLive -> AdminEmerald
            else -> AdminAmber
        }
        val statusTitle = when {
            m == null -> "Connecting..."
            m.maintenanceMode -> "Maintenance Mode"
            !m.matchingEnabled -> "Calls Paused"
            m.databaseStatus != "connected" -> "Database Issue"
            !m.turnConfigured -> "Voice Relay Setup Needed"
            else -> "Service is Live"
        }

        AdminGlassCard(strong = true) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(12.dp)
                        .clip(CircleShape)
                        .background(statusColor)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(statusTitle, style = MaterialTheme.typography.titleLarge, color = AdminText)
            }
            if (m != null) {
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AdminStatusBadge("Server OK", AdminEmerald)
                    AdminStatusBadge(
                        label = if (m.databaseStatus == "connected") "DB Ready" else "DB Off",
                        color = if (m.databaseStatus == "connected") AdminEmerald else AdminRose
                    )
                    AdminStatusBadge(
                        label = if (m.turnConfigured) "Voice OK" else "No TURN",
                        color = if (m.turnConfigured) AdminCyan else AdminAmber
                    )
                }
            } else {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    "Tap the refresh icon above to load live status.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = AdminMuted
                )
            }
        }

        // 2x2 simple live numbers
        if (m != null) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricTile("Online", m.activeSessions.toString(), AdminEmerald, Modifier.weight(1f))
                MetricTile("Active Calls", m.activeCalls.toString(), AdminIndigo, Modifier.weight(1f))
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricTile("Waiting", m.waitingQueue.toString(), AdminCyan, Modifier.weight(1f))
                MetricTile(
                    label = "Pending Reports",
                    value = m.pendingReports.toString(),
                    color = if (m.pendingReports > 0) AdminRose else AdminMuted,
                    modifier = Modifier.weight(1f),
                    onClick = onOpenReports
                )
            }
        }

        // Quick On/Off Controls right on Home
        AdminGlassCard(strong = true) {
            Text("Quick Controls", style = MaterialTheme.typography.titleLarge, color = AdminText)
            Spacer(modifier = Modifier.height(8.dp))
            ToggleRow(
                title = "Voice Matching",
                subtitle = if (state.settings.matchingEnabled) "Users can connect now" else "New calls are paused",
                checked = state.settings.matchingEnabled,
                onCheckedChange = { vm.updateSettings(state.settings.copy(matchingEnabled = it)) }
            )
            Spacer(modifier = Modifier.height(6.dp))
            ToggleRow(
                title = "Maintenance Mode",
                subtitle = "Temporarily pause app for updates",
                checked = state.settings.maintenanceMode,
                onCheckedChange = { vm.updateSettings(state.settings.copy(maintenanceMode = it)) }
            )
            Spacer(modifier = Modifier.height(12.dp))
            OutlinedButton(
                onClick = { showPauseConfirm = true },
                colors = ButtonDefaults.outlinedButtonColors(contentColor = AdminRose),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("admin_emergency_shutdown")
            ) {
                Icon(Icons.Rounded.Warning, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Pause Everything Now", fontWeight = FontWeight.SemiBold)
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
    }

    if (showPauseConfirm) {
        AlertDialog(
            onDismissRequest = { showPauseConfirm = false },
            title = { Text("Pause everything?") },
            text = { Text("New voice calls will stop immediately until you turn them back on.") },
            confirmButton = {
                TextButton(onClick = {
                    showPauseConfirm = false
                    vm.triggerEmergencyShutdown()
                }) { Text("Pause Now", color = AdminRose) }
            },
            dismissButton = {
                TextButton(onClick = { showPauseConfirm = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = AdminText)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = AdminMuted)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun MetricTile(
    label: String,
    value: String,
    color: Color,
    modifier: Modifier,
    onClick: (() -> Unit)? = null
) {
    AdminGlassCard(modifier = modifier, strong = true, onClick = onClick) {
        Text(value, style = MaterialTheme.typography.headlineLarge, color = color)
        Spacer(modifier = Modifier.height(2.dp))
        Text(label, style = MaterialTheme.typography.bodyMedium, color = AdminMuted)
    }
}

@Composable
private fun ReportsTab(state: AdminUiState, vm: AdminViewModel) {
    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(bottom = 10.dp)
        ) {
            listOf("pending" to "Pending", "resolved" to "Resolved", "dismissed" to "Dismissed").forEach { (key, label) ->
                FilterChip(
                    selected = state.reportStatusFilter == key,
                    onClick = { vm.loadReports(key) },
                    label = { Text(label) },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("admin_filter_$key")
                )
            }
        }

        if (state.reports.isEmpty()) {
            AdminGlassCard(strong = true, modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = AdminEmerald)
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "No ${state.reportStatusFilter} reports right now.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = AdminText
                    )
                }
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(state.reports, key = { it.id }) { report ->
                    val urgent = report.category == "child_safety"
                    AdminGlassCard(strong = urgent) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = report.category.replace("_", " ").replaceFirstChar { it.uppercase() },
                                style = MaterialTheme.typography.titleMedium,
                                color = if (urgent) AdminRose else AdminAmber,
                                modifier = Modifier.weight(1f)
                            )
                            if (urgent) {
                                AdminStatusBadge("Urgent", AdminRose)
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = report.details.ifBlank { "No details provided." },
                            style = MaterialTheme.typography.bodyMedium,
                            color = AdminText
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "User: ${report.reportedRef ?: "unknown"}",
                            style = MaterialTheme.typography.labelSmall,
                            color = AdminMuted
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        if (report.status == "pending") {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = { vm.resolveReport(report.id, "resolved", "Resolved in Admin App") },
                                    colors = ButtonDefaults.buttonColors(containerColor = AdminEmerald),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                ) {
                                    Text("Resolve")
                                }
                                report.reportedRef?.let { ref ->
                                    Button(
                                        onClick = { vm.restrictSession(ref, "temp_suspend", "Report ${report.id}") },
                                        colors = ButtonDefaults.buttonColors(containerColor = AdminRose),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                    ) {
                                        Text("Ban 24h")
                                    }
                                }
                            }
                            TextButton(
                                onClick = { vm.resolveReport(report.id, "dismissed", "Dismissed") },
                                modifier = Modifier.align(Alignment.End).heightIn(min = 48.dp)
                            ) {
                                Text("Dismiss", color = AdminMuted)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun UsersAndSettingsTab(state: AdminUiState, vm: AdminViewModel) {
    var query by remember { mutableStateOf(state.sessionQuery) }
    var showServerSettings by remember { mutableStateOf(false) }
    var showLogs by remember { mutableStateOf(false) }
    var permBanTarget by remember { mutableStateOf<AdminSessionItem?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Search user name or ID") },
                    singleLine = true,
                    modifier = Modifier.weight(1f).testTag("admin_session_search")
                )
                Spacer(modifier = Modifier.width(8.dp))
                IconButton(onClick = { vm.searchSessions(query) }) {
                    Icon(Icons.Rounded.Search, contentDescription = "Search users", tint = AdminIndigo)
                }
            }
        }

        if (state.sessions.isEmpty()) {
            item {
                AdminGlassCard {
                    Text(
                        text = if (query.isBlank()) "No users found yet." else "No users matched \"$query\".",
                        style = MaterialTheme.typography.bodyMedium,
                        color = AdminMuted
                    )
                }
            }
        } else {
            items(state.sessions, key = { it.sessionRef }) { s ->
                val isActive = s.status == "active"
                AdminGlassCard(strong = true) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(s.displayAlias, style = MaterialTheme.typography.titleMedium, color = AdminText)
                            Text(s.sessionRef, style = MaterialTheme.typography.labelSmall, color = AdminMuted)
                        }
                        AdminStatusBadge(
                            label = if (isActive) "Active" else "Banned",
                            color = if (isActive) AdminEmerald else AdminRose
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (isActive) {
                            OutlinedButton(
                                onClick = { vm.restrictSession(s.sessionRef, "temp_suspend", "Manual moderation") },
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = AdminAmber),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                            ) {
                                Text("Ban 24h")
                            }
                            TextButton(
                                onClick = { permBanTarget = s },
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text("Perm Ban", color = AdminRose)
                            }
                        } else {
                            Button(
                                onClick = { vm.restrictSession(s.sessionRef, "unban", "Reinstated") },
                                colors = ButtonDefaults.buttonColors(containerColor = AdminEmerald),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                            ) {
                                Text("Unban User")
                            }
                        }
                    }
                }
            }
        }

        // Collapsible Server Settings (keeps daily UX clean)
        item {
            Spacer(modifier = Modifier.height(4.dp))
            AdminGlassCard {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clickable { showServerSettings = !showServerSettings },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("More Settings", style = MaterialTheme.typography.titleMedium, color = AdminText, modifier = Modifier.weight(1f))
                    Icon(
                        if (showServerSettings) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = null,
                        tint = AdminMuted
                    )
                }
                AnimatedVisibility(visible = showServerSettings) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                        var cooldownText by remember(state.settings.skipCooldownSeconds) {
                            mutableStateOf(state.settings.skipCooldownSeconds.toString())
                        }
                        var reportLimitText by remember(state.settings.maxReportsPerHour) {
                            mutableStateOf(state.settings.maxReportsPerHour.toString())
                        }
                        OutlinedTextField(
                            value = cooldownText,
                            onValueChange = { cooldownText = it.filter(Char::isDigit).take(3) },
                            label = { Text("Skip cooldown (seconds)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = reportLimitText,
                            onValueChange = { reportLimitText = it.filter(Char::isDigit).take(3) },
                            label = { Text("Max reports per hour") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        AdminActionButton(
                            text = "Save Settings",
                            onClick = {
                                vm.updateSettings(
                                    state.settings.copy(
                                        skipCooldownSeconds = cooldownText.toIntOrNull()?.coerceIn(0, 120) ?: 5,
                                        maxReportsPerHour = reportLimitText.toIntOrNull()?.coerceIn(1, 100) ?: 10
                                    )
                                )
                            },
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "admin_save_settings_button"
                        )
                    }
                }
            }
        }

        // Collapsible Activity Log
        item {
            AdminGlassCard {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clickable { showLogs = !showLogs },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Recent Activity", style = MaterialTheme.typography.titleMedium, color = AdminText, modifier = Modifier.weight(1f))
                    Icon(
                        if (showLogs) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = null,
                        tint = AdminMuted
                    )
                }
                AnimatedVisibility(visible = showLogs) {
                    Column(modifier = Modifier.padding(top = 6.dp)) {
                        if (state.auditLogs.isEmpty()) {
                            Text("No recent activity yet.", color = AdminMuted, style = MaterialTheme.typography.bodyMedium)
                        } else {
                            state.auditLogs.take(10).forEach { log ->
                                Column(modifier = Modifier.padding(vertical = 5.dp)) {
                                    Text(log.summary, style = MaterialTheme.typography.bodyMedium, color = AdminText)
                                    Text("${log.adminEmail} • ${log.action}", style = MaterialTheme.typography.labelSmall, color = AdminMuted)
                                }
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
        }
    }

    permBanTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { permBanTarget = null },
            title = { Text("Permanently ban ${target.displayAlias}?") },
            text = { Text("This user will not be able to connect unless you unban them later.") },
            confirmButton = {
                TextButton(onClick = {
                    val ref = target.sessionRef
                    permBanTarget = null
                    vm.restrictSession(ref, "perm_suspend", "Permanent ban by admin")
                }) { Text("Perm Ban", color = AdminRose) }
            },
            dismissButton = {
                TextButton(onClick = { permBanTarget = null }) { Text("Cancel") }
            }
        )
    }
}
