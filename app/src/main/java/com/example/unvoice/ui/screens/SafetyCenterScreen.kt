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
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.TipsAndUpdates
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalGlassPalette
import com.example.unvoice.ui.components.AuroraGlassBackground
import com.example.unvoice.ui.components.GlassCard
import com.example.unvoice.ui.components.GlassPrimaryButton
import com.example.unvoice.ui.components.GlassTopBar
import com.example.unvoice.ui.components.PolicyModalDialog

@Composable
fun SafetyCenterScreen(
    onBack: () -> Unit,
    onEmergencyDisconnect: () -> Unit
) {
    val g = LocalGlassPalette.current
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
                    .widthIn(max = 580.dp)
            ) {
                GlassTopBar(
                    title = "Safety Center",
                    subtitle = "Protection tools for all ages",
                    onBack = onBack
                )
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    GlassPrimaryButton(
                        text = "Emergency Disconnect",
                        icon = Icons.Rounded.CallEnd,
                        onClick = onEmergencyDisconnect,
                        accentColors = listOf(g.alertCoral, Color(0xFFE11D48)),
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "safety_emergency_disconnect"
                    )

                    SafetyActionCard(
                        icon = Icons.Rounded.Shield,
                        tint = g.alertCoral,
                        title = "Urgent Child-Safety Protocol",
                        subtitle = "Priority review & escalation steps",
                        onClick = { modal = "Child-Safety Protocol" to PolicyContent.CHILD_SAFETY_PROCEDURE },
                        testTag = "safety_child_card"
                    )
                    SafetyActionCard(
                        icon = Icons.Rounded.TipsAndUpdates,
                        tint = g.accentCyan,
                        title = "Safety Tips",
                        subtitle = "Protect your privacy during voice calls",
                        onClick = { modal = "Safety Tips" to PolicyContent.SAFETY_TIPS },
                        testTag = "safety_tips_card"
                    )
                    SafetyActionCard(
                        icon = Icons.Rounded.Gavel,
                        tint = g.accentViolet,
                        title = "Community Guidelines",
                        subtitle = "Rules for respectful conversations",
                        onClick = { modal = "Community Guidelines" to PolicyContent.COMMUNITY_GUIDELINES },
                        testTag = "safety_guidelines_card"
                    )
                    SafetyActionCard(
                        icon = Icons.Rounded.PrivacyTip,
                        tint = g.safeGreen,
                        title = "Privacy Policy",
                        subtitle = "How we protect your anonymous voice chats",
                        onClick = { modal = "Privacy Policy" to PolicyContent.PRIVACY_POLICY },
                        testTag = "safety_privacy_card"
                    )

                    GlassCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Flag, null, tint = g.warnAmber, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Icon(Icons.Rounded.Block, null, tint = g.alertCoral, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(10.dp))
                            Text("In-Call Controls", style = MaterialTheme.typography.titleMedium, color = g.textPrimary)
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            "During any active voice call, tap Report or Block right below Next Partner to immediately stop the conversation and submit context to moderation.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = g.textSecondary
                        )
                    }
                }
            }
        }
    }

    modal?.let { (t, b) ->
        PolicyModalDialog(title = t, body = b, onDismiss = { modal = null })
    }
}

@Composable
private fun SafetyActionCard(
    icon: ImageVector,
    tint: Color,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    testTag: String
) {
    val g = LocalGlassPalette.current
    GlassCard(
        onClick = onClick,
        contentPadding = 16.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = tint, modifier = Modifier.size(24.dp))
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = g.textPrimary)
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = g.textMuted)
            }
        }
    }
}
