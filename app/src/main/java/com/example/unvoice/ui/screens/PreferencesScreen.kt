package com.example.unvoice.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalGlassPalette
import com.example.unvoice.core.config.AppConfig
import com.example.unvoice.ui.UnvoiceUiState
import com.example.unvoice.ui.components.AuroraGlassBackground
import com.example.unvoice.ui.components.GlassCard
import com.example.unvoice.ui.components.GlassPill
import com.example.unvoice.ui.components.GlassPrimaryButton
import com.example.unvoice.ui.components.GlassTopBar

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PreferencesScreen(
    uiState: UnvoiceUiState,
    onBack: () -> Unit,
    onSave: (language: String, interests: Set<String>, mode: AppConfig.MatchingMode) -> Unit
) {
    val g = LocalGlassPalette.current
    var selectedLang by remember(uiState.language) { mutableStateOf(uiState.language) }
    var selectedInterests by remember(uiState.interests) { mutableStateOf(uiState.interests) }
    var selectedMode by remember(uiState.matchingMode) { mutableStateOf(uiState.matchingMode) }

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
                    title = "Preferences",
                    subtitle = "All preferences are optional",
                    onBack = onBack
                )

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    GlassCard(elevated = true) {
                        Text("Matching Mode", style = MaterialTheme.typography.titleLarge, color = g.textPrimary)
                        Spacer(modifier = Modifier.height(10.dp))
                        AppConfig.MatchingMode.entries.forEach { mode ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp)
                            ) {
                                RadioButton(
                                    selected = selectedMode == mode,
                                    onClick = { selectedMode = mode },
                                    colors = RadioButtonDefaults.colors(
                                        selectedColor = g.accentCyan,
                                        unselectedColor = g.textMuted
                                    ),
                                    modifier = Modifier.testTag("mode_${mode.apiValue}")
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(mode.label, style = MaterialTheme.typography.titleMedium, color = g.textPrimary)
                                    Text(mode.subtitle, style = MaterialTheme.typography.bodyMedium, color = g.textMuted)
                                }
                            }
                        }
                    }

                    GlassCard {
                        Text("Preferred Language", style = MaterialTheme.typography.titleLarge, color = g.textPrimary)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            "Never shared publicly—used only to guide matching.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = g.textMuted
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            AppConfig.SUPPORTED_LANGUAGES.forEach { lang ->
                                GlassPill(
                                    text = lang,
                                    selected = selectedLang == lang,
                                    onClick = { selectedLang = lang },
                                    modifier = Modifier.testTag("lang_${lang.lowercase().replace(" ", "_")}")
                                )
                            }
                        }
                    }

                    GlassCard {
                        Text("Interests", style = MaterialTheme.typography.titleLarge, color = g.textPrimary)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            "Pick topics you enjoy chatting about (optional).",
                            style = MaterialTheme.typography.bodyMedium,
                            color = g.textMuted
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            AppConfig.SUPPORTED_INTERESTS.forEach { topic ->
                                val isSelected = topic in selectedInterests
                                GlassPill(
                                    text = topic,
                                    selected = isSelected,
                                    onClick = {
                                        selectedInterests = if (isSelected) selectedInterests - topic
                                        else selectedInterests + topic
                                    },
                                    modifier = Modifier.testTag("interest_${topic.lowercase().replace(" ", "_")}")
                                )
                            }
                        }
                    }
                }

                Box(modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp)) {
                    GlassPrimaryButton(
                        text = "Save Preferences",
                        onClick = {
                            onSave(selectedLang, selectedInterests, selectedMode)
                            onBack()
                        },
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "preferences_save_button"
                    )
                }
            }
        }
    }
}
