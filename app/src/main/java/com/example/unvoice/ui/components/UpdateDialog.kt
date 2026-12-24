package com.example.unvoice.ui.components

import androidx.compose.foundation.background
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
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.example.BuildConfig
import com.example.ui.theme.LocalGlassPalette
import com.example.unvoice.core.config.UnvoiceCopy
import com.example.unvoice.core.util.UpdateLinkHelper
import com.example.unvoice.core.util.UpdateLinkType
import com.example.unvoice.data.models.AppUpdateInfo

@Composable
fun UpdateDialog(
    update: AppUpdateInfo,
    isForce: Boolean,
    appLocale: String,
    onUpdateClick: (String) -> Unit,
    onOpenChannelClick: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val g = LocalGlassPalette.current
    val s = UnvoiceCopy.forLocale(appLocale)
    val linkType = UpdateLinkHelper.detectLinkType(update.updateUrl)

    val sourceBadge = when (linkType) {
        UpdateLinkType.TELEGRAM -> "Telegram"
        UpdateLinkType.DRIVE -> "Google Drive"
        UpdateLinkType.DIRECT -> "Direct Update"
    }
    val primaryActionLabel = when (linkType) {
        UpdateLinkType.TELEGRAM -> s.updateViaTelegram
        UpdateLinkType.DRIVE -> s.updateViaDrive
        UpdateLinkType.DIRECT -> s.updateDownload
    }
    val primaryIcon = when (linkType) {
        UpdateLinkType.TELEGRAM -> Icons.AutoMirrored.Rounded.Send
        UpdateLinkType.DRIVE -> Icons.Rounded.CloudDownload
        UpdateLinkType.DIRECT -> Icons.Rounded.SystemUpdate
    }
    val showSeparateChannel = update.telegramChannelUrl.isNotBlank() &&
        update.telegramChannelUrl.trim().trimEnd('/') != update.updateUrl.trim().trimEnd('/')

    AlertDialog(
        onDismissRequest = { if (!isForce) onDismiss() },
        properties = DialogProperties(
            dismissOnBackPress = !isForce,
            dismissOnClickOutside = !isForce
        ),
        containerColor = g.bgMid,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (isForce) g.alertCoral.copy(alpha = 0.14f) else g.accentBlue.copy(alpha = 0.14f))
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SystemUpdate,
                        contentDescription = null,
                        tint = if (isForce) g.alertCoral else g.accentBlue,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isForce) s.forceUpdateTitle else s.updateAvailableTitle,
                        style = MaterialTheme.typography.titleLarge,
                        color = g.textPrimary
                    )
                    Text(
                        text = sourceBadge,
                        style = MaterialTheme.typography.labelSmall,
                        color = g.accentBlue
                    )
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(g.surfaceHigh)
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    Text(
                        text = "v${BuildConfig.VERSION_NAME}",
                        style = MaterialTheme.typography.labelMedium,
                        color = g.textMuted
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = null,
                        tint = g.accentBlue,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "v${update.latestVersionName}",
                        style = MaterialTheme.typography.labelMedium,
                        color = g.safeGreen,
                        fontWeight = FontWeight.Bold
                    )
                }

                if (update.updateNotes.isNotBlank()) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = s.whatsNewLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = g.textMuted
                        )
                        Text(
                            text = update.updateNotes,
                            style = MaterialTheme.typography.bodyMedium,
                            color = g.textPrimary
                        )
                    }
                } else {
                    Text(
                        text = if (isForce) {
                            if (appLocale == "bn") "চালিয়ে যেতে নতুন ভার্সনটি ইনস্টল করুন।"
                            else "Please install the latest version to continue using Unvoice."
                        } else {
                            if (appLocale == "bn") "নতুন উন্নতি ও নিরাপত্তা আপডেট পাওয়া গেছে।"
                            else "A newer version with improvements is ready to download."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = g.textSecondary
                    )
                }

                Button(
                    onClick = { onUpdateClick(update.updateUrl) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isForce) g.alertCoral else g.accentBlue,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("update_primary_button")
                ) {
                    Icon(primaryIcon, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(primaryActionLabel, fontWeight = FontWeight.SemiBold)
                }

                if (showSeparateChannel) {
                    OutlinedButton(
                        onClick = { onOpenChannelClick(update.telegramChannelUrl) },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("update_channel_button")
                    ) {
                        Icon(
                            Icons.AutoMirrored.Rounded.Send,
                            contentDescription = null,
                            tint = g.accentBlue,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(s.openChannel, color = g.accentBlue)
                    }
                }
            }
        },
        confirmButton = {
            if (!isForce) {
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("update_later_button")
                ) {
                    Text(s.updateLater, color = g.textMuted)
                }
            }
        }
    )
}
