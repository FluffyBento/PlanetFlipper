package com.planetflipper.game.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val BgDeep = Color(0xFF0A0E1A)
val BgCard = Color(0xFF131B2E)
val BgCardElevated = Color(0xFF1C2742)
val AccentGold = Color(0xFFFFD54F)
val AccentCyan = Color(0xFF40C4FF)
val AccentPink = Color(0xFFFF6E96)
val AccentGreen = Color(0xFF69F0AE)
val TextPrimary = Color(0xFFF3F6FF)
val TextSecondary = Color(0xFFA0AEC8)

private val DarkPalette = darkColorScheme(
    primary = AccentCyan,
    secondary = AccentGold,
    tertiary = AccentPink,
    background = BgDeep,
    surface = BgCard,
    surfaceVariant = BgCardElevated,
    onBackground = TextPrimary,
    onSurface = TextPrimary,
    onPrimary = BgDeep
)

@Composable
fun PlanetFlipperTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DarkPalette,
        content = content
    )
}

fun rarityColor(rarity: Int): Color = when {
    rarity >= 5 -> Color(0xFFFFD740)
    rarity == 4 -> Color(0xFFCE93D8)
    rarity == 3 -> Color(0xFF64B5F6)
    else -> Color(0xFFB0BEC5)
}
