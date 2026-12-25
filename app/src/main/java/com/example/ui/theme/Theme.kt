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
    val goldAccent: Color,
    val goldBright: Color,
    val goldWash: Color,
    val paperSurface: Color,
    val paperDot: Color,
    val ruledLine: Color,
    val spineShadow: Color,
    val glassBarBg: Color,
    val glassBarBorder: Color,
    val positiveGreen: Color,
    val warmCoral: Color,
    val polaroidFrame: Color,
    val polaroidCaption: Color
)

private val DarkJournalPalette = JournalPalette(
    isDark = true,
    goldAccent = WarmGold,
    goldBright = WarmGoldBright,
    goldWash = GoldWashDark,
    paperSurface = MidnightPaper,
    paperDot = DarkPaperDot,
    ruledLine = Color(0x1EEAC87B),
    spineShadow = DarkSpineShadow,
    glassBarBg = Color(0xDF101C2F),
    glassBarBorder = Color(0x45DAB462),
    positiveGreen = DarkSage,
    warmCoral = DarkTerracotta,
    polaroidFrame = Color(0xFFF4EDE0),
    polaroidCaption = Color(0xFF3A2F24)
)

private val LightJournalPalette = JournalPalette(
    isDark = false,
    goldAccent = AntiqueGold,
    goldBright = AntiqueGoldBright,
    goldWash = GoldWashLight,
    paperSurface = IvoryPaper,
    paperDot = LightPaperDot,
    ruledLine = Color(0x1E8C6D46),
    spineShadow = LightSpineShadow,
    glassBarBg = Color(0xE8FCF8F0),
    glassBarBorder = Color(0x449C6F20),
    positiveGreen = LightSage,
    warmCoral = LightTerracotta,
    polaroidFrame = Color(0xFFFFFFFF),
    polaroidCaption = Color(0xFF423426)
)

val LocalJournalPalette = staticCompositionLocalOf { DarkJournalPalette }

private val DarkColorScheme = darkColorScheme(
    primary = WarmGold,
    onPrimary = MidnightVoid,
    primaryContainer = Color(0xFF382C13),
    onPrimaryContainer = WarmGoldBright,
    secondary = DarkSage,
    onSecondary = MidnightVoid,
    secondaryContainer = Color(0xFF1C3028),
    onSecondaryContainer = Color(0xFFCDE6D5),
    tertiary = DarkTerracotta,
    onTertiary = MidnightVoid,
    background = MidnightNavy,
    onBackground = CreamInk,
    surface = MidnightSurface,
    onSurface = CreamInk,
    surfaceVariant = MidnightCardHigh,
    onSurfaceVariant = CreamInkMuted,
    outline = NavyDivider,
    outlineVariant = Color(0xFF1C2E47),
    error = Color(0xFFEB7D70),
    onError = MidnightVoid
)

private val LightColorScheme = lightColorScheme(
    primary = AntiqueGold,
    onPrimary = IvoryPaper,
    primaryContainer = Color(0xFFF1E1BE),
    onPrimaryContainer = Color(0xFF3D2806),
    secondary = LightSage,
    onSecondary = IvoryPaper,
    secondaryContainer = Color(0xFFDCEBE0),
    onSecondaryContainer = Color(0xFF1B3A26),
    tertiary = LightTerracotta,
    onTertiary = IvoryPaper,
    background = IvoryCanvas,
    onBackground = EspressoInk,
    surface = IvoryPaper,
    onSurface = EspressoInk,
    surfaceVariant = IvoryLinen,
    onSurfaceVariant = EspressoMuted,
    outline = IvoryDivider,
    outlineVariant = Color(0xFFE7DDD0),
    error = Color(0xFFB43F34),
    onError = IvoryPaper
)

val JournalShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun PerfectMemoryTheme(
    darkTheme: Boolean = true,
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
