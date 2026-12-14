package com.alium.launcher.ui.theme

import android.app.Activity
import android.app.WallpaperManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.PowerManager
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import com.alium.launcher.data.settings.AliumSettings
import com.alium.launcher.data.settings.PerformanceMode
import com.alium.launcher.data.settings.ThemeMode

@Immutable
data class AliumVisualPolicy(
    val allowLiveBlur: Boolean,
    val reducedMotion: Boolean,
    val performanceMode: PerformanceMode,
    val systemBatterySaverActive: Boolean
)

val LocalAliumGlass = staticCompositionLocalOf {
    buildGlassTokens(
        isDark = true,
        highContrast = false,
        opacity = 0.72f,
        accent = AliumColors.MistSilver
    )
}

val LocalAliumVisualPolicy = staticCompositionLocalOf {
    AliumVisualPolicy(
        allowLiveBlur = false,
        reducedMotion = false,
        performanceMode = PerformanceMode.BALANCED,
        systemBatterySaverActive = false
    )
}

@Composable
fun AliumTheme(
    settings: AliumSettings,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val view = LocalView.current
    val systemDark = isSystemInDarkTheme()
    val isDark = if (settings.scheduledThemeEnabled) {
        isHourInDarkSchedule(
            currentHour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY),
            darkStartHour = settings.darkStartHour,
            darkEndHour = settings.darkEndHour
        )
    } else {
        when (settings.themeMode) {
            ThemeMode.SYSTEM -> systemDark
            ThemeMode.DARK -> true
            ThemeMode.LIGHT -> false
        }
    }

    var systemBatterySaver by remember(context) {
        mutableStateOf(isPowerSaveModeEnabled(context))
    }

    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context, intent: Intent) {
                if (intent.action == PowerManager.ACTION_POWER_SAVE_MODE_CHANGED) {
                    systemBatterySaver = isPowerSaveModeEnabled(ctx)
                }
            }
        }
        val filter = IntentFilter(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED)
        ContextCompat.registerReceiver(
            context,
            receiver,
            filter,
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
        onDispose {
            runCatching { context.unregisterReceiver(receiver) }
        }
    }

    if (!view.isInEditMode) {
        SideEffect {
            val window = context.findActivity()?.window ?: return@SideEffect
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !isDark
            controller.isAppearanceLightNavigationBars = !isDark
        }
    }

    val effectivePerformanceMode = if (settings.followSystemBatterySaver && systemBatterySaver) {
        PerformanceMode.BATTERY_SAVER
    } else {
        settings.performanceMode
    }

    // Blur rule: real blur only on Android 12+ (API 31+) and only when Performance Mode allows it.
    val allowBlur = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
        settings.enableGlassBlur &&
        effectivePerformanceMode != PerformanceMode.BATTERY_SAVER &&
        !settings.reducedMotion

    val resolvedAccent = remember(
        context,
        settings.useWallpaperAccent,
        settings.accentColorArgb,
        isDark
    ) {
        resolveAccentColor(
            context = context,
            useWallpaperAccent = settings.useWallpaperAccent,
            fallbackArgb = settings.accentColorArgb,
            isDark = isDark
        )
    }

    val colorScheme = remember(isDark, resolvedAccent) {
        if (isDark) buildDarkColorScheme(resolvedAccent) else buildLightColorScheme(resolvedAccent)
    }

    val glassTokens = remember(isDark, settings.highContrast, settings.glassOpacity, resolvedAccent) {
        buildGlassTokens(
            isDark = isDark,
            highContrast = settings.highContrast,
            opacity = settings.glassOpacity,
            accent = resolvedAccent
        )
    }

    val visualPolicy = remember(
        allowBlur,
        settings.reducedMotion,
        effectivePerformanceMode,
        systemBatterySaver
    ) {
        AliumVisualPolicy(
            allowLiveBlur = allowBlur,
            reducedMotion = settings.reducedMotion,
            performanceMode = effectivePerformanceMode,
            systemBatterySaverActive = systemBatterySaver
        )
    }

    CompositionLocalProvider(
        LocalAliumGlass provides glassTokens,
        LocalAliumVisualPolicy provides visualPolicy
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AliumTypography,
            content = content
        )
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

private fun isPowerSaveModeEnabled(context: Context): Boolean {
    val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return false
    return powerManager.isPowerSaveMode
}

private fun resolveAccentColor(
    context: Context,
    useWallpaperAccent: Boolean,
    fallbackArgb: Long,
    isDark: Boolean
): Color {
    if (useWallpaperAccent && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
        val wallpaperColor = runCatching {
            val wm = WallpaperManager.getInstance(context)
            wm.getWallpaperColors(WallpaperManager.FLAG_SYSTEM)?.primaryColor?.toArgb()
        }.getOrNull()
        if (wallpaperColor != null) {
            return Color(wallpaperColor)
        }
    }
    val configured = Color(fallbackArgb)
    return if (isDark) configured else AliumColors.Charcoal
}

internal fun isHourInDarkSchedule(
    currentHour: Int,
    darkStartHour: Int,
    darkEndHour: Int
): Boolean {
    return if (darkStartHour < darkEndHour) {
        currentHour in darkStartHour until darkEndHour
    } else if (darkStartHour > darkEndHour) {
        currentHour >= darkStartHour || currentHour < darkEndHour
    } else {
        true
    }
}
