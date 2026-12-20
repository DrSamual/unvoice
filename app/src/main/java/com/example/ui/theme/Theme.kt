package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

enum class ThemeMode(val label: String) {
    LIGHT("Light"),
    DARK("Dark"),
    SYSTEM("System")
}

@Immutable
data class GlassPalette(
    val isDark: Boolean,
    val bgTop: Color,
    val bgMid: Color,
    val bgBottom: Color,
    val orbBlue: Color,
    val orbViolet: Color,
    val orbCyan: Color,
    val surfaceLow: Color,
    val surfaceMid: Color,
    val surfaceHigh: Color,
    val borderTop: Color,
    val borderBottom: Color,
    val accentBlue: Color,
    val accentViolet: Color,
    val accentCyan: Color,
    val safeGreen: Color,
    val warnAmber: Color,
    val alertCoral: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color
)

private val LightGlassPalette = GlassPalette(
    isDark = false,
    bgTop = FrostCanvasTop,
    bgMid = FrostCanvasMid,
    bgBottom = FrostCanvasBottom,
    orbBlue = Color(0x241D4ED8),
    orbViolet = Color(0x1C4338CA),
    orbCyan = Color(0x1F0F766E),
    surfaceLow = Color(0xA6FFFFFF),
    surfaceMid = Color(0xCCFFFFFF),
    surfaceHigh = Color(0xECFFFFFF),
    borderTop = Color(0xF5FFFFFF),
    borderBottom = Color(0x29334155),
    accentBlue = LightAccentBlue,
    accentViolet = LightAccentIndigo,
    accentCyan = LightAccentTeal,
    safeGreen = LightSafeGreen,
    warnAmber = LightWarnAmber,
    alertCoral = LightAlertCoral,
    textPrimary = FrostInk,
    textSecondary = FrostSubInk,
    textMuted = FrostMuted
)

private val DarkGlassPalette = GlassPalette(
    isDark = true,
    bgTop = MidnightVoid,
    bgMid = IndigoDepth,
    bgBottom = AbyssBlue,
    orbBlue = Color(0x383B82F6),
    orbViolet = Color(0x306366F1),
    orbCyan = Color(0x280D9488),
    surfaceLow = Color(0x14FFFFFF),
    surfaceMid = Color(0x1FFFFFFF),
    surfaceHigh = Color(0x2BFFFFFF),
    borderTop = Color(0x38FFFFFF),
    borderBottom = Color(0x14FFFFFF),
    accentBlue = ElectricBlue,
    accentViolet = LuminousViolet,
    accentCyan = SoftCyan,
    safeGreen = EmeraldSafe,
    warnAmber = AmberWarn,
    alertCoral = CoralAlert,
    textPrimary = IceWhite,
    textSecondary = MistText,
    textMuted = SlateMuted
)

val LocalGlassPalette = staticCompositionLocalOf { LightGlassPalette }

private val UnvoiceLightScheme = lightColorScheme(
    primary = LightAccentBlue,
    onPrimary = Color.White,
    secondary = LightAccentIndigo,
    onSecondary = Color.White,
    tertiary = LightAccentTeal,
    onTertiary = Color.White,
    background = FrostCanvasTop,
    onBackground = FrostInk,
    surface = Color(0xE6FFFFFF),
    onSurface = FrostInk,
    surfaceVariant = Color(0xFFE2E8F0),
    onSurfaceVariant = FrostSubInk,
    error = LightAlertCoral,
    onError = Color.White
)

private val UnvoiceDarkScheme = darkColorScheme(
    primary = ElectricBlue,
    onPrimary = IceWhite,
    secondary = LuminousViolet,
    onSecondary = IceWhite,
    tertiary = SoftCyan,
    onTertiary = IceWhite,
    background = MidnightVoid,
    onBackground = IceWhite,
    surface = IndigoDepth,
    onSurface = IceWhite,
    surfaceVariant = Color(0xFF1E293B),
    onSurfaceVariant = MistText,
    error = CoralAlert,
    onError = Color.White
)

private val UnvoiceShapes = Shapes(
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(22.dp),
    large = RoundedCornerShape(30.dp)
)

@Composable
fun UnvoiceTheme(
    themeMode: ThemeMode = ThemeMode.LIGHT,
    content: @Composable () -> Unit
) {
    val useDark = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val glass = if (useDark) DarkGlassPalette else LightGlassPalette
    val colorScheme = if (useDark) UnvoiceDarkScheme else UnvoiceLightScheme

    CompositionLocalProvider(LocalGlassPalette provides glass) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = UnvoiceTypography,
            shapes = UnvoiceShapes,
            content = content
        )
    }
}
