package com.example.unvoice.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PhoneInTalk
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ui.theme.LocalGlassPalette
import com.example.unvoice.core.config.AppConfig
import com.example.unvoice.core.config.UnvoiceCopy
import com.example.unvoice.data.models.CallState
import com.example.unvoice.ui.UnvoiceUiState
import com.example.unvoice.ui.components.AuroraGlassBackground
import com.example.unvoice.ui.components.GlassCard
import com.example.unvoice.ui.components.GlassCircleControl
import com.example.unvoice.ui.components.GlassPill
import com.example.unvoice.ui.components.GlassPrimaryButton
import com.example.unvoice.ui.components.GlassSecondaryButton
import com.example.unvoice.ui.components.LiveAudioWaveform
import kotlinx.coroutines.delay

@Composable
fun VoiceCallScreen(
    uiState: UnvoiceUiState,
    onToggleMute: () -> Unit,
    onCycleAudioOutput: () -> Unit,
    onNext: () -> Unit,
    onEndCall: () -> Unit,
    onRetryConnection: () -> Unit,
    onReport: (category: String, details: String) -> Unit,
    onBlock: () -> Unit,
    onSendReaction: (String) -> Unit = {},
    onShufflePrompt: () -> Unit = {}
) {
    val g = LocalGlassPalette.current
    val s = UnvoiceCopy.forLocale(uiState.appLocale)
    val prompts = UnvoiceCopy.sparkPrompts(uiState.appLocale == "bn")
    val currentPrompt = prompts[uiState.sparkPromptIndex % prompts.size]
    var showReportDialog by remember { mutableStateOf(false) }
    var showBlockDialog by remember { mutableStateOf(false) }
    var visibleReaction by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(uiState.reactionSeq) {
        if (uiState.reactionSeq > 0 && !uiState.reactionEmoji.isNullOrBlank()) {
            visibleReaction = uiState.reactionEmoji
            delay(1800L)
            visibleReaction = null
        }
    }

    val stateColor = when (uiState.callState) {
        CallState.Connected -> g.safeGreen
        CallState.Connecting, CallState.Reconnecting -> g.accentCyan
        CallState.NetworkUnstable -> g.warnAmber
        CallState.PartnerDisconnected, CallState.CallEnded -> g.textMuted
        is CallState.ConnectionFailed -> g.alertCoral
        CallState.Idle -> g.textMuted
    }
    val signalLabel = when (uiState.callState) {
        CallState.Connected -> s.signalClear
        CallState.Reconnecting, CallState.Connecting -> s.signalWeak
        else -> s.signalPoor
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
                        text = if (uiState.callState == CallState.Connected) signalLabel else uiState.callState.label,
                        dotColor = stateColor,
                        modifier = Modifier.testTag("call_signal_pulse_pill")
                    )
                    GlassPill(
                        text = if (uiState.isMuted) s.muted else "Mic Live",
                        dotColor = if (uiState.isMuted) g.warnAmber else g.alertCoral
                    )
                }

                // Clean human monogram avatar with live voice pulse rings (no AI-style dark orb)
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    val pulseTransition = rememberInfiniteTransition(label = "call_avatar_pulse")
                    val ringScale by pulseTransition.animateFloat(
                        initialValue = 1f,
                        targetValue = if (uiState.callState == CallState.Connected) 1.07f else 1.12f,
                        animationSpec = infiniteRepeatable(
                            animation = tween(1600, easing = FastOutSlowInEasing),
                            repeatMode = RepeatMode.Reverse
                        ),
                        label = "ring_scale"
                    )
                    val initial = uiState.partnerAlias.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "U"
                    val isLive = uiState.callState == CallState.Connected
                    val ringTint = if (isLive) g.safeGreen else g.accentBlue

                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.size(176.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(164.dp)
                                .scale(ringScale + (if (isLive) uiState.audioLevel * 0.09f else 0f))
                                .clip(CircleShape)
                                .background(ringTint.copy(alpha = 0.09f))
                                .border(1.dp, ringTint.copy(alpha = 0.25f), CircleShape)
                        )
                        Box(
                            modifier = Modifier
                                .size(138.dp)
                                .shadow(
                                    elevation = 16.dp,
                                    shape = CircleShape,
                                    ambientColor = ringTint.copy(alpha = 0.22f),
                                    spotColor = g.accentViolet.copy(alpha = 0.25f)
                                )
                                .clip(CircleShape)
                                .background(
                                    Brush.linearGradient(
                                        listOf(g.accentBlue, g.accentViolet)
                                    )
                                )
                                .border(3.dp, Color.White.copy(alpha = 0.9f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = initial,
                                fontSize = 54.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(end = 22.dp, bottom = 22.dp)
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(Color.White)
                                .border(2.dp, ringTint.copy(alpha = 0.4f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Person,
                                contentDescription = "Anonymous voice partner",
                                tint = ringTint,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                        androidx.compose.animation.AnimatedVisibility(
                            visible = visibleReaction != null,
                            enter = fadeIn() + scaleIn(),
                            exit = fadeOut(),
                            modifier = Modifier.align(Alignment.TopEnd).padding(end = 10.dp, top = 6.dp)
                        ) {
                            Text(
                                text = visibleReaction.orEmpty(),
                                fontSize = 36.sp
                            )
                        }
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

                    Spacer(modifier = Modifier.height(10.dp))

                    // Spark Prompt icebreaker card (1-tap shuffle)
                    GlassCard(
                        onClick = onShufflePrompt,
                        contentPadding = 12.dp,
                        modifier = Modifier.fillMaxWidth().testTag("call_spark_prompt_card")
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = g.accentViolet, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(s.sparkPromptLabel, style = MaterialTheme.typography.labelSmall, color = g.accentViolet)
                                Text(currentPrompt, style = MaterialTheme.typography.bodyMedium, color = g.textPrimary)
                            }
                            Text(s.nextPrompt, style = MaterialTheme.typography.labelSmall, color = g.accentBlue)
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Echo Reactions bar (transient — never saved!)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        listOf("👍", "😂", "❤️", "👋").forEach { emoji ->
                            GlassPill(
                                text = emoji,
                                onClick = { onSendReaction(emoji) },
                                modifier = Modifier.testTag("reaction_$emoji")
                            )
                        }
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
                        text = s.nextVoice,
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
                            text = s.report,
                            icon = Icons.Rounded.Flag,
                            contentColor = g.warnAmber,
                            onClick = { showReportDialog = true },
                            modifier = Modifier.weight(1f),
                            testTag = "call_report_button"
                        )
                        GlassSecondaryButton(
                            text = s.block,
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
