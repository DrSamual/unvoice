package com.example.unvoice.ui.screens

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.BluetoothAudio
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.PhoneInTalk
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.ui.theme.LocalGlassPalette
import com.example.unvoice.core.config.AppConfig
import com.example.unvoice.data.models.CallState
import com.example.unvoice.ui.UnvoiceUiState
import com.example.unvoice.ui.components.AuroraGlassBackground
import com.example.unvoice.ui.components.GlassCard
import com.example.unvoice.ui.components.GlassCircleControl
import com.example.unvoice.ui.components.GlassPill
import com.example.unvoice.ui.components.GlassPrimaryButton
import com.example.unvoice.ui.components.GlassSecondaryButton
import com.example.unvoice.ui.components.LiveAudioWaveform

@Composable
fun VoiceCallScreen(
    uiState: UnvoiceUiState,
    onToggleMute: () -> Unit,
    onCycleAudioOutput: () -> Unit,
    onNext: () -> Unit,
    onEndCall: () -> Unit,
    onRetryConnection: () -> Unit,
    onReport: (category: String, details: String) -> Unit,
    onBlock: () -> Unit
) {
    val g = LocalGlassPalette.current
    var showReportDialog by remember { mutableStateOf(false) }
    var showBlockDialog by remember { mutableStateOf(false) }

    val stateColor = when (uiState.callState) {
        CallState.Connected -> g.safeGreen
        CallState.Connecting, CallState.Reconnecting -> g.accentCyan
        CallState.NetworkUnstable -> g.warnAmber
        CallState.PartnerDisconnected, CallState.CallEnded -> g.textMuted
        is CallState.ConnectionFailed -> g.alertCoral
        CallState.Idle -> g.textMuted
    }

    val audioIcon = when (uiState.audioOutput) {
        AppConfig.AudioOutputMode.SPEAKER -> Icons.AutoMirrored.Rounded.VolumeUp
        AppConfig.AudioOutputMode.EARPIECE -> Icons.Rounded.PhoneInTalk
        AppConfig.AudioOutputMode.BLUETOOTH -> Icons.Rounded.BluetoothAudio
    }

    AuroraGlassBackground {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(horizontal = 22.dp, vertical = 18.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 520.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // Top privacy & mic status strip
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    GlassPill(
                        text = uiState.callState.label,
                        dotColor = stateColor
                    )
                    GlassPill(
                        text = if (uiState.isMuted) "Mic Muted" else "Mic Active",
                        dotColor = if (uiState.isMuted) g.warnAmber else g.alertCoral
                    )
                }

                // Partner glass centerpiece
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .size(164.dp)
                            .shadow(
                                elevation = 30.dp,
                                shape = CircleShape,
                                ambientColor = g.accentCyan.copy(alpha = 0.45f),
                                spotColor = g.accentViolet.copy(alpha = 0.55f)
                            )
                            .clip(CircleShape)
                            .border(2.dp, g.borderTop, CircleShape)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_partner_orb),
                            contentDescription = "Anonymous partner avatar",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }

                    Spacer(modifier = Modifier.height(22.dp))

                    Text(
                        text = uiState.partnerAlias,
                        style = MaterialTheme.typography.headlineLarge,
                        color = g.textPrimary,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "%02d:%02d".format(
                            uiState.callDurationSeconds / 60,
                            uiState.callDurationSeconds % 60
                        ),
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontFamily = com.example.ui.theme.JetBrainsMonoFontFamily
                        ),
                        color = g.accentCyan
                    )

                    Spacer(modifier = Modifier.height(24.dp))

                    // Real WebRTC audio-level waveform card (no fake waveform)
                    GlassCard(
                        contentPadding = 16.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        LiveAudioWaveform(
                            level = if (uiState.isMuted) 0f else uiState.audioLevel,
                            isActive = uiState.callState == CallState.Connected,
                            barCount = 28,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Encrypted anonymous voice",
                            style = MaterialTheme.typography.labelSmall,
                            color = g.textMuted,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    if (uiState.callState is CallState.ConnectionFailed) {
                        Spacer(modifier = Modifier.height(12.dp))
                        GlassCard(contentPadding = 12.dp) {
                            Text(
                                text = uiState.callState.reason,
                                style = MaterialTheme.typography.bodyMedium,
                                color = g.alertCoral,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            GlassSecondaryButton(
                                text = "Retry Connection",
                                icon = Icons.Rounded.Refresh,
                                onClick = onRetryConnection,
                                modifier = Modifier.fillMaxWidth(),
                                testTag = "call_retry_button"
                            )
                        }
                    }
                }

                // Bottom call control dock
                GlassCard(
                    elevated = true,
                    contentPadding = 18.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            GlassCircleControl(
                                icon = if (uiState.isMuted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                                contentDescription = if (uiState.isMuted) "Unmute microphone" else "Mute microphone",
                                active = uiState.isMuted,
                                onClick = onToggleMute,
                                testTag = "call_mute_button"
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = if (uiState.isMuted) "Muted" else "Mute",
                                style = MaterialTheme.typography.labelMedium,
                                color = g.textSecondary
                            )
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            GlassCircleControl(
                                icon = audioIcon,
                                contentDescription = "Switch audio output",
                                active = uiState.audioOutput == AppConfig.AudioOutputMode.SPEAKER,
                                onClick = onCycleAudioOutput,
                                testTag = "call_speaker_button"
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = uiState.audioOutput.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = g.textSecondary
                            )
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            GlassCircleControl(
                                icon = Icons.Rounded.CallEnd,
                                contentDescription = "End call",
                                destructive = true,
                                size = 64.dp,
                                onClick = onEndCall,
                                testTag = "call_end_button"
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "End",
                                style = MaterialTheme.typography.labelMedium,
                                color = g.alertCoral
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    GlassPrimaryButton(
                        text = "NEXT PARTNER",
                        icon = Icons.Rounded.SkipNext,
                        onClick = onNext,
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "call_next_button"
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        GlassSecondaryButton(
                            text = "Report",
                            icon = Icons.Rounded.Flag,
                            contentColor = g.warnAmber,
                            onClick = { showReportDialog = true },
                            modifier = Modifier.weight(1f),
                            testTag = "call_report_button"
                        )
                        GlassSecondaryButton(
                            text = "Block",
                            icon = Icons.Rounded.Block,
                            contentColor = g.alertCoral,
                            onClick = { showBlockDialog = true },
                            modifier = Modifier.weight(1f),
                            testTag = "call_block_button"
                        )
                    }
                }
            }
        }
    }

    if (showReportDialog) {
        ReportModalDialog(
            onDismiss = { showReportDialog = false },
            onSubmit = { category, details ->
                showReportDialog = false
                onReport(category, details)
            }
        )
    }

    if (showBlockDialog) {
        AlertDialog(
            onDismissRequest = { showBlockDialog = false },
            title = { Text("Block this user?") },
            text = { Text("The call will end immediately and you will not be matched with this anonymous user again.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showBlockDialog = false
                        onBlock()
                    },
                    modifier = Modifier.testTag("confirm_block_button")
                ) {
                    Text("Block & Leave", color = g.alertCoral)
                }
            },
            dismissButton = {
                TextButton(onClick = { showBlockDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun ReportModalDialog(
    onDismiss: () -> Unit,
    onSubmit: (category: String, details: String) -> Unit
) {
    val g = LocalGlassPalette.current
    var selectedCategory by remember { mutableStateOf(AppConfig.REPORT_CATEGORIES.first().first) }
    var notes by remember { mutableStateOf("") }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        GlassCard(
            elevated = true,
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp)
                .widthIn(max = 520.dp)
        ) {
            Text("Report User", style = MaterialTheme.typography.titleLarge, color = g.textPrimary)
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                "No call audio is recorded. Provide a brief category and note for moderation.",
                style = MaterialTheme.typography.bodyMedium,
                color = g.textMuted
            )
            Spacer(modifier = Modifier.height(10.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(210.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                AppConfig.REPORT_CATEGORIES.forEach { (key, label) ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        RadioButton(
                            selected = selectedCategory == key,
                            onClick = { selectedCategory = key }
                        )
                        Text(
                            text = label,
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (key == "child_safety") g.alertCoral else g.textPrimary
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it.take(300) },
                label = { Text("Optional details") },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("report_details_input"),
                maxLines = 3
            )
            Spacer(modifier = Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                GlassSecondaryButton(
                    text = "Cancel",
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                    testTag = "report_cancel_button"
                )
                GlassPrimaryButton(
                    text = "Submit",
                    onClick = { onSubmit(selectedCategory, notes.trim()) },
                    modifier = Modifier.weight(1f),
                    testTag = "report_submit_button"
                )
            }
        }
    }
}
