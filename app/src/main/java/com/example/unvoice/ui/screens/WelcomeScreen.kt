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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Shield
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.LocalGlassPalette
import com.example.unvoice.ui.components.AuroraGlassBackground
import com.example.unvoice.ui.components.GlassCard
import com.example.unvoice.ui.components.GlassPill
import com.example.unvoice.ui.components.GlassPrimaryButton
import com.example.unvoice.ui.components.PolicyModalDialog

@Composable
fun WelcomeScreen(
    onGetStarted: () -> Unit
) {
    val g = LocalGlassPalette.current
    var activeModal by remember { mutableStateOf<Pair<String, String>?>(null) }

    AuroraGlassBackground {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding(),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 560.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // Top brand pill
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_unvoice_logo),
                        contentDescription = "Unvoice emblem",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .border(1.dp, g.borderTop, RoundedCornerShape(10.dp))
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Unvoice",
                        style = MaterialTheme.typography.titleLarge,
                        color = g.textPrimary
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    GlassPill(
                        text = "All Ages",
                        dotColor = g.safeGreen
                    )
                }

                Spacer(modifier = Modifier.height(22.dp))

                // Hero glass artwork card
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(30.dp),
                    elevated = true,
                    contentPadding = 10.dp
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_welcome_hero),
                        contentDescription = "Two glowing voice orbs connected worldwide",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(210.dp)
                            .clip(RoundedCornerShape(22.dp))
                    )
                }

                Spacer(modifier = Modifier.height(26.dp))

                Text(
                    text = "Meet the World\nThrough Voice",
                    style = MaterialTheme.typography.displayMedium,
                    color = g.textPrimary,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Connect with someone new. Share a conversation. Stay anonymous.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = g.textSecondary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 8.dp)
                )

                Spacer(modifier = Modifier.height(20.dp))

                // Trust highlights strip
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally)
                ) {
                    GlassPill(text = "No Profile", icon = Icons.Rounded.Shield)
                    GlassPill(text = "Worldwide", icon = Icons.Rounded.Public)
                    GlassPill(text = "Live Audio", icon = Icons.Rounded.GraphicEq)
                }

                Spacer(modifier = Modifier.height(28.dp))

                GlassPrimaryButton(
                    text = "Get Started",
                    onClick = onGetStarted,
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "welcome_get_started_button"
                )

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = { activeModal = "Privacy Policy" to PolicyContent.PRIVACY_POLICY },
                        modifier = Modifier.testTag("welcome_privacy_button")
                    ) {
                        Text("Privacy Policy", color = g.textSecondary)
                    }
                    Text("•", color = g.textMuted)
                    TextButton(
                        onClick = { activeModal = "Community Guidelines" to PolicyContent.COMMUNITY_GUIDELINES },
                        modifier = Modifier.testTag("welcome_guidelines_button")
                    ) {
                        Text("Community Guidelines", color = g.textSecondary)
                    }
                }
            }
        }
    }

    activeModal?.let { (title, body) ->
        PolicyModalDialog(title = title, body = body, onDismiss = { activeModal = null })
    }
}
