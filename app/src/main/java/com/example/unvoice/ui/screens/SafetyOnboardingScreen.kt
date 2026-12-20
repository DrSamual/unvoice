package com.example.unvoice.ui.screens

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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FamilyRestroom
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MicNone
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalGlassPalette
import com.example.unvoice.ui.components.AuroraGlassBackground
import com.example.unvoice.ui.components.GlassCard
import com.example.unvoice.ui.components.GlassPrimaryButton
import com.example.unvoice.ui.components.GlassTopBar
import com.example.unvoice.ui.components.PolicyModalDialog

/**
 * All-ages safety onboarding replacing any 18+ lock.
 * Establishes community guidelines, privacy notice, and microphone disclosure
 * without collecting personal identity documents.
 */
@Composable
fun SafetyOnboardingScreen(
    onBack: () -> Unit,
    onContinue: () -> Unit
) {
    val g = LocalGlassPalette.current
    var guidelinesAccepted by remember { mutableStateOf(false) }
    var privacyAccepted by remember { mutableStateOf(false) }
    var modal by remember { mutableStateOf<Pair<String, String>?>(null) }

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
                    .widthIn(max = 560.dp)
            ) {
                GlassTopBar(
                    title = "Safety Pledge",
                    subtitle = "Open for all ages • Respect first",
                    onBack = onBack
                )

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    GlassCard(elevated = true) {
                        SafetyPoint(
                            icon = Icons.Rounded.FamilyRestroom,
                            title = "Welcome to All Ages",
                            desc = "Keep every conversation kind, friendly, and appropriate. Parents and guardians are encouraged to guide younger users."
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        SafetyPoint(
                            icon = Icons.Rounded.Lock,
                            title = "Zero Personal Identity",
                            desc = "We never ask for phone numbers, emails, photos, GPS location, or ID documents. Never share personal details in a call."
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        SafetyPoint(
                            icon = Icons.Rounded.MicNone,
                            title = "No Call Recording",
                            desc = "Live voice calls are encrypted and never recorded. Your microphone stays active only during an ongoing call."
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        SafetyPoint(
                            icon = Icons.Rounded.Shield,
                            title = "Instant Report & Block",
                            desc = "Leave any call in one tap. Reports marked as child-safety concerns go straight to top priority in moderation review."
                        )
                    }

                    GlassCard(contentPadding = 12.dp) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Checkbox(
                                checked = guidelinesAccepted,
                                onCheckedChange = { guidelinesAccepted = it },
                                colors = CheckboxDefaults.colors(
                                    checkedColor = g.accentBlue,
                                    uncheckedColor = g.textMuted
                                ),
                                modifier = Modifier.testTag("safety_guidelines_checkbox")
                            )
                            Text(
                                text = "I agree to follow the Community Guidelines",
                                style = MaterialTheme.typography.bodyMedium,
                                color = g.textPrimary,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(
                                onClick = { modal = "Community Guidelines" to PolicyContent.COMMUNITY_GUIDELINES }
                            ) {
                                Text("Read", color = g.accentCyan)
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Checkbox(
                                checked = privacyAccepted,
                                onCheckedChange = { privacyAccepted = it },
                                colors = CheckboxDefaults.colors(
                                    checkedColor = g.accentBlue,
                                    uncheckedColor = g.textMuted
                                ),
                                modifier = Modifier.testTag("safety_privacy_checkbox")
                            )
                            Text(
                                text = "I understand the Privacy Notice",
                                style = MaterialTheme.typography.bodyMedium,
                                color = g.textPrimary,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(
                                onClick = { modal = "Privacy Policy" to PolicyContent.PRIVACY_POLICY }
                            ) {
                                Text("Read", color = g.accentCyan)
                            }
                        }
                    }

                    Text(
                        text = "Your voice conversations are encrypted in transit and never saved or recorded.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = g.textMuted,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                }

                Box(modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp)) {
                    GlassPrimaryButton(
                        text = "Agree & Enter Unvoice",
                        onClick = onContinue,
                        enabled = guidelinesAccepted && privacyAccepted,
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "safety_continue_button"
                    )
                }
            }
        }
    }

    modal?.let { (t, b) ->
        PolicyModalDialog(title = t, body = b, onDismiss = { modal = null })
    }
}

@Composable
private fun SafetyPoint(
    icon: ImageVector,
    title: String,
    desc: String
) {
    val g = LocalGlassPalette.current
    Row(verticalAlignment = Alignment.Top) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = g.accentCyan,
            modifier = Modifier
                .padding(top = 2.dp)
                .size(22.dp)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = g.textPrimary
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = desc,
                style = MaterialTheme.typography.bodyMedium,
                color = g.textSecondary
            )
        }
    }
}
