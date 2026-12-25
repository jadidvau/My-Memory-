package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

@Immutable
data class JournalPalette(
    val isDark: Boolean,
    val accent: Color,
    val accentSoft: Color,
    val hairline: Color,
    val paperSurface: Color,
    val paperDot: Color,
    val ruledLine: Color,
    val positive: Color,
    val subtleSurface: Color
)

private val DarkJournalPalette = JournalPalette(
    isDark = true,
    accent = DarkAccent,
    accentSoft = DarkAccentSoft,
    hairline = DarkHairline,
    paperSurface = DarkSlateSurface,
    paperDot = Color(0x1EC5A367),
    ruledLine = Color(0x14F2EFE9),
    positive = DarkPositive,
    subtleSurface = DarkSubtleSurface
)

private val LightJournalPalette = JournalPalette(
    isDark = false,
    accent = LightAccent,
    accentSoft = LightAccentSoft,
    hairline = LightHairline,
    paperSurface = LightCardSurface,
    paperDot = Color(0x1E8C6A3F),
    ruledLine = Color(0x141C1917),
    positive = LightPositive,
    subtleSurface = LightSubtleSurface
)

val LocalJournalPalette = staticCompositionLocalOf { LightJournalPalette }

private val DarkColorScheme = darkColorScheme(
    primary = DarkAccent,
    onPrimary = Color(0xFF14110B),
    primaryContainer = DarkSubtleSurface,
    onPrimaryContainer = DarkAccent,
    secondary = DarkPositive,
    onSecondary = Color(0xFF0E1410),
    background = DarkObsidianBg,
    onBackground = DarkInk,
    surface = DarkSlateSurface,
    onSurface = DarkInk,
    surfaceVariant = DarkSubtleSurface,
    onSurfaceVariant = DarkInkMuted,
    outline = DarkHairline,
    outlineVariant = Color(0xFF1E232B),
    error = DarkDanger,
    onError = Color.White
)

private val LightColorScheme = lightColorScheme(
    primary = LightAccent,
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = LightSubtleSurface,
    onPrimaryContainer = LightInk,
    secondary = LightPositive,
    onSecondary = Color.White,
    background = LightPaperBg,
    onBackground = LightInk,
    surface = LightCardSurface,
    onSurface = LightInk,
    surfaceVariant = LightSubtleSurface,
    onSurfaceVariant = LightInkMuted,
    outline = LightHairline,
    outlineVariant = Color(0xFFEDE8DF),
    error = LightDanger,
    onError = Color.White
)

val JournalShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(16.dp)
)

@Composable
fun PerfectMemoryTheme(
    darkTheme: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val journalPalette = if (darkTheme) DarkJournalPalette else LightJournalPalette
    val view = LocalView.current

    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !darkTheme
                controller.isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    CompositionLocalProvider(LocalJournalPalette provides journalPalette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = PerfectMemoryTypography,
            shapes = JournalShapes,
            content = content
        )
    }
}
