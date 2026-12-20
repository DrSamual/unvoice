package com.example.unvoice.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ui.theme.LocalGlassPalette
import kotlin.math.PI
import kotlin.math.sin

@Composable
fun AuroraGlassBackground(
    modifier: Modifier = Modifier,
    animateOrbs: Boolean = true,
    content: @Composable BoxScope.() -> Unit
) {
    val g = LocalGlassPalette.current
    val transition = rememberInfiniteTransition(label = "aurora_orbs")
    val drift by if (animateOrbs) {
        transition.animateFloat(
            initialValue = 0f,
            targetValue = (2 * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 16000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "orb_drift"
        )
    } else {
        remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(g.bgTop, g.bgMid, g.bgBottom)
                )
            )
            .drawBehind {
                val w = size.width
                val h = size.height
                val dx = sin(drift) * w * 0.06f
                val dy = sin(drift + 1.2f) * h * 0.04f

                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(g.orbBlue, Color.Transparent),
                        center = Offset(w * 0.16f + dx, h * 0.16f - dy),
                        radius = w * 0.78f
                    ),
                    center = Offset(w * 0.16f + dx, h * 0.16f - dy),
                    radius = w * 0.78f
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(g.orbViolet, Color.Transparent),
                        center = Offset(w * 0.88f - dx, h * 0.34f + dy),
                        radius = w * 0.72f
                    ),
                    center = Offset(w * 0.88f - dx, h * 0.34f + dy),
                    radius = w * 0.72f
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(g.orbCyan, Color.Transparent),
                        center = Offset(w * 0.45f + dx * 0.7f, h * 0.86f - dy),
                        radius = w * 0.82f
                    ),
                    center = Offset(w * 0.45f + dx * 0.7f, h * 0.86f - dy),
                    radius = w * 0.82f
                )
            },
        content = content
    )
}

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(26.dp),
    elevated: Boolean = false,
    contentPadding: Dp = 20.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val g = LocalGlassPalette.current
    val fillTop = if (elevated) g.surfaceHigh else g.surfaceMid
    val fillBottom = if (elevated) g.surfaceMid else g.surfaceLow

    val clickableMod = if (onClick != null) {
        Modifier.clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = ripple(color = g.accentCyan.copy(alpha = 0.25f)),
            onClick = onClick
        )
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .then(
                if (elevated) Modifier.shadow(
                    elevation = if (g.isDark) 18.dp else 10.dp,
                    shape = shape,
                    ambientColor = if (g.isDark) g.accentBlue.copy(alpha = 0.22f) else Color(0x180F172A),
                    spotColor = if (g.isDark) g.accentViolet.copy(alpha = 0.25f) else Color(0x1A1D4ED8)
                ) else Modifier
            )
            .clip(shape)
            .background(
                Brush.linearGradient(
                    colors = listOf(fillTop, fillBottom),
                    start = Offset.Zero,
                    end = Offset(600f, 600f)
                )
            )
            .border(
                width = 1.dp,
                brush = Brush.verticalGradient(
                    colors = listOf(g.borderTop, g.borderBottom)
                ),
                shape = shape
            )
            .then(clickableMod)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(contentPadding),
            content = content
        )
    }
}

@Composable
fun GlassPill(
    text: String,
    modifier: Modifier = Modifier,
    dotColor: Color? = null,
    icon: ImageVector? = null,
    selected: Boolean = false,
    onClick: (() -> Unit)? = null
) {
    val g = LocalGlassPalette.current
    val bgBrush = if (selected) {
        Brush.horizontalGradient(
            listOf(
                g.accentBlue.copy(alpha = if (g.isDark) 0.45f else 0.22f),
                g.accentViolet.copy(alpha = if (g.isDark) 0.42f else 0.20f)
            )
        )
    } else {
        Brush.horizontalGradient(listOf(g.surfaceMid, g.surfaceLow))
    }
    val borderColor = if (selected) g.accentCyan.copy(alpha = 0.7f) else g.borderTop.copy(alpha = 0.65f)

    val clickMod = if (onClick != null) {
        Modifier
            .minimumInteractiveComponentSize()
            .clickable(onClick = onClick)
    } else {
        Modifier
    }

    Row(
        modifier = modifier
            .then(clickMod)
            .clip(CircleShape)
            .background(bgBrush)
            .border(1.dp, borderColor, CircleShape)
            .padding(horizontal = 14.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        if (dotColor != null) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            Spacer(modifier = Modifier.width(7.dp))
        }
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) g.accentCyan else g.textSecondary,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
            ),
            color = g.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun GlassPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    testTag: String = "primary_button",
    accentColors: List<Color>? = null
) {
    val g = LocalGlassPalette.current
    val gradientColors = accentColors ?: listOf(g.accentBlue, g.accentViolet)
    val shape = RoundedCornerShape(22.dp)

    Box(
        modifier = modifier
            .height(56.dp)
            .testTag(testTag)
            .shadow(
                elevation = if (enabled) 16.dp else 0.dp,
                shape = shape,
                ambientColor = gradientColors.first().copy(alpha = 0.4f),
                spotColor = gradientColors.last().copy(alpha = 0.4f)
            )
            .clip(shape)
            .background(
                if (enabled) Brush.horizontalGradient(gradientColors)
                else Brush.horizontalGradient(listOf(g.surfaceLow, g.surfaceLow))
            )
            .border(
                width = 1.dp,
                brush = Brush.verticalGradient(
                    listOf(
                        Color.White.copy(alpha = if (enabled) 0.45f else 0.12f),
                        Color.White.copy(alpha = if (enabled) 0.12f else 0.05f)
                    )
                ),
                shape = shape
            )
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 24.dp)
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (enabled) Color.White else g.textMuted,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge,
                color = if (enabled) Color.White else g.textMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun GlassSecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    testTag: String = "secondary_button",
    contentColor: Color? = null
) {
    val g = LocalGlassPalette.current
    val shape = RoundedCornerShape(20.dp)
    val tint = contentColor ?: g.textPrimary

    Box(
        modifier = modifier
            .height(52.dp)
            .testTag(testTag)
            .clip(shape)
            .background(Brush.verticalGradient(listOf(g.surfaceMid, g.surfaceLow)))
            .border(1.dp, Brush.verticalGradient(listOf(g.borderTop, g.borderBottom)), shape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 18.dp)
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge,
                color = tint,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun GlassCircleControl(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    active: Boolean = false,
    destructive: Boolean = false,
    size: Dp = 58.dp,
    testTag: String = "circle_control"
) {
    val g = LocalGlassPalette.current
    val bgBrush = when {
        destructive -> Brush.linearGradient(listOf(g.alertCoral, Color(0xFFE11D48)))
        active -> Brush.linearGradient(listOf(g.accentBlue, g.accentViolet))
        else -> Brush.verticalGradient(listOf(g.surfaceHigh, g.surfaceLow))
    }
    val iconTint = if (destructive || active) Color.White else g.textPrimary

    Box(
        modifier = modifier
            .size(size)
            .testTag(testTag)
            .clip(CircleShape)
            .background(bgBrush)
            .border(
                width = 1.dp,
                color = if (destructive || active) Color.White.copy(alpha = 0.4f) else g.borderTop,
                shape = CircleShape
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = iconTint,
            modifier = Modifier.size(24.dp)
        )
    }
}

@Composable
fun GlassTopBar(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    trailing: (@Composable () -> Unit)? = null
) {
    val g = LocalGlassPalette.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(
            onClick = onBack,
            modifier = Modifier
                .testTag("top_bar_back")
                .clip(CircleShape)
                .background(g.surfaceMid)
                .border(1.dp, g.borderTop.copy(alpha = 0.6f), CircleShape)
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = "Back",
                tint = g.textPrimary,
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = g.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = g.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (trailing != null) {
            trailing()
        }
    }
}

/**
 * Renders either a real audio-level reactive waveform (during an active WebRTC call)
 * or an idle gentle breathing line when no audio stream is active.
 */
@Composable
fun LiveAudioWaveform(
    level: Float,
    isActive: Boolean,
    modifier: Modifier = Modifier,
    barCount: Int = 24,
    idleAmbient: Boolean = false
) {
    val g = LocalGlassPalette.current
    val transition = rememberInfiniteTransition(label = "wave_phase")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (isActive) 900 else 2800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "phase"
    )

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val gap = 4.dp.toPx()
        val barWidth = ((w - gap * (barCount - 1)) / barCount).coerceAtLeast(3f)
        val clamped = level.coerceIn(0f, 1f)

        for (i in 0 until barCount) {
            val norm = i.toFloat() / (barCount - 1).coerceAtLeast(1)
            val centerWeight = sin(norm * PI).toFloat()
            val wave = 0.5f + 0.5f * sin(phase + i * 0.55f)
            val barFraction = when {
                isActive && clamped > 0.01f -> (0.12f + clamped * 0.85f * centerWeight * (0.45f + 0.55f * wave))
                isActive -> 0.08f + 0.04f * centerWeight
                idleAmbient -> 0.14f + 0.36f * centerWeight * wave
                else -> 0.08f
            }.coerceIn(0.06f, 0.96f)

            val barHeight = h * barFraction
            val x = i * (barWidth + gap)
            val y = (h - barHeight) / 2f

            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(g.accentCyan, g.accentBlue, g.accentViolet),
                    startY = y,
                    endY = y + barHeight
                ),
                topLeft = Offset(x, y),
                size = Size(barWidth, barHeight),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f),
                alpha = if (isActive || idleAmbient) 0.92f else 0.4f
            )
        }
    }
}

@Composable
fun RadarPulseRings(
    isActive: Boolean,
    modifier: Modifier = Modifier
) {
    val g = LocalGlassPalette.current
    val transition = rememberInfiniteTransition(label = "radar")
    val p1 by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(2400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "p1"
    )
    val p2 by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(2400, delayMillis = 800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "p2"
    )
    val p3 by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(2400, delayMillis = 1600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "p3"
    )

    Canvas(modifier = modifier) {
        if (!isActive) return@Canvas
        val maxR = size.minDimension / 2f
        listOf(p1, p2, p3).forEach { progress ->
            val radius = maxR * (0.30f + 0.70f * progress)
            val alpha = (1f - progress) * 0.55f
            drawCircle(
                color = g.accentCyan.copy(alpha = alpha),
                radius = radius,
                style = Stroke(width = 2.dp.toPx())
            )
            drawCircle(
                color = g.accentViolet.copy(alpha = alpha * 0.16f),
                radius = radius
            )
        }
    }
}

@Composable
fun PolicyModalDialog(
    title: String,
    body: String,
    onDismiss: () -> Unit
) {
    val g = LocalGlassPalette.current
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        GlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp)
                .widthIn(max = 540.dp),
            elevated = true,
            contentPadding = 22.dp
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = g.textPrimary,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("policy_dialog_close")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close",
                        tint = g.textSecondary
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(320.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Text(
                    text = body,
                    style = MaterialTheme.typography.bodyMedium,
                    color = g.textSecondary
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
            GlassPrimaryButton(
                text = "Close",
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth(),
                testTag = "policy_dialog_ok"
            )
        }
    }
}
