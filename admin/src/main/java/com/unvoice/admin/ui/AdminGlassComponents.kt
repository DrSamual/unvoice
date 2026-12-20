package com.unvoice.admin.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.unvoice.admin.theme.AdminAmber
import com.unvoice.admin.theme.AdminBgBottom
import com.unvoice.admin.theme.AdminBgMid
import com.unvoice.admin.theme.AdminBgTop
import com.unvoice.admin.theme.AdminBorderBottom
import com.unvoice.admin.theme.AdminBorderTop
import com.unvoice.admin.theme.AdminCyan
import com.unvoice.admin.theme.AdminGlass
import com.unvoice.admin.theme.AdminGlassStrong
import com.unvoice.admin.theme.AdminIndigo
import com.unvoice.admin.theme.AdminText

@Composable
fun AdminGlassBackground(content: @Composable BoxScope.() -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(AdminBgTop, AdminBgMid, AdminBgBottom)))
            .drawBehind {
                drawCircle(
                    brush = Brush.radialGradient(listOf(AdminIndigo.copy(alpha = 0.14f), Color.Transparent)),
                    center = Offset(size.width * 0.15f, size.height * 0.12f),
                    radius = size.width * 0.72f
                )
                drawCircle(
                    brush = Brush.radialGradient(listOf(AdminCyan.copy(alpha = 0.12f), Color.Transparent)),
                    center = Offset(size.width * 0.88f, size.height * 0.45f),
                    radius = size.width * 0.65f
                )
                drawCircle(
                    brush = Brush.radialGradient(listOf(AdminAmber.copy(alpha = 0.08f), Color.Transparent)),
                    center = Offset(size.width * 0.4f, size.height * 0.9f),
                    radius = size.width * 0.68f
                )
            },
        content = content
    )
}

@Composable
fun AdminGlassCard(
    modifier: Modifier = Modifier,
    padding: Dp = 16.dp,
    strong: Boolean = false,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(22.dp)
    Box(
        modifier = modifier
            .clip(shape)
            .background(
                Brush.linearGradient(
                    listOf(if (strong) AdminGlassStrong else AdminGlass, AdminGlass.copy(alpha = 0.06f))
                )
            )
            .border(1.dp, Brush.verticalGradient(listOf(AdminBorderTop, AdminBorderBottom)), shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(padding), content = content)
    }
}

@Composable
fun AdminActionButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    colors: List<Color> = listOf(AdminIndigo, AdminCyan),
    testTag: String = "admin_button"
) {
    val shape = RoundedCornerShape(18.dp)
    Box(
        modifier = modifier
            .height(50.dp)
            .testTag(testTag)
            .clip(shape)
            .background(
                if (enabled) Brush.horizontalGradient(colors)
                else Brush.horizontalGradient(listOf(AdminGlass, AdminGlass))
            )
            .border(1.dp, Color.White.copy(alpha = if (enabled) 0.35f else 0.1f), shape)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            color = if (enabled) Color.White else AdminText.copy(alpha = 0.45f)
        )
    }
}

@Composable
fun AdminStatusBadge(label: String, color: Color) {
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(color.copy(alpha = 0.18f))
            .border(1.dp, color.copy(alpha = 0.55f), CircleShape)
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(color))
        Spacer(modifier = Modifier.width(6.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = color)
    }
}
