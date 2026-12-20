package com.example.unvoice.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.ui.theme.LocalGlassPalette
import com.example.ui.theme.ThemeMode
import com.example.unvoice.core.config.AppConfig
import com.example.unvoice.ui.UnvoiceUiState
import com.example.unvoice.ui.components.AuroraGlassBackground
import com.example.unvoice.ui.components.GlassCard
import com.example.unvoice.ui.components.GlassPill
import com.example.unvoice.ui.components.GlassSecondaryButton
import com.example.unvoice.ui.components.GlassTopBar

@Composable
fun SettingsScreen(
    uiState: UnvoiceUiState,
    onBack: () -> Unit,
    onOpenPreferences: () -> Unit,
    onThemeChange: (ThemeMode) -> Unit,
    onAudioOutputChange: (AppConfig.AudioOutputMode) -> Unit,
    onDeleteLocalData: () -> Unit
) {
    val g = LocalGlassPalette.current
    val context = LocalContext.current

    var showDeleteConfirm by remember { mutableStateOf(false) }
    var micGranted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        )
    }

    val micLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        micGranted = it
    }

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
            ) {
                GlassTopBar(
                    title = "Settings",
                    subtitle = "Version ${AppConfig.APP_VERSION}",
                    onBack = onBack
                )

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Appearance
                    GlassCard(elevated = true) {
                        Text("Appearance", style = MaterialTheme.typography.titleLarge, color = g.textPrimary)
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ThemeMode.entries.forEach { mode ->
                                GlassPill(
                                    text = mode.label,
                                    selected = uiState.themeMode == mode,
                                    onClick = { onThemeChange(mode) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("theme_${mode.name.lowercase()}")
                                )
                            }
                        }
                    }

                    // Audio & Mic
                    GlassCard {
                        Text("Audio & Microphone", style = MaterialTheme.typography.titleLarge, color = g.textPrimary)
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            AppConfig.AudioOutputMode.entries.forEach { mode ->
                                GlassPill(
                                    text = mode.label,
                                    selected = uiState.audioOutput == mode,
                                    onClick = { onAudioOutputChange(mode) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("audio_${mode.name.lowercase()}")
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        GlassSecondaryButton(
                            text = if (micGranted) "Microphone Permission Granted" else "Allow Microphone Access",
                            icon = Icons.Rounded.Mic,
                            contentColor = if (micGranted) g.safeGreen else g.accentBlue,
                            onClick = { micLauncher.launch(Manifest.permission.RECORD_AUDIO) },
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "settings_mic_permission_button"
                        )
                    }

                    // Matching preferences shortcut
                    GlassCard {
                        Text("Conversations", style = MaterialTheme.typography.titleLarge, color = g.textPrimary)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            "Customize optional language and interest topics.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = g.textMuted
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        GlassSecondaryButton(
                            text = "Matching Preferences",
                            icon = Icons.Rounded.Tune,
                            onClick = onOpenPreferences,
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "settings_preferences_button"
                        )
                    }

                    // Privacy & Support (no server/technical IDs shown)
                    GlassCard {
                        Text("Data & Support", style = MaterialTheme.typography.titleLarge, color = g.textPrimary)
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            "Your conversations are private and never recorded. Contact: ${AppConfig.CONTACT_SUPPORT_EMAIL}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = g.textMuted
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        GlassSecondaryButton(
                            text = "Delete Local Session Data",
                            icon = Icons.Rounded.DeleteForever,
                            contentColor = g.alertCoral,
                            onClick = { showDeleteConfirm = true },
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "settings_delete_data_button"
                        )
                    }
                    Spacer(modifier = Modifier.height(20.dp))
                }
            }
        }
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete local session data?") },
            text = { Text("This clears your anonymous session and preferences from this device.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirm = false
                        onDeleteLocalData()
                    },
                    modifier = Modifier.testTag("confirm_delete_data_button")
                ) {
                    Text("Delete", color = g.alertCoral)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel") }
            }
        )
    }
}
