package com.example.unvoice.ui.screens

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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalGlassPalette
import com.example.unvoice.core.config.UnvoiceCopy
import com.example.unvoice.data.models.MatchingState
import com.example.unvoice.ui.UnvoiceUiState
import com.example.unvoice.ui.components.AuroraGlassBackground
import com.example.unvoice.ui.components.GlassCard
import com.example.unvoice.ui.components.GlassPill
import com.example.unvoice.ui.components.GlassPrimaryButton
import com.example.unvoice.ui.components.GlassSecondaryButton
import com.example.unvoice.ui.components.RadarPulseRings

@Composable
fun SearchingScreen(
    uiState: UnvoiceUiState,
    onCancel: () -> Unit,
    onRetry: () -> Unit
) {
    val g = LocalGlassPalette.current
    val c = UnvoiceCopy.forLocale(uiState.appLocale)
    val state = uiState.matchingState
    val isSearching = state is MatchingState.Searching

    AuroraGlassBackground {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(horizontal = 24.dp, vertical = 20.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 520.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                GlassPill(
                    text = "${uiState.matchingMode.label} • ${uiState.language}",
                    dotColor = if (isSearching) g.accentCyan else g.warnAmber
                )

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.size(260.dp)
                    ) {
                        RadarPulseRings(
                            isActive = isSearching,
                            modifier = Modifier.fillMaxSize()
                        )
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(96.dp)
                                .shadow(
                                    elevation = 16.dp,
                                    shape = CircleShape,
                                    ambientColor = g.accentBlue.copy(alpha = 0.25f),
                                    spotColor = g.accentViolet.copy(alpha = 0.28f)
                                )
                                .clip(CircleShape)
                                .background(Brush.linearGradient(listOf(g.accentBlue, g.accentViolet)))
                                .border(2.5.dp, Color.White.copy(alpha = 0.9f), CircleShape)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.GraphicEq,
                                contentDescription = "Searching for voice partner",
                                tint = Color.White,
                                modifier = Modifier.size(44.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(20.dp))

                    when (state) {
                        is MatchingState.Searching -> {
                            Text(
                                text = c.searchingTitle,
                                style = MaterialTheme.typography.headlineLarge,
                                color = g.textPrimary,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = state.statusText,
                                style = MaterialTheme.typography.bodyLarge,
                                color = g.textSecondary,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = formatMmSs(state.elapsedSeconds),
                                style = MaterialTheme.typography.labelSmall,
                                color = g.accentBlue
                            )
                        }
                        is MatchingState.TimedOut -> {
                            Icon(Icons.Rounded.ErrorOutline, null, tint = g.warnAmber, modifier = Modifier.size(34.dp))
                            Spacer(modifier = Modifier.height(8.dp))
                            Text("Still Looking", style = MaterialTheme.typography.headlineMedium, color = g.textPrimary)
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = state.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = g.textSecondary,
                                textAlign = TextAlign.Center
                            )
                        }
                        is MatchingState.Error -> {
                            GlassCard(elevated = true) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.ErrorOutline, null, tint = g.alertCoral, modifier = Modifier.size(22.dp))
                                    Spacer(modifier = Modifier.size(10.dp))
                                    Text("Temporarily Unavailable", style = MaterialTheme.typography.titleLarge, color = g.textPrimary)
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = state.message,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = g.textSecondary
                                )
                            }
                        }
                        else -> {
                            Text(
                                text = "Ready to connect",
                                style = MaterialTheme.typography.headlineMedium,
                                color = g.textPrimary
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (state is MatchingState.TimedOut || state is MatchingState.Error) {
                        GlassPrimaryButton(
                            text = "Try Again",
                            icon = Icons.Rounded.Refresh,
                            onClick = onRetry,
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "matching_retry_button"
                        )
                    }
                    GlassSecondaryButton(
                        text = c.cancel,
                        icon = Icons.Rounded.Close,
                        onClick = onCancel,
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "matching_cancel_button"
                    )
                }
            }
        }
    }
}

private fun formatMmSs(totalSeconds: Int): String {
    val m = totalSeconds / 60
    val s = totalSeconds % 60
    return "%02d:%02d".format(m, s)
}
