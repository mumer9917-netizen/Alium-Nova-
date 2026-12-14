package com.alium.launcher.data.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.aliumSettingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "alium_settings"
)

class SettingsRepository(private val context: Context) {

    private val dataStore: DataStore<Preferences>
        get() = context.aliumSettingsDataStore

    val settingsFlow: Flow<AliumSettings> = dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs ->
            AliumSettings(
                themeMode = parseEnum(prefs[KEY_THEME_MODE], ThemeMode.SYSTEM),
                performanceMode = parseEnum(prefs[KEY_PERFORMANCE_MODE], PerformanceMode.BALANCED),
                followSystemBatterySaver = prefs[KEY_FOLLOW_BATTERY_SAVER] ?: true,
                gridColumns = (prefs[KEY_GRID_COLUMNS] ?: 4).coerceIn(3, 8),
                gridRows = (prefs[KEY_GRID_ROWS] ?: 5).coerceIn(4, 10),
                dockColumns = (prefs[KEY_DOCK_COLUMNS] ?: 4).coerceIn(3, 7),
                showHomeLabels = prefs[KEY_SHOW_HOME_LABELS] ?: true,
                showDockLabels = prefs[KEY_SHOW_DOCK_LABELS] ?: false,
                iconSizeDp = (prefs[KEY_ICON_SIZE_DP] ?: 56).coerceIn(36, 80),
                enableGlassBlur = prefs[KEY_ENABLE_GLASS_BLUR] ?: true,
                glassOpacity = (prefs[KEY_GLASS_OPACITY] ?: 0.72f).coerceIn(0.25f, 0.95f),
                reducedMotion = prefs[KEY_REDUCED_MOTION] ?: false,
                highContrast = prefs[KEY_HIGH_CONTRAST] ?: false,
                hapticFeedback = prefs[KEY_HAPTIC_FEEDBACK] ?: true,
                accentColorArgb = prefs[KEY_ACCENT_COLOR_ARGB] ?: 0xFFE2E8F0L,
                useWallpaperAccent = prefs[KEY_USE_WALLPAPER_ACCENT] ?: true,
                homeLocked = prefs[KEY_HOME_LOCKED] ?: false
            )
        }

    suspend fun setThemeMode(mode: ThemeMode) {
        dataStore.edit { it[KEY_THEME_MODE] = mode.name }
    }

    suspend fun setPerformanceMode(mode: PerformanceMode) {
        dataStore.edit { it[KEY_PERFORMANCE_MODE] = mode.name }
    }

    suspend fun setGridDimensions(columns: Int, rows: Int) {
        dataStore.edit {
            it[KEY_GRID_COLUMNS] = columns.coerceIn(3, 8)
            it[KEY_GRID_ROWS] = rows.coerceIn(4, 10)
        }
    }

    suspend fun setEnableGlassBlur(enabled: Boolean) {
        dataStore.edit { it[KEY_ENABLE_GLASS_BLUR] = enabled }
    }

    suspend fun setReducedMotion(enabled: Boolean) {
        dataStore.edit { it[KEY_REDUCED_MOTION] = enabled }
    }

    private inline fun <reified T : Enum<T>> parseEnum(raw: String?, default: T): T {
        if (raw.isNullOrBlank()) return default
        return runCatching { enumValueOf<T>(raw) }.getOrDefault(default)
    }

    companion object {
        private val KEY_THEME_MODE = stringPreferencesKey("theme_mode")
        private val KEY_PERFORMANCE_MODE = stringPreferencesKey("performance_mode")
        private val KEY_FOLLOW_BATTERY_SAVER = booleanPreferencesKey("follow_battery_saver")
        private val KEY_GRID_COLUMNS = intPreferencesKey("grid_columns")
        private val KEY_GRID_ROWS = intPreferencesKey("grid_rows")
        private val KEY_DOCK_COLUMNS = intPreferencesKey("dock_columns")
        private val KEY_SHOW_HOME_LABELS = booleanPreferencesKey("show_home_labels")
        private val KEY_SHOW_DOCK_LABELS = booleanPreferencesKey("show_dock_labels")
        private val KEY_ICON_SIZE_DP = intPreferencesKey("icon_size_dp")
        private val KEY_ENABLE_GLASS_BLUR = booleanPreferencesKey("enable_glass_blur")
        private val KEY_GLASS_OPACITY = floatPreferencesKey("glass_opacity")
        private val KEY_REDUCED_MOTION = booleanPreferencesKey("reduced_motion")
        private val KEY_HIGH_CONTRAST = booleanPreferencesKey("high_contrast")
        private val KEY_HAPTIC_FEEDBACK = booleanPreferencesKey("haptic_feedback")
        private val KEY_ACCENT_COLOR_ARGB = longPreferencesKey("accent_color_argb")
        private val KEY_USE_WALLPAPER_ACCENT = booleanPreferencesKey("use_wallpaper_accent")
        private val KEY_HOME_LOCKED = booleanPreferencesKey("home_locked")
    }
}
