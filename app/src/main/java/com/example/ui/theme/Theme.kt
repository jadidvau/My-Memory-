package com.example.ui.theme

import android.app.Activity
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.example.data.model.AppThemeId

@Immutable
data class JournalPalette(
    val themeId: AppThemeId,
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

@Immutable
data class ThemePreviewSpec(
    val id: AppThemeId,
    val bg: Color,
    val surface: Color,
    val ink: Color,
    val accent: Color,
    val positive: Color
)

val AllThemePreviews = listOf(
    ThemePreviewSpec(AppThemeId.ALABASTER, LightPaperBg, LightCardSurface, LightInk, LightAccent, LightPositive),
    ThemePreviewSpec(AppThemeId.OBSIDIAN, DarkObsidianBg, DarkSlateSurface, DarkInk, DarkAccent, DarkPositive),
    ThemePreviewSpec(AppThemeId.MIDNIGHT_FIELD, MidnightBg, MidnightSurface, MidnightInk, MidnightAccent, MidnightPositive),
    ThemePreviewSpec(AppThemeId.SAGE_BOTANICAL, SageBg, SageSurface, SageInk, SageAccent, SagePositive),
    ThemePreviewSpec(AppThemeId.SEPIA_PARCHMENT, SepiaBg, SepiaSurface, SepiaInk, SepiaAccent, SepiaPositive)
)

private val LightJournalPalette = JournalPalette(
    themeId = AppThemeId.ALABASTER,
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

private val DarkJournalPalette = JournalPalette(
    themeId = AppThemeId.OBSIDIAN,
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

private val MidnightJournalPalette = JournalPalette(
    themeId = AppThemeId.MIDNIGHT_FIELD,
    isDark = true,
    accent = MidnightAccent,
    accentSoft = MidnightAccentSoft,
    hairline = MidnightHairline,
    paperSurface = MidnightSurface,
    paperDot = Color(0x22D8B36A),
    ruledLine = Color(0x15EDF0F7),
    positive = MidnightPositive,
    subtleSurface = MidnightSubtleSurface
)

private val SageJournalPalette = JournalPalette(
    themeId = AppThemeId.SAGE_BOTANICAL,
    isDark = false,
    accent = SageAccent,
    accentSoft = SageAccentSoft,
    hairline = SageHairline,
    paperSurface = SageSurface,
    paperDot = Color(0x202D5A43),
    ruledLine = Color(0x141A271F),
    positive = SagePositive,
    subtleSurface = SageSubtleSurface
)

private val SepiaJournalPalette = JournalPalette(
    themeId = AppThemeId.SEPIA_PARCHMENT,
    isDark = false,
    accent = SepiaAccent,
    accentSoft = SepiaAccentSoft,
    hairline = SepiaHairline,
    paperSurface = SepiaSurface,
    paperDot = Color(0x206E4125),
    ruledLine = Color(0x162D1E14),
    positive = SepiaPositive,
    subtleSurface = SepiaSubtleSurface
)

val LocalJournalPalette = staticCompositionLocalOf { LightJournalPalette }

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

private val MidnightColorScheme = darkColorScheme(
    primary = MidnightAccent,
    onPrimary = Color(0xFF101520),
    primaryContainer = MidnightSubtleSurface,
    onPrimaryContainer = MidnightAccent,
    secondary = MidnightPositive,
    onSecondary = Color(0xFF091412),
    background = MidnightBg,
    onBackground = MidnightInk,
    surface = MidnightSurface,
    onSurface = MidnightInk,
    surfaceVariant = MidnightSubtleSurface,
    onSurfaceVariant = MidnightInkMuted,
    outline = MidnightHairline,
    outlineVariant = Color(0xFF1D2944),
    error = MidnightDanger,
    onError = Color.White
)

private val SageColorScheme = lightColorScheme(
    primary = SageAccent,
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = SageSubtleSurface,
    onPrimaryContainer = SageInk,
    secondary = SagePositive,
    onSecondary = Color.White,
    background = SageBg,
    onBackground = SageInk,
    surface = SageSurface,
    onSurface = SageInk,
    surfaceVariant = SageSubtleSurface,
    onSurfaceVariant = SageInkMuted,
    outline = SageHairline,
    outlineVariant = Color(0xFFDCE6DC),
    error = SageDanger,
    onError = Color.White
)

private val SepiaColorScheme = lightColorScheme(
    primary = SepiaAccent,
    onPrimary = Color(0xFFFDF8F0),
    primaryContainer = SepiaSubtleSurface,
    onPrimaryContainer = SepiaInk,
    secondary = SepiaPositive,
    onSecondary = Color.White,
    background = SepiaBg,
    onBackground = SepiaInk,
    surface = SepiaSurface,
    onSurface = SepiaInk,
    surfaceVariant = SepiaSubtleSurface,
    onSurfaceVariant = SepiaInkMuted,
    outline = SepiaHairline,
    outlineVariant = Color(0xFFE0D1B8),
    error = SepiaDanger,
    onError = Color.White
)

fun baseColorSchemeFor(themeId: AppThemeId): ColorScheme = when (themeId) {
    AppThemeId.ALABASTER -> LightColorScheme
    AppThemeId.OBSIDIAN -> DarkColorScheme
    AppThemeId.MIDNIGHT_FIELD -> MidnightColorScheme
    AppThemeId.SAGE_BOTANICAL -> SageColorScheme
    AppThemeId.SEPIA_PARCHMENT -> SepiaColorScheme
}

fun basePaletteFor(themeId: AppThemeId): JournalPalette = when (themeId) {
    AppThemeId.ALABASTER -> LightJournalPalette
    AppThemeId.OBSIDIAN -> DarkJournalPalette
    AppThemeId.MIDNIGHT_FIELD -> MidnightJournalPalette
    AppThemeId.SAGE_BOTANICAL -> SageJournalPalette
    AppThemeId.SEPIA_PARCHMENT -> SepiaJournalPalette
}

val JournalShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(16.dp)
)

@Composable
fun PerfectMemoryTheme(
    themeId: AppThemeId = AppThemeId.ALABASTER,
    content: @Composable () -> Unit
) {
    val targetScheme = baseColorSchemeFor(themeId)
    val targetPalette = basePaletteFor(themeId)
    val spec = tween<Color>(durationMillis = 420, easing = FastOutSlowInEasing)

    // Smooth silky wash transitions across all colors when switching themes
    val primary by animateColorAsState(targetScheme.primary, spec, label = "t_primary")
    val onPrimary by animateColorAsState(targetScheme.onPrimary, spec, label = "t_onPrimary")
    val primaryContainer by animateColorAsState(targetScheme.primaryContainer, spec, label = "t_pContainer")
    val onPrimaryContainer by animateColorAsState(targetScheme.onPrimaryContainer, spec, label = "t_onPContainer")
    val secondary by animateColorAsState(targetScheme.secondary, spec, label = "t_secondary")
    val background by animateColorAsState(targetScheme.background, spec, label = "t_bg")
    val onBackground by animateColorAsState(targetScheme.onBackground, spec, label = "t_onBg")
    val surface by animateColorAsState(targetScheme.surface, spec, label = "t_surface")
    val onSurface by animateColorAsState(targetScheme.onSurface, spec, label = "t_onSurface")
    val surfaceVariant by animateColorAsState(targetScheme.surfaceVariant, spec, label = "t_surfVar")
    val onSurfaceVariant by animateColorAsState(targetScheme.onSurfaceVariant, spec, label = "t_onSurfVar")
    val outline by animateColorAsState(targetScheme.outline, spec, label = "t_outline")
    val outlineVariant by animateColorAsState(targetScheme.outlineVariant, spec, label = "t_outlineVar")
    val error by animateColorAsState(targetScheme.error, spec, label = "t_error")

    val accentSoft by animateColorAsState(targetPalette.accentSoft, spec, label = "p_accentSoft")
    val paperDot by animateColorAsState(targetPalette.paperDot, spec, label = "p_dot")
    val ruledLine by animateColorAsState(targetPalette.ruledLine, spec, label = "p_ruled")

    val animatedScheme = targetScheme.copy(
        primary = primary,
        onPrimary = onPrimary,
        primaryContainer = primaryContainer,
        onPrimaryContainer = onPrimaryContainer,
        secondary = secondary,
        background = background,
        onBackground = onBackground,
        surface = surface,
        onSurface = onSurface,
        surfaceVariant = surfaceVariant,
        onSurfaceVariant = onSurfaceVariant,
        outline = outline,
        outlineVariant = outlineVariant,
        error = error
    )

    val animatedPalette = targetPalette.copy(
        accent = primary,
        accentSoft = accentSoft,
        hairline = outline,
        paperSurface = surface,
        paperDot = paperDot,
        ruledLine = ruledLine,
        positive = secondary,
        subtleSurface = surfaceVariant
    )

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !themeId.isDark
                controller.isAppearanceLightNavigationBars = !themeId.isDark
            }
        }
    }

    CompositionLocalProvider(LocalJournalPalette provides animatedPalette) {
        MaterialTheme(
            colorScheme = animatedScheme,
            typography = PerfectMemoryTypography,
            shapes = JournalShapes,
            content = content
        )
    }
}
