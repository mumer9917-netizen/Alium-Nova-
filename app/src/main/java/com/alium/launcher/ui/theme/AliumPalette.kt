package com.alium.launcher.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

object AliumColors {
    val Obsidian = Color(0xFF07090D)
    val DeepSlate = Color(0xFF0E1218)
    val Graphite = Color(0xFF171C24)
    val Charcoal = Color(0xFF222936)
    val BrushedSilver = Color(0xFFC8D0DC)
    val MistSilver = Color(0xFFE2E8F0)
    val PearlWhite = Color(0xFFF8FAFC)
    val PureWhite = Color(0xFFFFFFFF)
    val FrostedLight = Color(0xFFEDF2F7)
    val InkBlack = Color(0xFF0B0E14)
    val MutedSlate = Color(0xFF64748B)
    val DangerRed = Color(0xFFEF4444)
}

@Immutable
data class AliumGlassTokens(
    val panelBase: Color,
    val panelHighlight: Color,
    val panelEdge: Color,
    val specularTop: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val accent: Color,
    val isDark: Boolean,
    val highContrast: Boolean
)

fun buildDarkColorScheme(accent: Color) = darkColorScheme(
    primary = accent,
    onPrimary = AliumColors.Obsidian,
    secondary = AliumColors.BrushedSilver,
    onSecondary = AliumColors.Obsidian,
    tertiary = AliumColors.PearlWhite,
    background = AliumColors.Obsidian,
    onBackground = AliumColors.PearlWhite,
    surface = AliumColors.DeepSlate,
    onSurface = AliumColors.PearlWhite,
    surfaceVariant = AliumColors.Graphite,
    onSurfaceVariant = AliumColors.BrushedSilver,
    outline = AliumColors.BrushedSilver.copy(alpha = 0.35f),
    error = AliumColors.DangerRed
)

fun buildLightColorScheme(accent: Color) = lightColorScheme(
    primary = accent,
    onPrimary = AliumColors.PureWhite,
    secondary = AliumColors.Charcoal,
    onSecondary = AliumColors.PureWhite,
    tertiary = AliumColors.Obsidian,
    background = AliumColors.FrostedLight,
    onBackground = AliumColors.InkBlack,
    surface = AliumColors.PureWhite,
    onSurface = AliumColors.InkBlack,
    surfaceVariant = AliumColors.MistSilver,
    onSurfaceVariant = AliumColors.Charcoal,
    outline = AliumColors.InkBlack.copy(alpha = 0.28f),
    error = AliumColors.DangerRed
)

fun buildGlassTokens(
    isDark: Boolean,
    highContrast: Boolean,
    opacity: Float,
    accent: Color
): AliumGlassTokens {
    val clampedAlpha = if (highContrast) {
        0.92f
    } else {
        opacity.coerceIn(0.32f, 0.94f)
    }
    return if (isDark) {
        AliumGlassTokens(
            panelBase = AliumColors.DeepSlate.copy(alpha = clampedAlpha),
            panelHighlight = AliumColors.Graphite.copy(alpha = (clampedAlpha + 0.08f).coerceAtMost(0.96f)),
            panelEdge = if (highContrast) {
                AliumColors.PureWhite.copy(alpha = 0.72f)
            } else {
                AliumColors.BrushedSilver.copy(alpha = 0.28f)
            },
            specularTop = AliumColors.PureWhite.copy(alpha = if (highContrast) 0.38f else 0.18f),
            textPrimary = AliumColors.PureWhite,
            textSecondary = AliumColors.BrushedSilver,
            accent = accent,
            isDark = true,
            highContrast = highContrast
        )
    } else {
        AliumGlassTokens(
            panelBase = AliumColors.PureWhite.copy(alpha = clampedAlpha),
            panelHighlight = AliumColors.FrostedLight.copy(alpha = (clampedAlpha + 0.06f).coerceAtMost(0.96f)),
            panelEdge = if (highContrast) {
                AliumColors.InkBlack.copy(alpha = 0.72f)
            } else {
                AliumColors.InkBlack.copy(alpha = 0.16f)
            },
            specularTop = AliumColors.PureWhite.copy(alpha = 0.65f),
            textPrimary = AliumColors.InkBlack,
            textSecondary = AliumColors.Charcoal,
            accent = accent,
            isDark = false,
            highContrast = highContrast
        )
    }
}
