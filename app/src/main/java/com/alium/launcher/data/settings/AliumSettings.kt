package com.alium.launcher.data.settings

import android.content.Context
import androidx.compose.runtime.Immutable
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

enum class ThemeMode {
    SYSTEM,
    DARK,
    LIGHT
}

enum class ThemePreset(val label: String) {
    OBSIDIAN_GLASS("Obsidian Glass"),
    SILVER_FROST("Silver Frost"),
    AMOLED_PURE("AMOLED Pure"),
    MIDNIGHT_STEEL("Midnight Steel")
}

enum class PerformanceMode(val label: String) {
    BALANCED("Balanced"),
    BATTERY_SAVER("Battery Saver"),
    MAX_VISUALS("Max Visuals")
}

enum class DrawerMode(val label: String) {
    VERTICAL("Vertical"),
    HORIZONTAL("Horizontal")
}

enum class IconShape(val label: String) {
    SQUIRCLE("Squircle"),
    CIRCLE("Circle"),
    ROUNDED_SQUARE("Rounded Square"),
    TEARDROP("Teardrop")
}

enum class PageIndicatorStyle(val label: String) {
    PILL("Pill"),
    DOTS("Dots"),
    LINE("Line"),
    NONE("Hidden")
}

enum class FolderLayoutMode(val label: String) {
    GRID("Grid"),
    LIST("List")
}

enum class PageTransitionType(val label: String) {
    SLIDE("Slide"),
    ZOOM("Zoom"),
    FADE("Fade"),
    CUBE("Cube"),
    CARD_STACK("Card Stack"),
    SPATIAL_DEPTH("Spatial Depth")
}

enum class GestureAction(val label: String) {
    NONE("None"),
    OPEN_DRAWER("Open App Drawer"),
    OPEN_SEARCH("Open Search"),
    OPEN_SETTINGS("Open ALIUM Settings"),
    EXPAND_NOTIFICATIONS("Expand Notifications"),
    TOGGLE_HOME_LOCK("Toggle Home Lock"),
    TOGGLE_DOCK("Toggle Dock"),
    NEXT_PAGE("Next Home Page"),
    PREV_PAGE("Previous Home Page")
}

enum class BadgeStyle(val label: String) {
    DOT("Dot"),
    COUNT("Numeric Count")
}

enum class SearchProvider(val label: String, val queryUrlTemplate: String) {
    DUCKDUCKGO("DuckDuckGo", "https://duckduckgo.com/?q=%s"),
    GOOGLE("Google", "https://www.google.com/search?q=%s"),
    BING("Bing", "https://www.bing.com/search?q=%s"),
    BRAVE("Brave Search", "https://search.brave.com/search?q=%s")
}

@Immutable
data class AliumSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val themePreset: ThemePreset = ThemePreset.OBSIDIAN_GLASS,
    val accentColorArgb: Long = 0xFFE2E8F0L,
    val useWallpaperAccent: Boolean = true,
    val scheduledThemeEnabled: Boolean = false,
    val darkStartHour: Int = 19,
    val darkEndHour: Int = 7,

    val customWallpaperUri: String? = null,
    val wallpaperBlurDp: Int = 0,
    val wallpaperDimAlpha: Float = 0.28f,
    val wallpaperParallax: Boolean = true,

    val gridColumns: Int = 4,
    val gridRows: Int = 5,
    val showHomeLabels: Boolean = true,
    val iconSizeDp: Int = 56,
    val gridHorizontalPaddingDp: Int = 12,
    val infinitePageScroll: Boolean = false,
    val pageIndicatorStyle: PageIndicatorStyle = PageIndicatorStyle.PILL,
    val homeLocked: Boolean = false,

    val drawerMode: DrawerMode = DrawerMode.VERTICAL,
    val drawerColumns: Int = 4,
    val showDrawerSearchBar: Boolean = true,
    val showAZSidebar: Boolean = true,
    val showFrequentApps: Boolean = true,
    val showRecentApps: Boolean = true,
    val drawerLabels: Boolean = true,
    val drawerBackgroundOpacity: Float = 0.86f,

    val dockEnabled: Boolean = true,
    val dockPages: Int = 1,
    val dockColumns: Int = 4,
    val showDockLabels: Boolean = false,
    val dockBackgroundEnabled: Boolean = true,
    val dockOpacity: Float = 0.74f,

    val folderLayout: FolderLayoutMode = FolderLayoutMode.GRID,
    val folderAutoClose: Boolean = true,

    val iconPackPackage: String? = null,
    val iconShape: IconShape = IconShape.SQUIRCLE,
    val monochromeThemedIcons: Boolean = false,
    val labelSizeSp: Int = 11,

    val widgetCornerRadiusDp: Int = 20,
    val widgetBackgroundOpacity: Float = 0.45f,
    val widgetPaddingDp: Int = 6,

    val swipeUpAction: GestureAction = GestureAction.OPEN_DRAWER,
    val swipeDownAction: GestureAction = GestureAction.OPEN_SEARCH,
    val doubleTapAction: GestureAction = GestureAction.TOGGLE_HOME_LOCK,
    val pinchInAction: GestureAction = GestureAction.OPEN_SETTINGS,
    val pinchOutAction: GestureAction = GestureAction.NONE,
    val twoFingerSwipeUpAction: GestureAction = GestureAction.OPEN_SETTINGS,
    val twoFingerSwipeDownAction: GestureAction = GestureAction.EXPAND_NOTIFICATIONS,
    val gestureSensitivity: Float = 1.0f,

    val badgesEnabled: Boolean = true,
    val badgeStyle: BadgeStyle = BadgeStyle.COUNT,
    val badgeColorArgb: Long = 0xFFE2E8F0L,
    val badgeScale: Float = 1.0f,
    val showMediaCard: Boolean = true,

    val searchProvider: SearchProvider = SearchProvider.DUCKDUCKGO,
    val searchContactsEnabled: Boolean = true,
    val searchCalculatorEnabled: Boolean = true,
    val searchUnitConverterEnabled: Boolean = true,
    val searchSaveHistory: Boolean = true,

    val pageTransition: PageTransitionType = PageTransitionType.SPATIAL_DEPTH,
    val animationSpeed: Float = 1.0f,
    val gyroParallaxEnabled: Boolean = false,
    val appLaunchZoomAnimation: Boolean = true,

    val performanceMode: PerformanceMode = PerformanceMode.BALANCED,
    val followSystemBatterySaver: Boolean = true,
    val enableGlassBlur: Boolean = true,
    val glassOpacity: Float = 0.72f,
    val reducedMotion: Boolean = false,
    val highContrast: Boolean = false,
    val fontScale: Float = 1.0f,
    val hapticFeedback: Boolean = true
)

private val Context.aliumSettingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "alium_settings"
)

class SettingsRepository(private val context: Context) {

    private val dataStore: DataStore<Preferences>
        get() = context.aliumSettingsDataStore

    val settingsFlow: Flow<AliumSettings> = dataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences()) else throw exception
        }
        .map { prefs ->
            AliumSettings(
                themeMode = parseEnum(prefs[KEY_THEME_MODE], ThemeMode.SYSTEM),
                themePreset = parseEnum(prefs[KEY_THEME_PRESET], ThemePreset.OBSIDIAN_GLASS),
                accentColorArgb = prefs[KEY_ACCENT_COLOR_ARGB] ?: 0xFFE2E8F0L,
                useWallpaperAccent = prefs[KEY_USE_WALLPAPER_ACCENT] ?: true,
                scheduledThemeEnabled = prefs[KEY_SCHEDULED_THEME] ?: false,
                darkStartHour = (prefs[KEY_DARK_START_HOUR] ?: 19).coerceIn(0, 23),
                darkEndHour = (prefs[KEY_DARK_END_HOUR] ?: 7).coerceIn(0, 23),

                customWallpaperUri = prefs[KEY_CUSTOM_WALLPAPER_URI],
                wallpaperBlurDp = (prefs[KEY_WALLPAPER_BLUR_DP] ?: 0).coerceIn(0, 25),
                wallpaperDimAlpha = (prefs[KEY_WALLPAPER_DIM_ALPHA] ?: 0.28f).coerceIn(0f, 0.75f),
                wallpaperParallax = prefs[KEY_WALLPAPER_PARALLAX] ?: true,

                gridColumns = (prefs[KEY_GRID_COLUMNS] ?: 4).coerceIn(3, 8),
                gridRows = (prefs[KEY_GRID_ROWS] ?: 5).coerceIn(4, 10),
                showHomeLabels = prefs[KEY_SHOW_HOME_LABELS] ?: true,
                iconSizeDp = (prefs[KEY_ICON_SIZE_DP] ?: 56).coerceIn(36, 80),
                gridHorizontalPaddingDp = (prefs[KEY_GRID_PADDING_DP] ?: 12).coerceIn(4, 24),
                infinitePageScroll = prefs[KEY_INFINITE_SCROLL] ?: false,
                pageIndicatorStyle = parseEnum(prefs[KEY_PAGE_INDICATOR], PageIndicatorStyle.PILL),
                homeLocked = prefs[KEY_HOME_LOCKED] ?: false,

                drawerMode = parseEnum(prefs[KEY_DRAWER_MODE], DrawerMode.VERTICAL),
                drawerColumns = (prefs[KEY_DRAWER_COLUMNS] ?: 4).coerceIn(3, 7),
                showDrawerSearchBar = prefs[KEY_SHOW_DRAWER_SEARCH] ?: true,
                showAZSidebar = prefs[KEY_SHOW_AZ_SIDEBAR] ?: true,
                showFrequentApps = prefs[KEY_SHOW_FREQUENT_APPS] ?: true,
                showRecentApps = prefs[KEY_SHOW_RECENT_APPS] ?: true,
                drawerLabels = prefs[KEY_DRAWER_LABELS] ?: true,
                drawerBackgroundOpacity = (prefs[KEY_DRAWER_OPACITY] ?: 0.86f).coerceIn(0.35f, 0.96f),

                dockEnabled = prefs[KEY_DOCK_ENABLED] ?: true,
                dockPages = (prefs[KEY_DOCK_PAGES] ?: 1).coerceIn(1, 3),
                dockColumns = (prefs[KEY_DOCK_COLUMNS] ?: 4).coerceIn(3, 7),
                showDockLabels = prefs[KEY_SHOW_DOCK_LABELS] ?: false,
                dockBackgroundEnabled = prefs[KEY_DOCK_BG_ENABLED] ?: true,
                dockOpacity = (prefs[KEY_DOCK_OPACITY] ?: 0.74f).coerceIn(0.25f, 0.95f),

                folderLayout = parseEnum(prefs[KEY_FOLDER_LAYOUT], FolderLayoutMode.GRID),
                folderAutoClose = prefs[KEY_FOLDER_AUTO_CLOSE] ?: true,

                iconPackPackage = prefs[KEY_ICON_PACK_PACKAGE]?.takeIf { it.isNotBlank() },
                iconShape = parseEnum(prefs[KEY_ICON_SHAPE], IconShape.SQUIRCLE),
                monochromeThemedIcons = prefs[KEY_MONOCHROME_ICONS] ?: false,
                labelSizeSp = (prefs[KEY_LABEL_SIZE_SP] ?: 11).coerceIn(9, 15),

                widgetCornerRadiusDp = (prefs[KEY_WIDGET_RADIUS_DP] ?: 20).coerceIn(8, 28),
                widgetBackgroundOpacity = (prefs[KEY_WIDGET_OPACITY] ?: 0.45f).coerceIn(0f, 0.9f),
                widgetPaddingDp = (prefs[KEY_WIDGET_PADDING_DP] ?: 6).coerceIn(2, 16),

                swipeUpAction = parseEnum(prefs[KEY_SWIPE_UP], GestureAction.OPEN_DRAWER),
                swipeDownAction = parseEnum(prefs[KEY_SWIPE_DOWN], GestureAction.OPEN_SEARCH),
                doubleTapAction = parseEnum(prefs[KEY_DOUBLE_TAP], GestureAction.TOGGLE_HOME_LOCK),
                pinchInAction = parseEnum(prefs[KEY_PINCH_IN], GestureAction.OPEN_SETTINGS),
                pinchOutAction = parseEnum(prefs[KEY_PINCH_OUT], GestureAction.NONE),
                twoFingerSwipeUpAction = parseEnum(prefs[KEY_TWO_FINGER_UP], GestureAction.OPEN_SETTINGS),
                twoFingerSwipeDownAction = parseEnum(prefs[KEY_TWO_FINGER_DOWN], GestureAction.EXPAND_NOTIFICATIONS),
                gestureSensitivity = (prefs[KEY_GESTURE_SENSITIVITY] ?: 1.0f).coerceIn(0.5f, 1.8f),

                badgesEnabled = prefs[KEY_BADGES_ENABLED] ?: true,
                badgeStyle = parseEnum(prefs[KEY_BADGE_STYLE], BadgeStyle.COUNT),
                badgeColorArgb = prefs[KEY_BADGE_COLOR_ARGB] ?: 0xFFE2E8F0L,
                badgeScale = (prefs[KEY_BADGE_SCALE] ?: 1.0f).coerceIn(0.75f, 1.4f),
                showMediaCard = prefs[KEY_SHOW_MEDIA_CARD] ?: true,

                searchProvider = parseEnum(prefs[KEY_SEARCH_PROVIDER], SearchProvider.DUCKDUCKGO),
                searchContactsEnabled = prefs[KEY_SEARCH_CONTACTS] ?: true,
                searchCalculatorEnabled = prefs[KEY_SEARCH_CALC] ?: true,
                searchUnitConverterEnabled = prefs[KEY_SEARCH_UNITS] ?: true,
                searchSaveHistory = prefs[KEY_SEARCH_HISTORY] ?: true,

                pageTransition = parseEnum(prefs[KEY_PAGE_TRANSITION], PageTransitionType.SPATIAL_DEPTH),
                animationSpeed = (prefs[KEY_ANIMATION_SPEED] ?: 1.0f).coerceIn(0.5f, 2.0f),
                gyroParallaxEnabled = prefs[KEY_GYRO_PARALLAX] ?: false,
                appLaunchZoomAnimation = prefs[KEY_APP_LAUNCH_ZOOM] ?: true,

                performanceMode = parseEnum(prefs[KEY_PERFORMANCE_MODE], PerformanceMode.BALANCED),
                followSystemBatterySaver = prefs[KEY_FOLLOW_BATTERY_SAVER] ?: true,
                enableGlassBlur = prefs[KEY_ENABLE_GLASS_BLUR] ?: true,
                glassOpacity = (prefs[KEY_GLASS_OPACITY] ?: 0.72f).coerceIn(0.25f, 0.95f),
                reducedMotion = prefs[KEY_REDUCED_MOTION] ?: false,
                highContrast = prefs[KEY_HIGH_CONTRAST] ?: false,
                fontScale = (prefs[KEY_FONT_SCALE] ?: 1.0f).coerceIn(0.85f, 1.35f),
                hapticFeedback = prefs[KEY_HAPTIC_FEEDBACK] ?: true
            )
        }

    suspend fun updateSettings(transform: (AliumSettings) -> AliumSettings) {
        dataStore.edit { prefs ->
            val current = mapPrefs(prefs)
            val updated = transform(current)
            writeAll(prefs, updated)
        }
    }

    suspend fun applySettingsSnapshot(settings: AliumSettings) {
        dataStore.edit { prefs ->
            writeAll(prefs, settings)
        }
    }

    suspend fun resetToDefaults() {
        dataStore.edit { prefs ->
            prefs.clear()
        }
    }

    suspend fun setThemeMode(mode: ThemeMode) = updateSettings { it.copy(themeMode = mode) }
    suspend fun setThemePreset(preset: ThemePreset) = updateSettings {
        val (opacity, accent) = when (preset) {
            ThemePreset.OBSIDIAN_GLASS -> 0.72f to 0xFFE2E8F0L
            ThemePreset.SILVER_FROST -> 0.80f to 0xFFC8D0DCL
            ThemePreset.AMOLED_PURE -> 0.92f to 0xFFF8FAFC
            ThemePreset.MIDNIGHT_STEEL -> 0.68f to 0xFF94A3B8L
        }
        it.copy(themePreset = preset, glassOpacity = opacity, accentColorArgb = accent)
    }
    suspend fun setPerformanceMode(mode: PerformanceMode) = updateSettings { it.copy(performanceMode = mode) }
    suspend fun setGridDimensions(columns: Int, rows: Int) = updateSettings {
        it.copy(gridColumns = columns.coerceIn(3, 8), gridRows = rows.coerceIn(4, 10))
    }
    suspend fun setHomeLocked(locked: Boolean) = updateSettings { it.copy(homeLocked = locked) }
    suspend fun setDockEnabled(enabled: Boolean) = updateSettings { it.copy(dockEnabled = enabled) }
    suspend fun setEnableGlassBlur(enabled: Boolean) = updateSettings { it.copy(enableGlassBlur = enabled) }
    suspend fun setReducedMotion(enabled: Boolean) = updateSettings { it.copy(reducedMotion = enabled) }

    private fun mapPrefs(prefs: Preferences): AliumSettings = AliumSettings(
        themeMode = parseEnum(prefs[KEY_THEME_MODE], ThemeMode.SYSTEM),
        themePreset = parseEnum(prefs[KEY_THEME_PRESET], ThemePreset.OBSIDIAN_GLASS),
        accentColorArgb = prefs[KEY_ACCENT_COLOR_ARGB] ?: 0xFFE2E8F0L,
        useWallpaperAccent = prefs[KEY_USE_WALLPAPER_ACCENT] ?: true,
        scheduledThemeEnabled = prefs[KEY_SCHEDULED_THEME] ?: false,
        darkStartHour = (prefs[KEY_DARK_START_HOUR] ?: 19).coerceIn(0, 23),
        darkEndHour = (prefs[KEY_DARK_END_HOUR] ?: 7).coerceIn(0, 23),
        customWallpaperUri = prefs[KEY_CUSTOM_WALLPAPER_URI],
        wallpaperBlurDp = (prefs[KEY_WALLPAPER_BLUR_DP] ?: 0).coerceIn(0, 25),
        wallpaperDimAlpha = (prefs[KEY_WALLPAPER_DIM_ALPHA] ?: 0.28f).coerceIn(0f, 0.75f),
        wallpaperParallax = prefs[KEY_WALLPAPER_PARALLAX] ?: true,
        gridColumns = (prefs[KEY_GRID_COLUMNS] ?: 4).coerceIn(3, 8),
        gridRows = (prefs[KEY_GRID_ROWS] ?: 5).coerceIn(4, 10),
        showHomeLabels = prefs[KEY_SHOW_HOME_LABELS] ?: true,
        iconSizeDp = (prefs[KEY_ICON_SIZE_DP] ?: 56).coerceIn(36, 80),
        gridHorizontalPaddingDp = (prefs[KEY_GRID_PADDING_DP] ?: 12).coerceIn(4, 24),
        infinitePageScroll = prefs[KEY_INFINITE_SCROLL] ?: false,
        pageIndicatorStyle = parseEnum(prefs[KEY_PAGE_INDICATOR], PageIndicatorStyle.PILL),
        homeLocked = prefs[KEY_HOME_LOCKED] ?: false,
        drawerMode = parseEnum(prefs[KEY_DRAWER_MODE], DrawerMode.VERTICAL),
        drawerColumns = (prefs[KEY_DRAWER_COLUMNS] ?: 4).coerceIn(3, 7),
        showDrawerSearchBar = prefs[KEY_SHOW_DRAWER_SEARCH] ?: true,
        showAZSidebar = prefs[KEY_SHOW_AZ_SIDEBAR] ?: true,
        showFrequentApps = prefs[KEY_SHOW_FREQUENT_APPS] ?: true,
        showRecentApps = prefs[KEY_SHOW_RECENT_APPS] ?: true,
        drawerLabels = prefs[KEY_DRAWER_LABELS] ?: true,
        drawerBackgroundOpacity = (prefs[KEY_DRAWER_OPACITY] ?: 0.86f).coerceIn(0.35f, 0.96f),
        dockEnabled = prefs[KEY_DOCK_ENABLED] ?: true,
        dockPages = (prefs[KEY_DOCK_PAGES] ?: 1).coerceIn(1, 3),
        dockColumns = (prefs[KEY_DOCK_COLUMNS] ?: 4).coerceIn(3, 7),
        showDockLabels = prefs[KEY_SHOW_DOCK_LABELS] ?: false,
        dockBackgroundEnabled = prefs[KEY_DOCK_BG_ENABLED] ?: true,
        dockOpacity = (prefs[KEY_DOCK_OPACITY] ?: 0.74f).coerceIn(0.25f, 0.95f),
        folderLayout = parseEnum(prefs[KEY_FOLDER_LAYOUT], FolderLayoutMode.GRID),
        folderAutoClose = prefs[KEY_FOLDER_AUTO_CLOSE] ?: true,
        iconPackPackage = prefs[KEY_ICON_PACK_PACKAGE]?.takeIf { it.isNotBlank() },
        iconShape = parseEnum(prefs[KEY_ICON_SHAPE], IconShape.SQUIRCLE),
        monochromeThemedIcons = prefs[KEY_MONOCHROME_ICONS] ?: false,
        labelSizeSp = (prefs[KEY_LABEL_SIZE_SP] ?: 11).coerceIn(9, 15),
        widgetCornerRadiusDp = (prefs[KEY_WIDGET_RADIUS_DP] ?: 20).coerceIn(8, 28),
        widgetBackgroundOpacity = (prefs[KEY_WIDGET_OPACITY] ?: 0.45f).coerceIn(0f, 0.9f),
        widgetPaddingDp = (prefs[KEY_WIDGET_PADDING_DP] ?: 6).coerceIn(2, 16),
        swipeUpAction = parseEnum(prefs[KEY_SWIPE_UP], GestureAction.OPEN_DRAWER),
        swipeDownAction = parseEnum(prefs[KEY_SWIPE_DOWN], GestureAction.OPEN_SEARCH),
        doubleTapAction = parseEnum(prefs[KEY_DOUBLE_TAP], GestureAction.TOGGLE_HOME_LOCK),
        pinchInAction = parseEnum(prefs[KEY_PINCH_IN], GestureAction.OPEN_SETTINGS),
        pinchOutAction = parseEnum(prefs[KEY_PINCH_OUT], GestureAction.NONE),
        twoFingerSwipeUpAction = parseEnum(prefs[KEY_TWO_FINGER_UP], GestureAction.OPEN_SETTINGS),
        twoFingerSwipeDownAction = parseEnum(prefs[KEY_TWO_FINGER_DOWN], GestureAction.EXPAND_NOTIFICATIONS),
        gestureSensitivity = (prefs[KEY_GESTURE_SENSITIVITY] ?: 1.0f).coerceIn(0.5f, 1.8f),
        badgesEnabled = prefs[KEY_BADGES_ENABLED] ?: true,
        badgeStyle = parseEnum(prefs[KEY_BADGE_STYLE], BadgeStyle.COUNT),
        badgeColorArgb = prefs[KEY_BADGE_COLOR_ARGB] ?: 0xFFE2E8F0L,
        badgeScale = (prefs[KEY_BADGE_SCALE] ?: 1.0f).coerceIn(0.75f, 1.4f),
        showMediaCard = prefs[KEY_SHOW_MEDIA_CARD] ?: true,
        searchProvider = parseEnum(prefs[KEY_SEARCH_PROVIDER], SearchProvider.DUCKDUCKGO),
        searchContactsEnabled = prefs[KEY_SEARCH_CONTACTS] ?: true,
        searchCalculatorEnabled = prefs[KEY_SEARCH_CALC] ?: true,
        searchUnitConverterEnabled = prefs[KEY_SEARCH_UNITS] ?: true,
        searchSaveHistory = prefs[KEY_SEARCH_HISTORY] ?: true,
        pageTransition = parseEnum(prefs[KEY_PAGE_TRANSITION], PageTransitionType.SPATIAL_DEPTH),
        animationSpeed = (prefs[KEY_ANIMATION_SPEED] ?: 1.0f).coerceIn(0.5f, 2.0f),
        gyroParallaxEnabled = prefs[KEY_GYRO_PARALLAX] ?: false,
        appLaunchZoomAnimation = prefs[KEY_APP_LAUNCH_ZOOM] ?: true,
        performanceMode = parseEnum(prefs[KEY_PERFORMANCE_MODE], PerformanceMode.BALANCED),
        followSystemBatterySaver = prefs[KEY_FOLLOW_BATTERY_SAVER] ?: true,
        enableGlassBlur = prefs[KEY_ENABLE_GLASS_BLUR] ?: true,
        glassOpacity = (prefs[KEY_GLASS_OPACITY] ?: 0.72f).coerceIn(0.25f, 0.95f),
        reducedMotion = prefs[KEY_REDUCED_MOTION] ?: false,
        highContrast = prefs[KEY_HIGH_CONTRAST] ?: false,
        fontScale = (prefs[KEY_FONT_SCALE] ?: 1.0f).coerceIn(0.85f, 1.35f),
        hapticFeedback = prefs[KEY_HAPTIC_FEEDBACK] ?: true
    )

    private fun writeAll(prefs: androidx.datastore.preferences.core.MutablePreferences, s: AliumSettings) {
        prefs[KEY_THEME_MODE] = s.themeMode.name
        prefs[KEY_THEME_PRESET] = s.themePreset.name
        prefs[KEY_ACCENT_COLOR_ARGB] = s.accentColorArgb
        prefs[KEY_USE_WALLPAPER_ACCENT] = s.useWallpaperAccent
        prefs[KEY_SCHEDULED_THEME] = s.scheduledThemeEnabled
        prefs[KEY_DARK_START_HOUR] = s.darkStartHour.coerceIn(0, 23)
        prefs[KEY_DARK_END_HOUR] = s.darkEndHour.coerceIn(0, 23)
        if (s.customWallpaperUri.isNullOrBlank()) {
            prefs.remove(KEY_CUSTOM_WALLPAPER_URI)
        } else {
            prefs[KEY_CUSTOM_WALLPAPER_URI] = s.customWallpaperUri
        }
        prefs[KEY_WALLPAPER_BLUR_DP] = s.wallpaperBlurDp.coerceIn(0, 25)
        prefs[KEY_WALLPAPER_DIM_ALPHA] = s.wallpaperDimAlpha.coerceIn(0f, 0.75f)
        prefs[KEY_WALLPAPER_PARALLAX] = s.wallpaperParallax
        prefs[KEY_GRID_COLUMNS] = s.gridColumns.coerceIn(3, 8)
        prefs[KEY_GRID_ROWS] = s.gridRows.coerceIn(4, 10)
        prefs[KEY_SHOW_HOME_LABELS] = s.showHomeLabels
        prefs[KEY_ICON_SIZE_DP] = s.iconSizeDp.coerceIn(36, 80)
        prefs[KEY_GRID_PADDING_DP] = s.gridHorizontalPaddingDp.coerceIn(4, 24)
        prefs[KEY_INFINITE_SCROLL] = s.infinitePageScroll
        prefs[KEY_PAGE_INDICATOR] = s.pageIndicatorStyle.name
        prefs[KEY_HOME_LOCKED] = s.homeLocked
        prefs[KEY_DRAWER_MODE] = s.drawerMode.name
        prefs[KEY_DRAWER_COLUMNS] = s.drawerColumns.coerceIn(3, 7)
        prefs[KEY_SHOW_DRAWER_SEARCH] = s.showDrawerSearchBar
        prefs[KEY_SHOW_AZ_SIDEBAR] = s.showAZSidebar
        prefs[KEY_SHOW_FREQUENT_APPS] = s.showFrequentApps
        prefs[KEY_SHOW_RECENT_APPS] = s.showRecentApps
        prefs[KEY_DRAWER_LABELS] = s.drawerLabels
        prefs[KEY_DRAWER_OPACITY] = s.drawerBackgroundOpacity.coerceIn(0.35f, 0.96f)
        prefs[KEY_DOCK_ENABLED] = s.dockEnabled
        prefs[KEY_DOCK_PAGES] = s.dockPages.coerceIn(1, 3)
        prefs[KEY_DOCK_COLUMNS] = s.dockColumns.coerceIn(3, 7)
        prefs[KEY_SHOW_DOCK_LABELS] = s.showDockLabels
        prefs[KEY_DOCK_BG_ENABLED] = s.dockBackgroundEnabled
        prefs[KEY_DOCK_OPACITY] = s.dockOpacity.coerceIn(0.25f, 0.95f)
        prefs[KEY_FOLDER_LAYOUT] = s.folderLayout.name
        prefs[KEY_FOLDER_AUTO_CLOSE] = s.folderAutoClose
        if (s.iconPackPackage.isNullOrBlank()) {
            prefs.remove(KEY_ICON_PACK_PACKAGE)
        } else {
            prefs[KEY_ICON_PACK_PACKAGE] = s.iconPackPackage
        }
        prefs[KEY_ICON_SHAPE] = s.iconShape.name
        prefs[KEY_MONOCHROME_ICONS] = s.monochromeThemedIcons
        prefs[KEY_LABEL_SIZE_SP] = s.labelSizeSp.coerceIn(9, 15)
        prefs[KEY_WIDGET_RADIUS_DP] = s.widgetCornerRadiusDp.coerceIn(8, 28)
        prefs[KEY_WIDGET_OPACITY] = s.widgetBackgroundOpacity.coerceIn(0f, 0.9f)
        prefs[KEY_WIDGET_PADDING_DP] = s.widgetPaddingDp.coerceIn(2, 16)
        prefs[KEY_SWIPE_UP] = s.swipeUpAction.name
        prefs[KEY_SWIPE_DOWN] = s.swipeDownAction.name
        prefs[KEY_DOUBLE_TAP] = s.doubleTapAction.name
        prefs[KEY_PINCH_IN] = s.pinchInAction.name
        prefs[KEY_PINCH_OUT] = s.pinchOutAction.name
        prefs[KEY_TWO_FINGER_UP] = s.twoFingerSwipeUpAction.name
        prefs[KEY_TWO_FINGER_DOWN] = s.twoFingerSwipeDownAction.name
        prefs[KEY_GESTURE_SENSITIVITY] = s.gestureSensitivity.coerceIn(0.5f, 1.8f)
        prefs[KEY_BADGES_ENABLED] = s.badgesEnabled
        prefs[KEY_BADGE_STYLE] = s.badgeStyle.name
        prefs[KEY_BADGE_COLOR_ARGB] = s.badgeColorArgb
        prefs[KEY_BADGE_SCALE] = s.badgeScale.coerceIn(0.75f, 1.4f)
        prefs[KEY_SHOW_MEDIA_CARD] = s.showMediaCard
        prefs[KEY_SEARCH_PROVIDER] = s.searchProvider.name
        prefs[KEY_SEARCH_CONTACTS] = s.searchContactsEnabled
        prefs[KEY_SEARCH_CALC] = s.searchCalculatorEnabled
        prefs[KEY_SEARCH_UNITS] = s.searchUnitConverterEnabled
        prefs[KEY_SEARCH_HISTORY] = s.searchSaveHistory
        prefs[KEY_PAGE_TRANSITION] = s.pageTransition.name
        prefs[KEY_ANIMATION_SPEED] = s.animationSpeed.coerceIn(0.5f, 2.0f)
        prefs[KEY_GYRO_PARALLAX] = s.gyroParallaxEnabled
        prefs[KEY_APP_LAUNCH_ZOOM] = s.appLaunchZoomAnimation
        prefs[KEY_PERFORMANCE_MODE] = s.performanceMode.name
        prefs[KEY_FOLLOW_BATTERY_SAVER] = s.followSystemBatterySaver
        prefs[KEY_ENABLE_GLASS_BLUR] = s.enableGlassBlur
        prefs[KEY_GLASS_OPACITY] = s.glassOpacity.coerceIn(0.25f, 0.95f)
        prefs[KEY_REDUCED_MOTION] = s.reducedMotion
        prefs[KEY_HIGH_CONTRAST] = s.highContrast
        prefs[KEY_FONT_SCALE] = s.fontScale.coerceIn(0.85f, 1.35f)
        prefs[KEY_HAPTIC_FEEDBACK] = s.hapticFeedback
    }

    private inline fun <reified T : Enum<T>> parseEnum(raw: String?, default: T): T {
        if (raw.isNullOrBlank()) return default
        return runCatching { enumValueOf<T>(raw) }.getOrDefault(default)
    }

    companion object {
        private val KEY_THEME_MODE = stringPreferencesKey("theme_mode")
        private val KEY_THEME_PRESET = stringPreferencesKey("theme_preset")
        private val KEY_ACCENT_COLOR_ARGB = longPreferencesKey("accent_color_argb")
        private val KEY_USE_WALLPAPER_ACCENT = booleanPreferencesKey("use_wallpaper_accent")
        private val KEY_SCHEDULED_THEME = booleanPreferencesKey("scheduled_theme")
        private val KEY_DARK_START_HOUR = intPreferencesKey("dark_start_hour")
        private val KEY_DARK_END_HOUR = intPreferencesKey("dark_end_hour")

        private val KEY_CUSTOM_WALLPAPER_URI = stringPreferencesKey("custom_wallpaper_uri")
        private val KEY_WALLPAPER_BLUR_DP = intPreferencesKey("wallpaper_blur_dp")
        private val KEY_WALLPAPER_DIM_ALPHA = floatPreferencesKey("wallpaper_dim_alpha")
        private val KEY_WALLPAPER_PARALLAX = booleanPreferencesKey("wallpaper_parallax")

        private val KEY_GRID_COLUMNS = intPreferencesKey("grid_columns")
        private val KEY_GRID_ROWS = intPreferencesKey("grid_rows")
        private val KEY_SHOW_HOME_LABELS = booleanPreferencesKey("show_home_labels")
        private val KEY_ICON_SIZE_DP = intPreferencesKey("icon_size_dp")
        private val KEY_GRID_PADDING_DP = intPreferencesKey("grid_padding_dp")
        private val KEY_INFINITE_SCROLL = booleanPreferencesKey("infinite_scroll")
        private val KEY_PAGE_INDICATOR = stringPreferencesKey("page_indicator")
        private val KEY_HOME_LOCKED = booleanPreferencesKey("home_locked")

        private val KEY_DRAWER_MODE = stringPreferencesKey("drawer_mode")
        private val KEY_DRAWER_COLUMNS = intPreferencesKey("drawer_columns")
        private val KEY_SHOW_DRAWER_SEARCH = booleanPreferencesKey("show_drawer_search")
        private val KEY_SHOW_AZ_SIDEBAR = booleanPreferencesKey("show_az_sidebar")
        private val KEY_SHOW_FREQUENT_APPS = booleanPreferencesKey("show_frequent_apps")
        private val KEY_SHOW_RECENT_APPS = booleanPreferencesKey("show_recent_apps")
        private val KEY_DRAWER_LABELS = booleanPreferencesKey("drawer_labels")
        private val KEY_DRAWER_OPACITY = floatPreferencesKey("drawer_opacity")

        private val KEY_DOCK_ENABLED = booleanPreferencesKey("dock_enabled")
        private val KEY_DOCK_PAGES = intPreferencesKey("dock_pages")
        private val KEY_DOCK_COLUMNS = intPreferencesKey("dock_columns")
        private val KEY_SHOW_DOCK_LABELS = booleanPreferencesKey("show_dock_labels")
        private val KEY_DOCK_BG_ENABLED = booleanPreferencesKey("dock_bg_enabled")
        private val KEY_DOCK_OPACITY = floatPreferencesKey("dock_opacity")

        private val KEY_FOLDER_LAYOUT = stringPreferencesKey("folder_layout")
        private val KEY_FOLDER_AUTO_CLOSE = booleanPreferencesKey("folder_auto_close")

        private val KEY_ICON_PACK_PACKAGE = stringPreferencesKey("icon_pack_package")
        private val KEY_ICON_SHAPE = stringPreferencesKey("icon_shape")
        private val KEY_MONOCHROME_ICONS = booleanPreferencesKey("monochrome_icons")
        private val KEY_LABEL_SIZE_SP = intPreferencesKey("label_size_sp")

        private val KEY_WIDGET_RADIUS_DP = intPreferencesKey("widget_radius_dp")
        private val KEY_WIDGET_OPACITY = floatPreferencesKey("widget_opacity")
        private val KEY_WIDGET_PADDING_DP = intPreferencesKey("widget_padding_dp")

        private val KEY_SWIPE_UP = stringPreferencesKey("swipe_up_action")
        private val KEY_SWIPE_DOWN = stringPreferencesKey("swipe_down_action")
        private val KEY_DOUBLE_TAP = stringPreferencesKey("double_tap_action")
        private val KEY_PINCH_IN = stringPreferencesKey("pinch_in_action")
        private val KEY_PINCH_OUT = stringPreferencesKey("pinch_out_action")
        private val KEY_TWO_FINGER_UP = stringPreferencesKey("two_finger_up_action")
        private val KEY_TWO_FINGER_DOWN = stringPreferencesKey("two_finger_down_action")
        private val KEY_GESTURE_SENSITIVITY = floatPreferencesKey("gesture_sensitivity")

        private val KEY_BADGES_ENABLED = booleanPreferencesKey("badges_enabled")
        private val KEY_BADGE_STYLE = stringPreferencesKey("badge_style")
        private val KEY_BADGE_COLOR_ARGB = longPreferencesKey("badge_color_argb")
        private val KEY_BADGE_SCALE = floatPreferencesKey("badge_scale")
        private val KEY_SHOW_MEDIA_CARD = booleanPreferencesKey("show_media_card")

        private val KEY_SEARCH_PROVIDER = stringPreferencesKey("search_provider")
        private val KEY_SEARCH_CONTACTS = booleanPreferencesKey("search_contacts")
        private val KEY_SEARCH_CALC = booleanPreferencesKey("search_calc")
        private val KEY_SEARCH_UNITS = booleanPreferencesKey("search_units")
        private val KEY_SEARCH_HISTORY = booleanPreferencesKey("search_history")

        private val KEY_PAGE_TRANSITION = stringPreferencesKey("page_transition")
        private val KEY_ANIMATION_SPEED = floatPreferencesKey("animation_speed")
        private val KEY_GYRO_PARALLAX = booleanPreferencesKey("gyro_parallax")
        private val KEY_APP_LAUNCH_ZOOM = booleanPreferencesKey("app_launch_zoom")

        private val KEY_PERFORMANCE_MODE = stringPreferencesKey("performance_mode")
        private val KEY_FOLLOW_BATTERY_SAVER = booleanPreferencesKey("follow_battery_saver")
        private val KEY_ENABLE_GLASS_BLUR = booleanPreferencesKey("enable_glass_blur")
        private val KEY_GLASS_OPACITY = floatPreferencesKey("glass_opacity")
        private val KEY_REDUCED_MOTION = booleanPreferencesKey("reduced_motion")
        private val KEY_HIGH_CONTRAST = booleanPreferencesKey("high_contrast")
        private val KEY_FONT_SCALE = floatPreferencesKey("font_scale")
        private val KEY_HAPTIC_FEEDBACK = booleanPreferencesKey("haptic_feedback")
    }
}
