package com.liquidglass.camera.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object GlassPalette {
    // Clean, airy white Liquid Glass backgrounds
    val BackgroundTop = Color(0xFFFFFFFF)
    val BackgroundMid = Color(0xFFF4F8FC)
    val BackgroundBottom = Color(0xFFEBF2F9)

    // Soft luminous white glass surfaces
    val GlassCard = Color(0xEBFFFFFF)
    val GlassCardSubtle = Color(0xFFF8FAFD)
    val GlassBorder = Color(0xFFDCE7F3)
    val GlassBorderStrong = Color(0xFFC5D8EC)

    // Calm, eye-friendly accents
    val AccentPrimary = Color(0xFF0284C7)      // Clear ocean blue
    val AccentPrimarySoft = Color(0xFFE0F2FE)
    val AccentSuccess = Color(0xFF10B981)      // Clean emerald checkmark
    val AccentSuccessSoft = Color(0xFFECFDF5)
    val AccentWarning = Color(0xFFD97706)      // Warm gentle amber
    val AccentWarningSoft = Color(0xFFFFFBEB)
    val AccentNeutral = Color(0xFF64748B)
    val AccentNeutralSoft = Color(0xFFF1F5F9)

    // Crisp readable ink colors on white
    val TextPrimary = Color(0xFF0F172A)
    val TextSecondary = Color(0xFF475569)
    val TextMuted = Color(0xFF64748B)
    val Divider = Color(0xFFE6EEF6)
}

private val LiquidGlassColorScheme = lightColorScheme(
    primary = GlassPalette.AccentPrimary,
    secondary = Color(0xFF0369A1),
    tertiary = GlassPalette.AccentSuccess,
    background = GlassPalette.BackgroundTop,
    surface = GlassPalette.GlassCard,
    onPrimary = Color.White,
    onSecondary = Color.White,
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
