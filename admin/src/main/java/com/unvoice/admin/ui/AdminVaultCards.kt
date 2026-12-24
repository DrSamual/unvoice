package com.unvoice.admin.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.ThumbDown
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.unvoice.admin.data.AdminAnalyticsResponse
import com.unvoice.admin.data.SystemSettingsDto
import com.unvoice.admin.theme.AdminAmber
import com.unvoice.admin.theme.AdminCyan
import com.unvoice.admin.theme.AdminEmerald
import com.unvoice.admin.theme.AdminIndigo
import com.unvoice.admin.theme.AdminMuted
import com.unvoice.admin.theme.AdminRose
import com.unvoice.admin.theme.AdminText

@Composable
internal fun TrendWaveCard(analytics: AdminAnalyticsResponse?) {
    AdminGlassCard(strong = true) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "TrendWave • 7 Days",
                style = MaterialTheme.typography.titleLarge,
                color = AdminText,
                modifier = Modifier.weight(1f)
            )
            if (analytics != null && (analytics.likes > 0 || analytics.dislikes > 0)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(AdminIndigo.copy(alpha = 0.08f))
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Icon(Icons.Rounded.ThumbUp, contentDescription = "Positive Vibe Check", tint = AdminEmerald, modifier = Modifier.size(14.dp))
                    Text("${analytics.likes}", style = MaterialTheme.typography.labelSmall, color = AdminEmerald, fontWeight = FontWeight.SemiBold)
                    Icon(Icons.Rounded.ThumbDown, contentDescription = "Negative Vibe Check", tint = AdminRose, modifier = Modifier.size(14.dp))
                    Text("${analytics.dislikes}", style = MaterialTheme.typography.labelSmall, color = AdminRose, fontWeight = FontWeight.SemiBold)
                }
            }
        }
        Spacer(modifier = Modifier.height(10.dp))

        val days = analytics?.days.orEmpty()
        val maxVal = days.maxOfOrNull { maxOf(it.calls, it.sessions) } ?: 0

        if (days.isEmpty() || maxVal == 0) {
            Text(
                text = if (analytics == null) {
                    "Tap refresh to load live 7-day activity."
                } else {
                    "No voice calls or new voices recorded in the last 7 days yet."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = AdminMuted
            )
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(112.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                days.forEach { day ->
                    val callFraction = (day.calls.toFloat() / maxVal.toFloat()).coerceIn(0f, 1f)
                    val sessionFraction = (day.sessions.toFloat() / maxVal.toFloat()).coerceIn(0f, 1f)
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Bottom,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = "${day.calls}",
                            style = MaterialTheme.typography.labelSmall,
                            color = AdminIndigo
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                            verticalAlignment = Alignment.Bottom,
                            modifier = Modifier.height(68.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(8.dp)
                                    .height((callFraction * 66f).coerceAtLeast(if (day.calls > 0) 6f else 2f).dp)
                                    .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                                    .background(AdminIndigo)
                            )
                            Box(
                                modifier = Modifier
                                    .width(8.dp)
                                    .height((sessionFraction * 66f).coerceAtLeast(if (day.sessions > 0) 6f else 2f).dp)
                                    .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                                    .background(AdminCyan.copy(alpha = 0.75f))
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(day.label.take(3), style = MaterialTheme.typography.labelSmall, color = AdminMuted)
                    }
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                LegendDot("Calls", AdminIndigo)
                LegendDot("New Voices", AdminCyan)
                if (analytics != null && (analytics.likes == 0 && analytics.dislikes == 0)) {
                    Text("• No Vibe Check yet", style = MaterialTheme.typography.labelSmall, color = AdminMuted)
                }
            }
        }
    }
}

@Composable
private fun LegendDot(label: String, color: androidx.compose.ui.graphics.Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(color)
        )
        Text(label, style = MaterialTheme.typography.labelSmall, color = AdminMuted)
    }
}

@Composable
internal fun BroadcastBarCard(
    settings: SystemSettingsDto,
    onSave: (SystemSettingsDto) -> Unit
) {
    var message by remember(settings.broadcastMessage) { mutableStateOf(settings.broadcastMessage) }
    var active by remember(settings.broadcastActive) { mutableStateOf(settings.broadcastActive) }

    AdminGlassCard(strong = true) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Campaign, contentDescription = null, tint = AdminIndigo, modifier = Modifier.size(22.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Broadcast Bar", style = MaterialTheme.typography.titleMedium, color = AdminText, modifier = Modifier.weight(1f))
            Switch(
                checked = active,
                onCheckedChange = { active = it },
                modifier = Modifier.testTag("admin_broadcast_toggle")
            )
        }
        Text(
            text = "Publish a live Pulse Notice banner to every WhisperLine user.",
            style = MaterialTheme.typography.bodyMedium,
            color = AdminMuted
        )
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedTextField(
            value = message,
            onValueChange = { if (it.length <= 240) message = it },
            label = { Text("Pulse Notice message") },
            placeholder = { Text("e.g. Scheduled voice maintenance at 2 AM") },
            maxLines = 3,
            modifier = Modifier.fillMaxWidth().testTag("admin_broadcast_input")
        )
        Spacer(modifier = Modifier.height(10.dp))
        AdminActionButton(
            text = if (active && message.isNotBlank()) "Publish Notice" else "Save Notice",
            onClick = {
                onSave(settings.copy(broadcastActive = active && message.isNotBlank(), broadcastMessage = message.trim()))
            },
            modifier = Modifier.fillMaxWidth(),
            testTag = "admin_broadcast_save"
        )
    }
}

@Composable
internal fun AutoGuardCard(
    settings: SystemSettingsDto,
    onSave: (SystemSettingsDto) -> Unit
) {
    var thresholdText by remember(settings.autoBanUniqueReports) {
        mutableStateOf(settings.autoBanUniqueReports.toString())
    }
    var banHours by remember(settings.autoBanHours) {
        mutableStateOf(settings.autoBanHours)
    }
    var cooldownText by remember(settings.skipCooldownSeconds) {
        mutableStateOf(settings.skipCooldownSeconds.toString())
    }
    var reportLimitText by remember(settings.maxReportsPerHour) {
        mutableStateOf(settings.maxReportsPerHour.toString())
    }

    AdminGlassCard(strong = true) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Shield, contentDescription = null, tint = AdminEmerald, modifier = Modifier.size(22.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Auto-Guard", style = MaterialTheme.typography.titleMedium, color = AdminText, modifier = Modifier.weight(1f))
            AdminStatusBadge("${thresholdText.ifBlank { "4" }} unique", AdminEmerald)
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "Auto-suspends only when unique users report the same person. One user cannot report repeatedly.",
            style = MaterialTheme.typography.bodyMedium,
            color = AdminMuted
        )
        Spacer(modifier = Modifier.height(10.dp))

        Text("Unique reporters required", style = MaterialTheme.typography.labelSmall, color = AdminMuted)
        Spacer(modifier = Modifier.height(4.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            listOf(4, 5).forEach { preset ->
                FilterChip(
                    selected = thresholdText == preset.toString(),
                    onClick = { thresholdText = preset.toString() },
                    label = { Text("$preset users") },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("admin_guard_preset_$preset")
                )
            }
            OutlinedTextField(
                value = thresholdText,
                onValueChange = { thresholdText = it.filter(Char::isDigit).take(2) },
                label = { Text("2–20") },
                singleLine = true,
                modifier = Modifier.weight(1f).testTag("admin_guard_threshold_input")
            )
        }

        Spacer(modifier = Modifier.height(8.dp))
        Text("Suspension length", style = MaterialTheme.typography.labelSmall, color = AdminMuted)
        Spacer(modifier = Modifier.height(4.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(12 to "12h", 24 to "24h", 72 to "3d", 168 to "7d").forEach { (hours, label) ->
                FilterChip(
                    selected = banHours == hours,
                    onClick = { banHours = hours },
                    label = { Text(label) },
                    modifier = Modifier.heightIn(min = 48.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = cooldownText,
                onValueChange = { cooldownText = it.filter(Char::isDigit).take(3) },
                label = { Text("Skip cooldown (s)") },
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

        Spacer(modifier = Modifier.height(10.dp))
        AdminActionButton(
            text = "Save Auto-Guard",
            onClick = {
                onSave(
                    settings.copy(
                        autoBanUniqueReports = thresholdText.toIntOrNull()?.coerceIn(2, 20) ?: 4,
                        autoBanHours = banHours.coerceIn(1, 720),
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

@Composable
internal fun TeamKeysCard(
    adminRole: String?,
    onChangePassword: (String, String) -> Unit,
    onAddModerator: (String, String, String) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    var currentPass by remember { mutableStateOf("") }
    var newPass by remember { mutableStateOf("") }
    var modEmail by remember { mutableStateOf("") }
    var modPass by remember { mutableStateOf("") }
    var modRole by remember { mutableStateOf("moderator") }

    AdminGlassCard {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clickable { expanded = !expanded }
                .testTag("admin_team_keys_toggle"),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Rounded.Key, contentDescription = null, tint = AdminIndigo, modifier = Modifier.size(20.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Team Keys", style = MaterialTheme.typography.titleMedium, color = AdminText, modifier = Modifier.weight(1f))
            Icon(
                if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                contentDescription = null,
                tint = AdminMuted
            )
        }
        AnimatedVisibility(visible = expanded) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                Text("Change your password", style = MaterialTheme.typography.labelSmall, color = AdminMuted)
                OutlinedTextField(
                    value = currentPass,
                    onValueChange = { currentPass = it },
                    label = { Text("Current password") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = newPass,
                    onValueChange = { newPass = it },
                    label = { Text("New password (8+ chars)") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedButton(
                    onClick = {
                        onChangePassword(currentPass, newPass)
                        currentPass = ""
                        newPass = ""
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("admin_change_password_button")
                ) {
                    Text("Update Password")
                }

                if (adminRole == "super_admin") {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text("Add Team Member", style = MaterialTheme.typography.labelSmall, color = AdminMuted)
                    OutlinedTextField(
                        value = modEmail,
                        onValueChange = { modEmail = it },
                        label = { Text("Email address") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = modPass,
                        onValueChange = { modPass = it },
                        label = { Text("Temporary password (8+ chars)") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("moderator" to "Moderator", "analyst" to "Analyst").forEach { (key, label) ->
                            FilterChip(
                                selected = modRole == key,
                                onClick = { modRole = key },
                                label = { Text(label) },
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                        }
                    }
                    AdminActionButton(
                        text = "Add Member",
                        onClick = {
                            onAddModerator(modEmail, modPass, modRole)
                            modEmail = ""
                            modPass = ""
                        },
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "admin_add_moderator_button"
                    )
                }
            }
        }
    }
}

@Composable
internal fun PurgeVaultCard(onPurge: () -> Unit) {
    var confirmOpen by remember { mutableStateOf(false) }

    AdminGlassCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.CleaningServices, contentDescription = null, tint = AdminAmber, modifier = Modifier.size(20.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text("Purge Vault", style = MaterialTheme.typography.titleMedium, color = AdminText)
                Text("Remove expired sessions (>7d), old calls (>30d), and logs (>90d).", style = MaterialTheme.typography.bodyMedium, color = AdminMuted)
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        OutlinedButton(
            onClick = { confirmOpen = true },
            colors = ButtonDefaults.outlinedButtonColors(contentColor = AdminAmber),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("admin_purge_vault_button")
        ) {
            Text("Clean Old Records")
        }
    }

    if (confirmOpen) {
        AlertDialog(
            onDismissRequest = { confirmOpen = false },
            title = { Text("Run Purge Vault?") },
            text = { Text("Only expired sessions, ended calls older than 30 days, and audit logs older than 90 days will be removed. Active users and pending reports stay untouched.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmOpen = false
                    onPurge()
                }) { Text("Clean Now", color = AdminAmber) }
            },
            dismissButton = {
                TextButton(onClick = { confirmOpen = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
internal fun UpdateBeamCard(
    settings: SystemSettingsDto,
    onSave: (SystemSettingsDto) -> Unit,
    onInvalidUrl: (String) -> Unit
) {
    val context = LocalContext.current
    var enabled by remember(settings.updateEnabled) { mutableStateOf(settings.updateEnabled) }
    var versionCodeText by remember(settings.latestVersionCode) { mutableStateOf(settings.latestVersionCode.toString()) }
    var versionName by remember(settings.latestVersionName) { mutableStateOf(settings.latestVersionName) }
    var minCodeText by remember(settings.minSupportedVersionCode) { mutableStateOf(settings.minSupportedVersionCode.toString()) }
    var updateUrl by remember(settings.updateUrl) { mutableStateOf(settings.updateUrl) }
    var updateNotes by remember(settings.updateNotes) { mutableStateOf(settings.updateNotes) }
    var channelUrl by remember(settings.telegramChannelUrl) { mutableStateOf(settings.telegramChannelUrl) }

    val cleanUrl = updateUrl.trim()
    val host = runCatching { Uri.parse(cleanUrl).host?.lowercase().orEmpty() }.getOrDefault("")
    val linkBadge = when {
        host == "t.me" || host.endsWith(".t.me") || host == "telegram.me" || host == "telegram.dog" -> "Telegram" to AdminCyan
        host == "drive.google.com" || host == "docs.google.com" -> "Google Drive" to AdminEmerald
        cleanUrl.startsWith("https://") -> "Web Link" to AdminIndigo
        else -> "HTTPS Required" to AdminRose
    }

    AdminGlassCard(strong = true) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.SystemUpdate, contentDescription = null, tint = AdminIndigo, modifier = Modifier.size(22.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Update Beam", style = MaterialTheme.typography.titleMedium, color = AdminText, modifier = Modifier.weight(1f))
            AdminStatusBadge(linkBadge.first, linkBadge.second)
            Spacer(modifier = Modifier.width(6.dp))
            Switch(
                checked = enabled,
                onCheckedChange = { enabled = it },
                modifier = Modifier.testTag("admin_update_enabled_toggle")
            )
        }
        Text(
            text = "Push in-app updates via Google Drive or Telegram links. Set min version higher than old app code to force update.",
            style = MaterialTheme.typography.bodyMedium,
            color = AdminMuted
        )
        Spacer(modifier = Modifier.height(10.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = versionCodeText,
                onValueChange = { versionCodeText = it.filter(Char::isDigit).take(6) },
                label = { Text("Latest code") },
                singleLine = true,
                modifier = Modifier.weight(1f).testTag("admin_update_code_input")
            )
            OutlinedTextField(
                value = versionName,
                onValueChange = { if (it.length <= 32) versionName = it },
                label = { Text("Version name") },
                placeholder = { Text("1.1") },
                singleLine = true,
                modifier = Modifier.weight(1f).testTag("admin_update_name_input")
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedTextField(
            value = minCodeText,
            onValueChange = { minCodeText = it.filter(Char::isDigit).take(6) },
            label = { Text("Force update below code") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("admin_update_min_code_input")
        )
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedTextField(
            value = updateUrl,
            onValueChange = { if (it.length <= 500) updateUrl = it },
            label = { Text("Update URL (Drive or Telegram)") },
            placeholder = { Text("https://t.me/unvoicechat or https://drive.google.com/...") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("admin_update_url_input")
        )
        Spacer(modifier = Modifier.height(4.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = updateUrl.trim() == "https://t.me/unvoicechat",
                onClick = { updateUrl = "https://t.me/unvoicechat" },
                label = { Text("Use @unvoicechat") },
                modifier = Modifier.heightIn(min = 48.dp)
            )
            OutlinedButton(
                onClick = {
                    val uri = runCatching { Uri.parse(cleanUrl) }.getOrNull()
                    if (uri != null && uri.scheme.equals("https", true) && !uri.host.isNullOrBlank()) {
                        runCatching {
                            context.startActivity(Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                        }.onFailure { onInvalidUrl("Could not open link on this device.") }
                    } else {
                        onInvalidUrl("Enter a valid https:// Drive or Telegram link first.")
                    }
                },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.heightIn(min = 48.dp).testTag("admin_update_test_link")
            ) {
                Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = "Test link", modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Test")
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedTextField(
            value = channelUrl,
            onValueChange = { if (it.length <= 500) channelUrl = it },
            label = { Text("Official Telegram Channel") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("admin_telegram_channel_input")
        )
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedTextField(
            value = updateNotes,
            onValueChange = { if (it.length <= 600) updateNotes = it },
            label = { Text("What's new / Release notes") },
            maxLines = 3,
            modifier = Modifier.fillMaxWidth().testTag("admin_update_notes_input")
        )
        Spacer(modifier = Modifier.height(10.dp))
        AdminActionButton(
            text = "Save Update Beam",
            onClick = {
                val targetUrl = updateUrl.trim().ifBlank { "https://t.me/unvoicechat" }
                val targetChannel = channelUrl.trim().ifBlank { "https://t.me/unvoicechat" }
                if (!targetUrl.startsWith("https://") || !targetChannel.startsWith("https://")) {
                    onInvalidUrl("Both Update URL and Telegram URL must start with https://")
                    return@AdminActionButton
                }
                val latestCode = versionCodeText.toIntOrNull()?.coerceIn(1, 999999) ?: 1
                val minCode = minCodeText.toIntOrNull()?.coerceIn(1, 999999) ?: 1
                onSave(
                    settings.copy(
                        updateEnabled = enabled,
                        latestVersionCode = latestCode,
                        latestVersionName = versionName.trim().ifBlank { "1.0" },
                        minSupportedVersionCode = minCode,
                        updateUrl = targetUrl,
                        updateNotes = updateNotes.trim(),
                        telegramChannelUrl = targetChannel
                    )
                )
            },
            modifier = Modifier.fillMaxWidth(),
            testTag = "admin_update_save_button"
        )
    }
}
