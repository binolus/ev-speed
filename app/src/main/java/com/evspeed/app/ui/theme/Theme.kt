package com.evspeed.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

@Immutable
data class EvPalette(
    val isDark: Boolean,
    val background: Color,
    val surface: Color,
    val border: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val accent: Color,
    val onAccent: Color,
    val danger: Color,
    val onDanger: Color,
    val warning: Color,
    val success: Color
)

val DarkTeslaPalette = EvPalette(
    isDark = true,
    background = Color(0xFF171A20),
    surface = Color(0xFF22262E),
    border = Color(0xFF2C313A),
    textPrimary = Color(0xFFFFFFFF),
    textSecondary = Color(0xFF9BA1AB),
    accent = Color(0xFF3E6AE1),
    onAccent = Color(0xFFFFFFFF),
    danger = Color(0xFFD93025),
    onDanger = Color(0xFFFFFFFF),
    warning = Color(0xFFF5A623),
    success = Color(0xFF22C55E)
)

val LightTeslaPalette = EvPalette(
    isDark = false,
    background = Color(0xFFFFFFFF),
    surface = Color(0xFFF4F4F4),
    border = Color(0xFFEEEEEE),
    textPrimary = Color(0xFF171A20),
    textSecondary = Color(0xFF5C5E62),
    accent = Color(0xFF3E6AE1),
    onAccent = Color(0xFFFFFFFF),
    danger = Color(0xFFD93025),
    onDanger = Color(0xFFFFFFFF),
    warning = Color(0xFFB45309),
    success = Color(0xFF15803D)
)

val LocalEvPalette = staticCompositionLocalOf { DarkTeslaPalette }

object EvTheme {
    val colors: EvPalette
        @Composable
        get() = LocalEvPalette.current
}

val TabularHeroStyle = TextStyle(
    fontFamily = FontFamily.SansSerif,
    fontWeight = FontWeight.Medium,
    fontSize = 92.sp,
    lineHeight = 96.sp,
    fontFeatureSettings = "tnum"
)

val TabularMetricStyle = TextStyle(
    fontFamily = FontFamily.SansSerif,
    fontWeight = FontWeight.Medium,
    fontSize = 22.sp,
    lineHeight = 26.sp,
    fontFeatureSettings = "tnum"
)

@Composable
fun EvSpeedTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val palette = if (darkTheme) DarkTeslaPalette else LightTeslaPalette

    val colorScheme = remember(darkTheme) {
        if (darkTheme) {
            darkColorScheme(
                primary = palette.accent,
                onPrimary = palette.onAccent,
                secondary = palette.accent,
                onSecondary = palette.onAccent,
                background = palette.background,
                onBackground = palette.textPrimary,
                surface = palette.surface,
                onSurface = palette.textPrimary,
                surfaceVariant = palette.surface,
                onSurfaceVariant = palette.textSecondary,
                outline = palette.border,
                error = palette.danger,
                onError = palette.onDanger
            )
        } else {
            lightColorScheme(
                primary = palette.accent,
                onPrimary = palette.onAccent,
                secondary = palette.accent,
                onSecondary = palette.onAccent,
                background = palette.background,
                onBackground = palette.textPrimary,
                surface = palette.surface,
                onSurface = palette.textPrimary,
                surfaceVariant = palette.surface,
                onSurfaceVariant = palette.textSecondary,
                outline = palette.border,
                error = palette.danger,
                onError = palette.onDanger
            )
        }
    }

    val typography = remember(darkTheme) {
        Typography(
            titleLarge = TextStyle(
                fontFamily = FontFamily.SansSerif,
                fontWeight = FontWeight.Medium,
                fontSize = 22.sp,
                lineHeight = 28.sp,
                color = palette.textPrimary
            ),
            titleMedium = TextStyle(
                fontFamily = FontFamily.SansSerif,
                fontWeight = FontWeight.Medium,
                fontSize = 16.sp,
                lineHeight = 22.sp,
                color = palette.textPrimary
            ),
            titleSmall = TextStyle(
                fontFamily = FontFamily.SansSerif,
                fontWeight = FontWeight.Medium,
                fontSize = 14.sp,
                lineHeight = 20.sp,
                color = palette.textPrimary
            ),
            bodyMedium = TextStyle(
                fontFamily = FontFamily.SansSerif,
                fontWeight = FontWeight.Normal,
                fontSize = 14.sp,
                lineHeight = 20.sp,
                color = palette.textPrimary
            ),
            bodySmall = TextStyle(
                fontFamily = FontFamily.SansSerif,
                fontWeight = FontWeight.Normal,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                color = palette.textSecondary
            ),
            labelLarge = TextStyle(
                fontFamily = FontFamily.SansSerif,
                fontWeight = FontWeight.Medium,
                fontSize = 13.sp,
                lineHeight = 18.sp,
                color = palette.textPrimary
            ),
            labelMedium = TextStyle(
                fontFamily = FontFamily.SansSerif,
                fontWeight = FontWeight.Medium,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                color = palette.textSecondary
            )
        )
    }

    CompositionLocalProvider(LocalEvPalette provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = typography,
            content = content
        )
    }
}
