package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// Light Mode — Warm Alabaster Paper & Terracotta/Bronze
val LightPaperBg = Color(0xFFF9F7F2)
val LightCardSurface = Color(0xFFFFFFFF)
val LightSubtleSurface = Color(0xFFF2EEE5)
val LightHairline = Color(0xFFE6E1D6)
val LightInk = Color(0xFF1C1917)
val LightInkMuted = Color(0xFF6B655E)
val LightAccent = Color(0xFF8C6A3F)
val LightAccentSoft = Color(0x188C6A3F)
val LightPositive = Color(0xFF3E6B52)
val LightDanger = Color(0xFFA63B32)

// Dark Mode — Matte Obsidian & Brushed Brass
val DarkObsidianBg = Color(0xFF0F1115)
val DarkSlateSurface = Color(0xFF171A21)
val DarkSubtleSurface = Color(0xFF1E222B)
val DarkHairline = Color(0xFF252A34)
val DarkInk = Color(0xFFF2EFE9)
val DarkInkMuted = Color(0xFF989DA6)
val DarkAccent = Color(0xFFC5A367)
val DarkAccentSoft = Color(0x1FC5A367)
val DarkPositive = Color(0xFF6B9E80)
val DarkDanger = Color(0xFFD66A61)

// Curated muted fine-stationery hardcover cloth swatches
data class NotebookCoverPalette(
    val id: String,
    val label: String,
    val coverHex: String,
    val coverColor: Color,
    val spineColor: Color,
    val foilColor: Color
)

val NotebookCoverPalettes = listOf(
    NotebookCoverPalette(
        id = "charcoal_linen",
        label = "Charcoal",
        coverHex = "#2B2D33",
        coverColor = Color(0xFF2B2D33),
        spineColor = Color(0xFF1D1F24),
        foilColor = Color(0xFFD8BE8A)
    ),
    NotebookCoverPalette(
        id = "deep_moss",
        label = "Moss",
        coverHex = "#2E4036",
        coverColor = Color(0xFF2E4036),
        spineColor = Color(0xFF1F2D25),
        foilColor = Color(0xFFD9C396)
    ),
    NotebookCoverPalette(
        id = "muted_oxblood",
        label = "Oxblood",
        coverHex = "#4E2A2A",
        coverColor = Color(0xFF4E2A2A),
        spineColor = Color(0xFF361B1B),
        foilColor = Color(0xFFE0C79B)
    ),
    NotebookCoverPalette(
        id = "slate_blue",
        label = "Slate Blue",
        coverHex = "#293545",
        coverColor = Color(0xFF293545),
        spineColor = Color(0xFF1B2430),
        foilColor = Color(0xFFD9C18E)
    ),
    NotebookCoverPalette(
        id = "warm_umber",
        label = "Umber",
        coverHex = "#4B3B2E",
        coverColor = Color(0xFF4B3B2E),
        spineColor = Color(0xFF35291F),
        foilColor = Color(0xFFE2C99A)
    ),
    NotebookCoverPalette(
        id = "stone_sand",
        label = "Warm Stone",
        coverHex = "#7A6F62",
        coverColor = Color(0xFF7A6F62),
        spineColor = Color(0xFF595046),
        foilColor = Color(0xFFF3ECE0)
    )
)

fun findCoverPalette(hex: String): NotebookCoverPalette {
    return NotebookCoverPalettes.firstOrNull { it.coverHex.equals(hex, ignoreCase = true) }
        ?: NotebookCoverPalettes.first()
}
