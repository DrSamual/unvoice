package com.unvoice.admin.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.unvoice.admin.R

// Executive Light Glassmorphism Palette for Admin Console
val AdminBgTop = Color(0xFFF5F8FD)
val AdminBgMid = Color(0xFFEDF2F9)
val AdminBgBottom = Color(0xFFE7EEF7)
val AdminGlass = Color(0xB8FFFFFF)
val AdminGlassStrong = Color(0xE8FFFFFF)
val AdminBorderTop = Color(0xF5FFFFFF)
val AdminBorderBottom = Color(0x2B334155)
val AdminCyan = Color(0xFF0F766E)    // Professional Teal
val AdminIndigo = Color(0xFF1D4ED8)  // Royal Sapphire
val AdminAmber = Color(0xFFB45309)   // Executive Amber
val AdminEmerald = Color(0xFF059669) // Verified Green
val AdminRose = Color(0xFFDC2626)    // Alert Crimson
val AdminText = Color(0xFF0F172A)    // Deep Slate Ink
val AdminMuted = Color(0xFF475569)   // Cool Slate Secondary

val AdminDisplayFont = FontFamily(
    Font(R.font.space_grotesk, FontWeight.Normal),
    Font(R.font.space_grotesk, FontWeight.SemiBold),
    Font(R.font.space_grotesk, FontWeight.Bold)
)
val AdminBodyFont = FontFamily(
    Font(R.font.plus_jakarta_sans, FontWeight.Normal),
    Font(R.font.plus_jakarta_sans, FontWeight.Medium),
    Font(R.font.plus_jakarta_sans, FontWeight.SemiBold)
)
val AdminMonoFont = FontFamily(
    Font(R.font.jetbrains_mono, FontWeight.Normal),
    Font(R.font.jetbrains_mono, FontWeight.Medium)
)

private val AdminTypography = Typography(
    headlineLarge = TextStyle(fontFamily = AdminDisplayFont, fontWeight = FontWeight.Bold, fontSize = 26.sp, lineHeight = 32.sp),
    headlineMedium = TextStyle(fontFamily = AdminDisplayFont, fontWeight = FontWeight.SemiBold, fontSize = 21.sp, lineHeight = 27.sp),
    titleLarge = TextStyle(fontFamily = AdminDisplayFont, fontWeight = FontWeight.SemiBold, fontSize = 18.sp, lineHeight = 23.sp),
    titleMedium = TextStyle(fontFamily = AdminBodyFont, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, lineHeight = 21.sp),
    bodyLarge = TextStyle(fontFamily = AdminBodyFont, fontSize = 14.sp, lineHeight = 20.sp),
    bodyMedium = TextStyle(fontFamily = AdminBodyFont, fontSize = 13.sp, lineHeight = 18.sp),
    labelLarge = TextStyle(fontFamily = AdminDisplayFont, fontWeight = FontWeight.SemiBold, fontSize = 14.sp),
    labelSmall = TextStyle(fontFamily = AdminMonoFont, fontWeight = FontWeight.Medium, fontSize = 11.sp)
)

private val AdminColorScheme = lightColorScheme(
    primary = AdminIndigo,
    onPrimary = Color.White,
    secondary = AdminCyan,
    onSecondary = Color.White,
    tertiary = AdminAmber,
    background = AdminBgTop,
    onBackground = AdminText,
    surface = Color(0xF0FFFFFF),
    onSurface = AdminText,
    surfaceVariant = Color(0xFFE2E8F0),
    onSurfaceVariant = AdminMuted,
    error = AdminRose,
    onError = Color.White
)

@Composable
fun UnvoiceAdminTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = AdminColorScheme,
        typography = AdminTypography,
        content = content
    )
}
