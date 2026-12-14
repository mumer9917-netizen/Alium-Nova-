package com.alium.launcher.data.settings

import androidx.compose.runtime.Immutable

enum class ThemeMode {
    SYSTEM,
    DARK,
    LIGHT
}

enum class PerformanceMode {
    BALANCED,
    BATTERY_SAVER,
    MAX_VISUALS
}

@Immutable
data class AliumSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val performanceMode: PerformanceMode = PerformanceMode.BALANCED,
    val followSystemBatterySaver: Boolean = true,
    val gridColumns: Int = 4,
    val gridRows: Int = 5,
    val dockColumns: Int = 4,
    val showHomeLabels: Boolean = true,
    val showDockLabels: Boolean = false,
    val iconSizeDp: Int = 56,
    val enableGlassBlur: Boolean = true,
    val glassOpacity: Float = 0.72f,
    val reducedMotion: Boolean = false,
    val highContrast: Boolean = false,
    val hapticFeedback: Boolean = true,
    val accentColorArgb: Long = 0xFFE2E8F0L,
    val useWallpaperAccent: Boolean = true,
    val homeLocked: Boolean = false
)
