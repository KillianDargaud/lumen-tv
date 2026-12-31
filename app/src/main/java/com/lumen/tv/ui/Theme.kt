package com.lumen.tv.ui

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

data class LumenColors(
    val bg: Color,
    val card: Color,
    val card2: Color,
    val ink: Color,
    val mute: Color,
    val accent: Color,
    val onAccent: Color,
    val highlight: Color,
    val dark: Boolean,
) {
    val glass: Color get() = bg.copy(alpha = 0.78f)
}

val Themes: LinkedHashMap<String, LumenColors> = linkedMapOf(
    "nuit" to LumenColors(
        Color(0xFF09090B), Color(0x14FFFFFF), Color(0x24FFFFFF), Color(0xFFF5F5F7), Color(0xFFA1A1A6),
        Color(0xFFF5F5F7), Color(0xFF000000), Color(0xFF2997FF), true,
    ),
    "ardoise" to LumenColors(
        Color(0xFF1C1F24), Color(0x14FFFFFF), Color(0x24FFFFFF), Color(0xFFF2EFE9), Color(0xFFAAB0B7),
        Color(0xFFF2EFE9), Color(0xFF1C1F24), Color(0xFFEC8D68), true,
    ),
    "foret" to LumenColors(
        Color(0xFF0F1512), Color(0x14DCFFE6), Color(0x24DCFFE6), Color(0xFFEEF4EF), Color(0xFF9FB0A4),
        Color(0xFFEEF4EF), Color(0xFF0F1512), Color(0xFF7FD19B), true,
    ),
    "rose" to LumenColors(
        Color(0xFFF6EBE9), Color(0x0F501E28), Color(0x1A501E28), Color(0xFF2B1D21), Color(0xFF7A5F66),
        Color(0xFF2B1D21), Color(0xFFFFFFFF), Color(0xFFB04A66), false,
    ),
    "sable" to LumenColors(
        Color(0xFFF2ECE3), Color(0x0F3C2814), Color(0x1A3C2814), Color(0xFF221C16), Color(0xFF6D6154),
        Color(0xFF221C16), Color(0xFFFFFFFF), Color(0xFF9C4A26), false,
    ),
)

val ThemeNames = mapOf(
    "nuit" to "Nuit",
    "ardoise" to "Ardoise",
    "foret" to "Forêt",
    "rose" to "Rose pâle",
    "sable" to "Sable",
)

val ProfileColors = listOf(0xFF9C4A26, 0xFFB04A66, 0xFF3E6239, 0xFF2C5A86, 0xFFD99A14, 0xFF5A47A0)

val LocalColors = staticCompositionLocalOf { Themes.getValue("nuit") }
