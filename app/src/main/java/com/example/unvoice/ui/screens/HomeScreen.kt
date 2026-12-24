package com.example.unvoice.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.ThumbDown
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.LocalGlassPalette
import com.example.unvoice.core.config.UnvoiceCopy
import com.example.unvoice.ui.UnvoiceUiState
import com.example.unvoice.ui.components.AuroraGlassBackground
import com.example.unvoice.ui.components.GlassCard
import com.example.unvoice.ui.components.GlassPill
import com.example.unvoice.ui.components.LiveAudioWaveform
import com.example.unvoice.ui.components.PolicyModalDialog

@Composable
fun HomeScreen(
    uiState: UnvoiceUiState,
    onStartTalking: () -> Unit,
    onOpenPreferences: () -> Unit,
    onOpenSafety: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenTelegram: () -> Unit = {},
    onVibeCheck: (Int) -> Unit = {},
    onDismissVibeCheck: () -> Unit = {}
) {
    val g = LocalGlassPalette.current
    val s = UnvoiceCopy.forLocale(uiState.appLocale)
    var showAbout by remember { mutableStateOf(false) }

    val pulse = rememberInfiniteTransition(label = "start_orb_pulse")
    val orbScale by pulse.animateFloat(
        initialValue = 1f,
        targetValue = 1.04f,
        animationSpec = infiniteRepeatable(
            animation = tween(2100, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "orb_scale"
    )

    AuroraGlassBackground {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding(),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 580.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Clean top header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_unvoice_logo),
                        contentDescription = "Unvoice Logo",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .border(1.dp, g.borderBottom, RoundedCornerShape(14.dp))
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Unvoice",
                            style = MaterialTheme.typography.titleLarge,
                            color = g.textPrimary
                        )
                        Text(
                            text = uiState.sessionAlias ?: "Anonymous Voice",
                            style = MaterialTheme.typography.labelMedium,
                            color = g.textMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(
                        onClick = onOpenSafety,
                        modifier = Modifier
                            .testTag("home_safety_button")
                            .clip(CircleShape)
                            .background(g.surfaceHigh)
                            .border(1.dp, g.borderBottom, CircleShape)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Shield,
                            contentDescription = "Safety Center",
                            tint = g.accentCyan,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier
                            .testTag("home_settings_button")
                            .clip(CircleShape)
                            .background(g.surfaceHigh)
                            .border(1.dp, g.borderBottom, CircleShape)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = "Settings",
                            tint = g.textPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                // Clean privacy trust strip (no server/technical info!)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    GlassPill(
                        text = s.privateTag,
                        dotColor = g.safeGreen
                    )
                    GlassPill(
                        text = s.encryptedTag,
                        icon = Icons.Rounded.Lock
                    )
                }

                // Live Pulse Notice published from Admin Vault (hidden when inactive)
                uiState.noticeMessage?.takeIf { it.isNotBlank() }?.let { msg ->
                    Spacer(modifier = Modifier.height(12.dp))
                    GlassCard(
                        contentPadding = 12.dp,
                        elevated = true,
                        modifier = Modifier.fillMaxWidth().testTag("home_notice_banner")
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.Campaign,
                                contentDescription = s.noticeBadge,
                                tint = g.accentBlue,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(s.noticeBadge, style = MaterialTheme.typography.labelSmall, color = g.accentBlue)
                                Text(msg, style = MaterialTheme.typography.bodyMedium, color = g.textPrimary)
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(22.dp))

                uiState.activeUsersCount?.let { count ->
                    GlassPill(
                        text = s.voicesLive(count),
                        dotColor = g.safeGreen,
                        modifier = Modifier.testTag("home_active_users_pill")
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                } ?: Spacer(modifier = Modifier.height(14.dp))

                // Refined floating glass START TALKING orb
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(256.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(242.dp)
                            .scale(orbScale)
                            .clip(CircleShape)
                            .background(
                                Brush.radialGradient(
                                    listOf(
                                        g.accentBlue.copy(alpha = 0.20f),
                                        g.accentViolet.copy(alpha = 0.10f),
                                        Color.Transparent
                                    )
                                )
                            )
                            .border(
                                1.dp,
                                Brush.verticalGradient(listOf(g.borderTop, g.borderBottom)),
                                CircleShape
                            )
                    )
                    Box(
                        modifier = Modifier
                            .size(186.dp)
                            .testTag("start_talking_button")
                            .shadow(
                                elevation = 24.dp,
                                shape = CircleShape,
                                ambientColor = g.accentBlue.copy(alpha = 0.35f),
                                spotColor = g.accentViolet.copy(alpha = 0.42f)
                            )
                            .clip(CircleShape)
                            .background(
                                Brush.linearGradient(
                                    listOf(g.accentBlue, g.accentViolet)
                                )
                            )
                            .border(
                                width = 1.5.dp,
                                brush = Brush.verticalGradient(
                                    listOf(Color.White.copy(alpha = 0.65f), Color.White.copy(alpha = 0.15f))
                                ),
                                shape = CircleShape
                            )
                            .clickable(onClick = onStartTalking),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = Icons.Rounded.Mic,
                                contentDescription = "Start Talking",
                                tint = Color.White,
                                modifier = Modifier.size(44.dp)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = s.connectPrimary,
                                style = MaterialTheme.typography.titleLarge,
                                color = Color.White
                            )
                            Text(
                                text = s.connectSecondary,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.92f)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                LiveAudioWaveform(
                    level = 0.35f,
                    isActive = false,
                    idleAmbient = true,
                    barCount = 26,
                    modifier = Modifier
                        .fillMaxWidth(0.72f)
                        .height(34.dp)
                )

                Spacer(modifier = Modifier.height(30.dp))

                // Quick preference glass card
                GlassCard(
                    onClick = onOpenPreferences,
                    elevated = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("home_preferences_card")
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = null,
                            tint = g.accentBlue,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = s.matchTuneTitle,
                                style = MaterialTheme.typography.titleMedium,
                                color = g.textPrimary
                            )
                            Text(
                                text = uiState.matchingMode.label,
                                style = MaterialTheme.typography.bodyMedium,
                                color = g.textMuted
                            )
                        }
                        GlassPill(text = s.edit)
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        GlassPill(
                            text = uiState.language,
                            icon = Icons.Rounded.Language
                        )
                        GlassPill(
                            text = if (uiState.interests.isEmpty()) s.allTopics
                            else "${uiState.interests.size} Interests",
                            icon = Icons.Rounded.AutoAwesome
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    GlassCard(
                        onClick = onOpenSafety,
                        contentPadding = 16.dp,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("home_safety_card")
                    ) {
                        Icon(Icons.Rounded.Shield, null, tint = g.safeGreen, modifier = Modifier.size(22.dp))
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(s.shieldHub, style = MaterialTheme.typography.titleMedium, color = g.textPrimary)
                        Text(s.shieldSub, style = MaterialTheme.typography.bodyMedium, color = g.textMuted)
                    }
                    GlassCard(
                        onClick = { showAbout = true },
                        contentPadding = 16.dp,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("home_about_card")
                    ) {
                        Icon(Icons.Rounded.Info, null, tint = g.accentViolet, modifier = Modifier.size(22.dp))
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(s.whisperAbout, style = MaterialTheme.typography.titleMedium, color = g.textPrimary)
                        Text(s.whisperSub, style = MaterialTheme.typography.bodyMedium, color = g.textMuted)
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                GlassCard(
                    onClick = onOpenTelegram,
                    contentPadding = 14.dp,
                    elevated = false,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("home_telegram_card")
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Send,
                            contentDescription = s.telegramChannelTitle,
                            tint = g.accentBlue,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(s.telegramChannelTitle, style = MaterialTheme.typography.titleMedium, color = g.textPrimary)
                            Text(s.telegramChannelSub, style = MaterialTheme.typography.bodyMedium, color = g.textMuted)
                        }
                        GlassPill(text = s.openChannel)
                    }
                }
                Spacer(modifier = Modifier.height(20.dp))
            }
        }
    }

    if (uiState.pendingFeedbackRoomId != null) {
        AlertDialog(
            onDismissRequest = onDismissVibeCheck,
            title = { Text(s.vibeCheckTitle) },
            text = {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                    Text(s.vibeCheckSubtitle, style = MaterialTheme.typography.bodyMedium, color = g.textMuted)
                    Spacer(modifier = Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Button(
                            onClick = { onVibeCheck(1) },
                            colors = ButtonDefaults.buttonColors(containerColor = g.safeGreen),
                            modifier = Modifier.weight(1f).testTag("vibe_like_button")
                        ) {
                            Icon(Icons.Rounded.ThumbUp, contentDescription = "Great call", modifier = Modifier.size(18.dp))
                        }
                        Button(
                            onClick = { onVibeCheck(-1) },
                            colors = ButtonDefaults.buttonColors(containerColor = g.alertCoral),
                            modifier = Modifier.weight(1f).testTag("vibe_dislike_button")
                        ) {
                            Icon(Icons.Rounded.ThumbDown, contentDescription = "Poor call", modifier = Modifier.size(18.dp))
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = onDismissVibeCheck) { Text(s.skip) }
            }
        )
    }

    if (showAbout) {
        PolicyModalDialog(
            title = "WhisperLine • Unvoice",
            body = "Unvoice — Your Voice. A New Connection.\n\nA safe, welcoming, worldwide anonymous voice platform designed for all ages.\n\n• No phone number, email, or social profile required.\n• Conversations are encrypted and never recorded.\n• Auto-Guard, Report, Block, and Shield Hub protect every voice.",
            onDismiss = { showAbout = false }
        )
    }
}
