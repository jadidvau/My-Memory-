package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// Dark Theme — Midnight Navy & Warm Gold
val MidnightVoid = Color(0xFF070E18)
val MidnightNavy = Color(0xFF0D1829)
val MidnightSurface = Color(0xFF132238)
val MidnightPaper = Color(0xFF172842)
val MidnightCardHigh = Color(0xFF1E3352)
val WarmGold = Color(0xFFDAB462)
val WarmGoldBright = Color(0xFFEDD08B)
val WarmGoldDeep = Color(0xFFA88332)
val GoldWashDark = Color(0x28DAB462)
val CreamInk = Color(0xFFF6EFE2)
val CreamInkMuted = Color(0xFFAEBACB)
val NavyDivider = Color(0xFF263B59)
val DarkPaperDot = Color(0x26E9C97E)
val DarkSpineShadow = Color(0x8804080F)
val DarkTerracotta = Color(0xFFD97C63)
val DarkSage = Color(0xFF7FA88C)

// Light Theme — Warm Ivory Paper & Espresso
val IvoryCanvas = Color(0xFFF5EFE3)
val IvoryPaper = Color(0xFFFFFCF6)
val IvoryLinen = Color(0xFFEDE4D4)
val IvoryCardHigh = Color(0xFFE5DAC6)
val AntiqueGold = Color(0xFF9C6F20)
val AntiqueGoldBright = Color(0xFFC28E30)
val GoldWashLight = Color(0x22B4832A)
val EspressoInk = Color(0xFF2A2018)
val EspressoMuted = Color(0xFF6B5A4C)
val IvoryDivider = Color(0xFFDCD0BD)
val LightPaperDot = Color(0x298C6D46)
val LightSpineShadow = Color(0x443B2A1A)
val LightTerracotta = Color(0xFFB34F3A)
val LightSage = Color(0xFF4F7A5E)

// Hardcover Notebook Cover Swatches
data class NotebookCoverPalette(
    val id: String,
    val label: String,
    val coverHex: String,
    val accentHex: String,
    val coverColor: Color,
    val spineColor: Color,
    val foilColor: Color
)

val NotebookCoverPalettes = listOf(
    NotebookCoverPalette(
        id = "oxford_navy",
        label = "Oxford Navy",
        coverHex = "#1A2E4C",
        accentHex = "#DAB462",
        coverColor = Color(0xFF1A2E4C),
        spineColor = Color(0xFF101D33),
        foilColor = Color(0xFFE7C77A)
    ),
    NotebookCoverPalette(
        id = "burgundy_leather",
        label = "Burgundy",
        coverHex = "#5A1F2A",
        accentHex = "#E6C27A",
        coverColor = Color(0xFF5A1F2A),
        spineColor = Color(0xFF3C121A),
        foilColor = Color(0xFFE9C98A)
    ),
    NotebookCoverPalette(
        id = "forest_emerald",
        label = "Forest Green",
        coverHex = "#1C4034",
        accentHex = "#D9B96D",
        coverColor = Color(0xFF1C4034),
        spineColor = Color(0xFF112921),
        foilColor = Color(0xFFE3C980)
    ),
    NotebookCoverPalette(
        id = "espresso_walnut",
        label = "Walnut",
        coverHex = "#442D20",
        accentHex = "#E2BE79",
        coverColor = Color(0xFF442D20),
        spineColor = Color(0xFF2B1B12),
        foilColor = Color(0xFFECCB87)
    ),
    NotebookCoverPalette(
        id = "slate_indigo",
        label = "Twilight Slate",
        coverHex = "#2A324B",
        accentHex = "#DFBC72",
        coverColor = Color(0xFF2A324B),
        spineColor = Color(0xFF1A2033),
        foilColor = Color(0xFFE6C884)
    ),
    NotebookCoverPalette(
        id = "terracotta_linen",
        label = "Terracotta",
        coverHex = "#7A3A2E",
        accentHex = "#F0D290",
        coverColor = Color(0xFF7A3A2E),
        spineColor = Color(0xFF52231B),
        foilColor = Color(0xFFF3D99C)
    )
)

fun findCoverPalette(hex: String): NotebookCoverPalette {
    return NotebookCoverPalettes.firstOrNull { it.coverHex.equals(hex, ignoreCase = true) }
        ?: NotebookCoverPalettes.first()
}
