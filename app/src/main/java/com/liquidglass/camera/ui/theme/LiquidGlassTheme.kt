package com.liquidglass.camera.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object GlassPalette {
    val DeepNightTop = Color(0xFF07111F)
    val DeepNightBottom = Color(0xFF0B1628)
    val GlassSurface = Color(0x2EFFFFFF)
    val GlassCard = Color(0x1C9CC8FF)
    val GlassBorder = Color(0x38D6ECFF)
    val AccentCyan = Color(0xFF67E8F9)
    val AccentBlue = Color(0xFF60A5FA)
    val AccentEmerald = Color(0xFF4ADE80)
    val AccentAmber = Color(0xFFFBBF24)
    val AccentRose = Color(0xFFFB7185)
    val TextPrimary = Color(0xFFF3F8FF)
    val TextSecondary = Color(0xFFB3C7E0)
    val TextMuted = Color(0xFF7D97B8)
}

private val LiquidGlassColorScheme = darkColorScheme(
    primary = GlassPalette.AccentCyan,
    secondary = GlassPalette.AccentBlue,
    tertiary = GlassPalette.AccentEmerald,
    background = GlassPalette.DeepNightTop,
    surface = GlassPalette.DeepNightBottom,
    onPrimary = Color(0xFF04222D),
    onSecondary = Color(0xFF041730),
    onBackground = GlassPalette.TextPrimary,
    onSurface = GlassPalette.TextPrimary,
    outline = GlassPalette.GlassBorder
)

@Composable
fun LiquidGlassTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = LiquidGlassColorScheme,
        content = content
    )
}
