package com.aponanii.orbit.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object OrbitColors {
    val SpaceBg = Color(0xFF060C1F)
    val GlassSurface = Color(0xCC0B122A)
    val Cyan = Color(0xFF00E5FF)
    val Violet = Color(0xFF7C4DFF)
    val Pink = Color(0xFFFF2A85)
    val Gold = Color(0xFFFFD740)
    val Mint = Color(0xFF2EF2B8)
    val TextPrimary = Color(0xFFF5F8FF)
    val TextMuted = Color(0xFF9EB0D6)
}

private val OrbitDarkColorScheme = darkColorScheme(
    primary = OrbitColors.Cyan,
    secondary = OrbitColors.Violet,
    tertiary = OrbitColors.Pink,
    background = OrbitColors.SpaceBg,
    surface = OrbitColors.GlassSurface,
    onPrimary = OrbitColors.SpaceBg,
    onBackground = OrbitColors.TextPrimary,
    onSurface = OrbitColors.TextPrimary
)

@Composable
fun OrbitTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = OrbitDarkColorScheme,
        content = content
    )
}
