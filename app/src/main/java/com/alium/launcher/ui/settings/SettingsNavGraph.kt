package com.alium.launcher.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.AccessibilityNew
import androidx.compose.material.icons.outlined.Animation
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ColorLens
import androidx.compose.material.icons.outlined.Dock
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Gesture
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PrivacyTip
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.Style
import androidx.compose.material.icons.outlined.Wallpaper
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.alium.launcher.BuildConfig
import com.alium.launcher.data.backup.BackupPreview
import com.alium.launcher.data.icons.IconPackInfo
import com.alium.launcher.data.settings.AliumSettings
import com.alium.launcher.data.settings.BadgeStyle
import com.alium.launcher.data.settings.DrawerMode
import com.alium.launcher.data.settings.FolderLayoutMode
import com.alium.launcher.data.settings.GestureAction
import com.alium.launcher.data.settings.IconShape
import com.alium.launcher.data.settings.PageIndicatorStyle
import com.alium.launcher.data.settings.PageTransitionType
import com.alium.launcher.data.settings.PerformanceMode
import com.alium.launcher.data.settings.SearchProvider
import com.alium.launcher.data.settings.ThemeMode
import com.alium.launcher.data.settings.ThemePreset
import com.alium.launcher.ui.components.LiquidGlassOutlinedButton
import com.alium.launcher.ui.components.LiquidGlassSurface
import com.alium.launcher.ui.theme.AliumColors
import com.alium.launcher.ui.theme.LocalAliumGlass
import kotlin.math.roundToInt

enum class SettingsRoute(
    val route: String,
    val title: String,
    val subtitle: String,
    val icon: ImageVector
) {
    ROOT("root", "ALIUM Settings", "All 18 configuration modules", Icons.Outlined.Style),
    HOME_SCREEN("home_screen", "Home Screen", "Grid, icon size, labels, page indicators & lock", Icons.Outlined.GridView),
    APP_DRAWER("app_drawer", "App Drawer", "Vertical/Horizontal, columns, A–Z bar & strips", Icons.Outlined.Apps),
    DOCK("dock", "Dock", "Enable dock, pages, slots & glass opacity", Icons.Outlined.Dock),
    FOLDERS("folders", "Folders", "Grid or list layout & auto-close behavior", Icons.Outlined.FolderOpen),
    ICONS("icons", "Icons", "Icon packs, icon shape, monochrome & label size", Icons.Outlined.Style),
    WIDGETS("widgets", "Widgets", "Widget corner radius, glass backing & picker", Icons.Outlined.Widgets),
    GESTURES("gestures", "Gestures", "Swipes, double-tap, pinch & sensitivity", Icons.Outlined.Gesture),
    NOTIFICATIONS("notifications", "Notifications", "Notification access, dots/counts & media card", Icons.Outlined.NotificationsActive),
    SEARCH("search", "Search", "Search engine, contacts, calculator, units & history", Icons.Outlined.Search),
    ANIMATIONS("animations", "Animations", "Page transitions, speed & gyro parallax", Icons.Outlined.Animation),
    WALLPAPER("wallpaper", "Wallpaper", "Custom wallpaper, blur, dim & parallax", Icons.Outlined.Wallpaper),
    APPEARANCE("appearance", "Appearance", "Dark/Light/Auto, accent color & scheduled theme", Icons.Outlined.ColorLens),
    THEMES("themes", "Themes", "Spatial Liquid Glass curated presets", Icons.Outlined.Palette),
    BACKUP_RESTORE("backup_restore", "Backup & Restore", "Export/Import JSON backups & reset defaults", Icons.Outlined.Backup),
    PERFORMANCE("performance", "Performance", "Balanced, Battery Saver & live blur policy", Icons.Outlined.Speed),
    PRIVACY("privacy", "Privacy", "Permission transparency, cache & search history", Icons.Outlined.PrivacyTip),
    ACCESSIBILITY("accessibility", "Accessibility", "Reduced motion, high contrast, font scale & haptics", Icons.Outlined.AccessibilityNew),
    ABOUT("about", "About ALIUM", "Version, default home status & architecture", Icons.Outlined.Info)
}

@Composable
fun SettingsScreenHost(
    settings: AliumSettings,
    installedIconPacks: List<IconPackInfo>,
    isDefaultLauncher: Boolean,
    notificationAccessGranted: Boolean,
    contactsPermissionGranted: Boolean,
    pendingBackupPreview: BackupPreview?,
    backupStatusMessage: String?,
    onUpdateSettings: ((AliumSettings) -> AliumSettings) -> Unit,
    onSelectThemePreset: (ThemePreset) -> Unit,
    onResetAllSettings: () -> Unit,
    onOpenDefaultHomeChooser: () -> Unit,
    onOpenNotificationAccessSettings: () -> Unit,
    onRequestContactsPermission: () -> Unit,
    onPickCustomWallpaper: () -> Unit,
    onOpenSystemWallpaperPicker: () -> Unit,
    onOpenWidgetPicker: () -> Unit,
    onExportBackup: () -> Unit,
    onPickImportBackup: () -> Unit,
    onConfirmRestoreBackup: () -> Unit,
    onCancelRestoreBackup: () -> Unit,
    onClearBackupStatus: () -> Unit,
    onClearSearchHistory: () -> Unit,
    onClearIconCache: () -> Unit,
    onCloseSettings: () -> Unit
) {
    val glass = LocalAliumGlass.current
    val navController = rememberNavController()
    var showResetConfirm by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AliumColors.Obsidian.copy(alpha = 0.72f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {}
            )
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(10.dp)
    ) {
        LiquidGlassSurface(
            modifier = Modifier.fillMaxSize(),
            shape = RoundedCornerShape(28.dp),
            enableBackdropBlurLayer = true
        ) {
            NavHost(
                navController = navController,
                startDestination = SettingsRoute.ROOT.route,
                modifier = Modifier.fillMaxSize()
            ) {
                composable(SettingsRoute.ROOT.route) {
                    val categories = remember {
                        SettingsRoute.entries.filter { it != SettingsRoute.ROOT }
                    }
                    SettingsPageScaffold(
                        title = "ALIUM Settings",
                        canNavigateBack = false,
                        onBack = onCloseSettings,
                        onClose = onCloseSettings
                    ) {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(categories, key = { it.route }) { route ->
                                SettingActionRow(
                                    icon = route.icon,
                                    title = route.title,
                                    subtitle = route.subtitle,
                                    onClick = { navController.navigate(route.route) }
                                )
                            }
                        }
                    }
                }

                composable(SettingsRoute.HOME_SCREEN.route) {
                    SettingsPageScaffold(
                        title = SettingsRoute.HOME_SCREEN.title,
                        canNavigateBack = true,
                        onBack = { navController.popBackStack() },
                        onClose = onCloseSettings
                    ) {
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            item {
                                SettingSectionCard("Grid & Icons") {
                                    SettingSliderRow(
                                        title = "Grid Columns",
                                        valueLabel = "${settings.gridColumns}",
                                        value = settings.gridColumns.toFloat(),
                                        valueRange = 3f..8f,
                                        steps = 4,
                                        onValueChange = { v ->
                                            onUpdateSettings { it.copy(gridColumns = v.roundToInt().coerceIn(3, 8)) }
                                        }
                                    )
                                    SettingSliderRow(
                                        title = "Grid Rows",
                                        valueLabel = "${settings.gridRows}",
                                        value = settings.gridRows.toFloat(),
                                        valueRange = 4f..10f,
                                        steps = 5,
                                        onValueChange = { v ->
                                            onUpdateSettings { it.copy(gridRows = v.roundToInt().coerceIn(4, 10)) }
                                        }
                                    )
                                    SettingSliderRow(
                                        title = "Icon Size",
                                        valueLabel = "${settings.iconSizeDp} dp",
                                        value = settings.iconSizeDp.toFloat(),
                                        valueRange = 36f..80f,
                                        onValueChange = { v ->
                                            onUpdateSettings { it.copy(iconSizeDp = v.roundToInt().coerceIn(36, 80)) }
                                        }
                                    )
                                    SettingSliderRow(
                                        title = "Horizontal Padding",
                                        valueLabel = "${settings.gridHorizontalPaddingDp} dp",
                                        value = settings.gridHorizontalPaddingDp.toFloat(),
                                        valueRange = 4f..24f,
                                        onValueChange = { v ->
                                            onUpdateSettings { it.copy(gridHorizontalPaddingDp = v.roundToInt().coerceIn(4, 24)) }
                                        }
                                    )
                                }
                            }
                            item {
                                SettingSectionCard("Layout & Controls") {
                                    SettingSwitchRow(
                                        title = "Show App Labels",
                                        checked = settings.showHomeLabels,
                                        onCheckedChange = { c -> onUpdateSettings { it.copy(showHomeLabels = c) } }
                                    )
                                    SettingSwitchRow(
                                        title = "Infinite Page Scroll",
                                        subtitle = "Wrap cleanly from last page back to page 1",
                                        checked = settings.infinitePageScroll,
                                        onCheckedChange = { c -> onUpdateSettings { it.copy(infinitePageScroll = c) } }
                                    )
                                    SettingSwitchRow(
                                        title = "Lock Home Layout",
                                        subtitle = "Prevent accidental drags, edits, or removals",
                                        checked = settings.homeLocked,
                                        onCheckedChange = { c -> onUpdateSettings { it.copy(homeLocked = c) } }
                                    )
                                    SettingChoiceRow(
                                        title = "Page Indicator Style",
                                        options = PageIndicatorStyle.entries.map { it to it.label },
                                        selected = settings.pageIndicatorStyle,
                                        onSelected = { st -> onUpdateSettings { it.copy(pageIndicatorStyle = st) } }
                                    )
                                }
                            }
                        }
                    }
                }

                composable(SettingsRoute.APP_DRAWER.route) {
                    SettingsPageScaffold(
                        title = SettingsRoute.APP_DRAWER.title,
                        canNavigateBack = true,
                        onBack = { navController.popBackStack() },
                        onClose = onCloseSettings
                    ) {
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            item {
                                SettingSectionCard("Drawer Layout") {
                                    SettingChoiceRow(
                                        title = "Scroll Orientation",
                                        options = DrawerMode.entries.map { it to it.label },
                                        selected = settings.drawerMode,
                                        onSelected = { mode -> onUpdateSettings { it.copy(drawerMode = mode) } }
                                    )
                                    SettingSliderRow(
                                        title = "Drawer Columns",
                                        valueLabel = "${settings.drawerColumns}",
                                        value = settings.drawerColumns.toFloat(),
                                        valueRange = 3f..7f,
                                        steps = 3,
                                        onValueChange = { v ->
                                            onUpdateSettings { it.copy(drawerColumns = v.roundToInt().coerceIn(3, 7)) }
                                        }
                                    )
                                    SettingSliderRow(
                                        title = "Background Opacity",
                                        valueLabel = "${settings.drawerBackgroundOpacity.roundPercent()}%",
                                        value = settings.drawerBackgroundOpacity,
                                        valueRange = 0.35f..0.96f,
                                        onValueChange = { v -> onUpdateSettings { it.copy(drawerBackgroundOpacity = v) } }
                                    )
                                }
                            }
                            item {
                                SettingSectionCard("Drawer Features") {
                                    SettingSwitchRow(
                                        title = "Show Search Bar",
                                        checked = settings.showDrawerSearchBar,
                                        onCheckedChange = { c -> onUpdateSettings { it.copy(showDrawerSearchBar = c) } }
                                    )
                                    SettingSwitchRow(
                                        title = "Show A–Z Fast Scroll Sidebar",
                                        checked = settings.showAZSidebar,
                                        onCheckedChange = { c -> onUpdateSettings { it.copy(showAZSidebar = c) } }
                                    )
                                    SettingSwitchRow(
                                        title = "Show Frequently Used Strip",
                                        checked = settings.showFrequentApps,
                                        onCheckedChange = { c -> onUpdateSettings { it.copy(showFrequentApps = c) } }
                                    )
                                    SettingSwitchRow(
                                        title = "Show Recently Installed Strip",
                                        checked = settings.showRecentApps,
                                        onCheckedChange = { c -> onUpdateSettings { it.copy(showRecentApps = c) } }
                                    )
                                    SettingSwitchRow(
                                        title = "Show App Labels",
                                        checked = settings.drawerLabels,
                                        onCheckedChange = { c -> onUpdateSettings { it.copy(drawerLabels = c) } }
                                    )
                                }
                            }
                        }
                    }
                }

                composable(SettingsRoute.DOCK.route) {
                    SettingsPageScaffold(
                        title = SettingsRoute.DOCK.title,
                        canNavigateBack = true,
                        onBack = { navController.popBackStack() },
                        onClose = onCloseSettings
                    ) {
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            item {
                                SettingSectionCard("Dock Configuration") {
                                    SettingSwitchRow(
                                        title = "Enable Bottom Dock",
                                        checked = settings.dockEnabled,
                                        onCheckedChange = { c -> onUpdateSettings { it.copy(dockEnabled = c) } }
                                    )
                                    SettingSliderRow(
                                        title = "Dock Pages",
                                        valueLabel = "${settings.dockPages}",
                                        value = settings.dockPages.toFloat(),
                                        valueRange = 1f..3f,
                                        steps = 1,
                                        onValueChange = { v -> onUpdateSettings { it.copy(dockPages = v.roundToInt().coerceIn(1, 3)) } }
                                    )
                                    SettingSliderRow(
                                        title = "Dock Icons Per Page",
                                        valueLabel = "${settings.dockColumns}",
                                        value = settings.dockColumns.toFloat(),
                                        valueRange = 3f..7f,
                                        steps = 3,
                                        onValueChange = { v -> onUpdateSettings { it.copy(dockColumns = v.roundToInt().coerceIn(3, 7)) } }
                                    )
                                    SettingSwitchRow(
                                        title = "Show Dock Labels",
                                        checked = settings.showDockLabels,
                                        onCheckedChange = { c -> onUpdateSettings { it.copy(showDockLabels = c) } }
                                    )
                                    SettingSwitchRow(
                                        title = "Glass Dock Background",
                                        checked = settings.dockBackgroundEnabled,
                                        onCheckedChange = { c -> onUpdateSettings { it.copy(dockBackgroundEnabled = c) } }
                                    )
                                    SettingSliderRow(
                                        title = "Dock Glass Opacity",
                                        valueLabel = "${settings.dockOpacity.roundPercent()}%",
                                        value = settings.dockOpacity,
                                        valueRange = 0.25f..0.95f,
                                        onValueChange = { v -> onUpdateSettings { it.copy(dockOpacity = v) } }
                                    )
                                }
                            }
                        }
                    }
                }

                composable(SettingsRoute.FOLDERS.route) {
                    SettingsPageScaffold(
                        title = SettingsRoute.FOLDERS.title,
                        canNavigateBack = true,
                        onBack = { navController.popBackStack() },
                        onClose = onCloseSettings
                    ) {
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            item {
                                SettingSectionCard("Folder Behavior") {
                                    SettingChoiceRow(
                                        title = "Default Folder Layout",
                                        options = FolderLayoutMode.entries.map { it to it.label },
                                        selected = settings.folderLayout,
                                        onSelected = { mode -> onUpdateSettings { it.copy(folderLayout = mode) } }
                                    )
                                    SettingSwitchRow(
                                        title = "Auto-Close Folder on App Launch",
                                        checked = settings.folderAutoClose,
                                        onCheckedChange = { c -> onUpdateSettings { it.copy(folderAutoClose = c) } }
                                    )
                                }
                            }
                        }
                    }
                }

                composable(SettingsRoute.ICONS.route) {
                    SettingsPageScaffold(
                        title = SettingsRoute.ICONS.title,
                        canNavigateBack = true,
                        onBack = { navController.popBackStack() },
                        onClose = onCloseSettings
                    ) {
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            item {
                                SettingSectionCard("Icon Pack") {
                                    val packOptions: List<Pair<String?, String>> = buildList {
                                        add(null to "System Default")
                                        installedIconPacks.forEach { add(it.packageName to it.label) }
                                    }
                                    SettingChoiceRow(
                                        title = "Active Icon Pack (${installedIconPacks.size} found)",
                                        options = packOptions,
                                        selected = settings.iconPackPackage,
                                        onSelected = { pkg ->
                                            onUpdateSettings { it.copy(iconPackPackage = pkg) }
                                            onClearIconCache()
                                        }
                                    )
                                }
                            }
                            item {
                                SettingSectionCard("Shape & Styling") {
                                    SettingChoiceRow(
                                        title = "Adaptive Icon Shape",
                                        options = IconShape.entries.map { it to it.label },
                                        selected = settings.iconShape,
                                        onSelected = { shape ->
                                            onUpdateSettings { it.copy(iconShape = shape) }
                                            onClearIconCache()
                                        }
                                    )
                                    SettingSwitchRow(
                                        title = "Monochrome Silver/Accent Icons",
                                        subtitle = "Applies unified monochrome glass tint across icons",
                                        checked = settings.monochromeThemedIcons,
                                        onCheckedChange = { c ->
                                            onUpdateSettings { it.copy(monochromeThemedIcons = c) }
                                            onClearIconCache()
                                        }
                                    )
                                    SettingSliderRow(
                                        title = "Label Text Size",
                                        valueLabel = "${settings.labelSizeSp} sp",
                                        value = settings.labelSizeSp.toFloat(),
                                        valueRange = 9f..15f,
                                        steps = 5,
                                        onValueChange = { v -> onUpdateSettings { it.copy(labelSizeSp = v.roundToInt().coerceIn(9, 15)) } }
                                    )
                                }
                            }
                        }
                    }
                }

                composable(SettingsRoute.WIDGETS.route) {
                    SettingsPageScaffold(
                        title = SettingsRoute.WIDGETS.title,
                        canNavigateBack = true,
                        onBack = { navController.popBackStack() },
                        onClose = onCloseSettings
                    ) {
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            item {
                                SettingSectionCard("Widget Host Styling") {
                                    SettingSliderRow(
                                        title = "Widget Corner Radius",
                                        valueLabel = "${settings.widgetCornerRadiusDp} dp",
                                        value = settings.widgetCornerRadiusDp.toFloat(),
                                        valueRange = 8f..28f,
                                        onValueChange = { v -> onUpdateSettings { it.copy(widgetCornerRadiusDp = v.roundToInt().coerceIn(8, 28)) } }
                                    )
                                    SettingSliderRow(
                                        title = "Glass Backdrop Opacity",
                                        valueLabel = "${settings.widgetBackgroundOpacity.roundPercent()}%",
                                        value = settings.widgetBackgroundOpacity,
                                        valueRange = 0f..0.9f,
                                        onValueChange = { v -> onUpdateSettings { it.copy(widgetBackgroundOpacity = v) } }
                                    )
                                    SettingSliderRow(
                                        title = "Widget Inner Padding",
                                        valueLabel = "${settings.widgetPaddingDp} dp",
                                        value = settings.widgetPaddingDp.toFloat(),
                                        valueRange = 2f..16f,
                                        onValueChange = { v -> onUpdateSettings { it.copy(widgetPaddingDp = v.roundToInt().coerceIn(2, 16)) } }
                                    )
                                }
                            }
                            item {
                                LiquidGlassOutlinedButton(
                                    onClick = {
                                        onCloseSettings()
                                        onOpenWidgetPicker()
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("Open Android Widget Picker", color = glass.textPrimary)
                                }
                            }
                        }
                    }
                }

                composable(SettingsRoute.GESTURES.route) {
                    SettingsPageScaffold(
                        title = SettingsRoute.GESTURES.title,
                        canNavigateBack = true,
                        onBack = { navController.popBackStack() },
                        onClose = onCloseSettings
                    ) {
                        val actions = GestureAction.entries.map { it to it.label }
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            item {
                                SettingSectionCard("Touch Gestures") {
                                    SettingChoiceRow(
                                        title = "Swipe Up",
                                        options = actions,
                                        selected = settings.swipeUpAction,
                                        onSelected = { a -> onUpdateSettings { it.copy(swipeUpAction = a) } }
                                    )
                                    SettingChoiceRow(
                                        title = "Swipe Down",
                                        options = actions,
                                        selected = settings.swipeDownAction,
                                        onSelected = { a -> onUpdateSettings { it.copy(swipeDownAction = a) } }
                                    )
                                    SettingChoiceRow(
                                        title = "Double Tap Blank Space",
                                        options = actions,
                                        selected = settings.doubleTapAction,
                                        onSelected = { a -> onUpdateSettings { it.copy(doubleTapAction = a) } }
                                    )
                                    SettingChoiceRow(
                                        title = "Pinch In",
                                        options = actions,
                                        selected = settings.pinchInAction,
                                        onSelected = { a -> onUpdateSettings { it.copy(pinchInAction = a) } }
                                    )
                                    SettingChoiceRow(
                                        title = "Pinch Out",
                                        options = actions,
                                        selected = settings.pinchOutAction,
                                        onSelected = { a -> onUpdateSettings { it.copy(pinchOutAction = a) } }
                                    )
                                    SettingChoiceRow(
                                        title = "Two-Finger Swipe Up",
                                        options = actions,
                                        selected = settings.twoFingerSwipeUpAction,
                                        onSelected = { a -> onUpdateSettings { it.copy(twoFingerSwipeUpAction = a) } }
                                    )
                                    SettingChoiceRow(
                                        title = "Two-Finger Swipe Down",
                                        options = actions,
                                        selected = settings.twoFingerSwipeDownAction,
                                        onSelected = { a -> onUpdateSettings { it.copy(twoFingerSwipeDownAction = a) } }
                                    )
                                    SettingSliderRow(
                                        title = "Gesture Sensitivity",
                                        valueLabel = "${(settings.gestureSensitivity * 100f).roundToInt()}%",
                                        value = settings.gestureSensitivity,
                                        valueRange = 0.5f..1.8f,
                                        onValueChange = { v -> onUpdateSettings { it.copy(gestureSensitivity = v) } }
                                    )
                                }
                            }
                        }
                    }
                }

                composable(SettingsRoute.NOTIFICATIONS.route) {
                    SettingsPageScaffold(
                        title = SettingsRoute.NOTIFICATIONS.title,
                        canNavigateBack = true,
                        onBack = { navController.popBackStack() },
                        onClose = onCloseSettings
                    ) {
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            item {
                                SettingSectionCard("Android Notification Access") {
                                    Text(
                                        text = if (notificationAccessGranted) {
                                            "Notification access is active. ALIUM reads active status bar notifications locally to display icon badges and live media controls—no data leaves your device."
                                        } else {
                                            "Grant Notification Access only if you want live unread dots, counts, and the active media control card on your home screen."
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = glass.textSecondary
                                    )
                                    LiquidGlassOutlinedButton(
                                        onClick = onOpenNotificationAccessSettings,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = if (notificationAccessGranted) "Manage Notification Access" else "Enable Notification Access",
                                            color = glass.textPrimary
                                        )
                                    }
                                }
                            }
                            item {
                                SettingSectionCard("Badges & Media") {
                                    SettingSwitchRow(
                                        title = "Show Notification Badges",
                                        checked = settings.badgesEnabled,
                                        onCheckedChange = { c -> onUpdateSettings { it.copy(badgesEnabled = c) } }
                                    )
                                    SettingChoiceRow(
                                        title = "Badge Style",
                                        options = BadgeStyle.entries.map { it to it.label },
                                        selected = settings.badgeStyle,
                                        onSelected = { s -> onUpdateSettings { it.copy(badgeStyle = s) } }
                                    )
                                    SettingColorRow(
                                        title = "Badge Color",
                                        colors = listOf(
                                            0xFFE2E8F0L to "Silver",
                                            0xFFF8FAFCL to "White",
                                            0xFF94A3B8L to "Steel",
                                            0xFFEF4444L to "Crimson"
                                        ),
                                        selectedArgb = settings.badgeColorArgb,
                                        onSelect = { argb -> onUpdateSettings { it.copy(badgeColorArgb = argb) } }
                                    )
                                    SettingSliderRow(
                                        title = "Badge Size Scale",
                                        valueLabel = "${settings.badgeScale.roundPercent()}%",
                                        value = settings.badgeScale,
                                        valueRange = 0.75f..1.4f,
                                        onValueChange = { v -> onUpdateSettings { it.copy(badgeScale = v) } }
                                    )
                                    SettingSwitchRow(
                                        title = "Show Live Media Card on Home",
                                        checked = settings.showMediaCard,
                                        onCheckedChange = { c -> onUpdateSettings { it.copy(showMediaCard = c) } }
                                    )
                                }
                            }
                        }
                    }
                }

                composable(SettingsRoute.SEARCH.route) {
                    SettingsPageScaffold(
                        title = SettingsRoute.SEARCH.title,
                        canNavigateBack = true,
                        onBack = { navController.popBackStack() },
                        onClose = onCloseSettings
                    ) {
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            item {
                                SettingSectionCard("Unified Search Sources") {
                                    SettingChoiceRow(
                                        title = "Web Search Provider",
                                        options = SearchProvider.entries.map { it to it.label },
                                        selected = settings.searchProvider,
                                        onSelected = { p -> onUpdateSettings { it.copy(searchProvider = p) } }
                                    )
                                    SettingSwitchRow(
                                        title = "Search Contacts",
                                        subtitle = if (contactsPermissionGranted) "Contacts permission granted" else "Requires Contacts permission",
                                        checked = settings.searchContactsEnabled,
                                        onCheckedChange = { c -> onUpdateSettings { it.copy(searchContactsEnabled = c) } }
                                    )
                                    if (!contactsPermissionGranted) {
                                        LiquidGlassOutlinedButton(
                                            onClick = onRequestContactsPermission,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text("Grant Contacts Permission", color = glass.textPrimary)
                                        }
                                    }
                                    SettingSwitchRow(
                                        title = "Instant Math Calculator",
                                        checked = settings.searchCalculatorEnabled,
                                        onCheckedChange = { c -> onUpdateSettings { it.copy(searchCalculatorEnabled = c) } }
                                    )
                                    SettingSwitchRow(
                                        title = "Unit Converter",
                                        checked = settings.searchUnitConverterEnabled,
                                        onCheckedChange = { c -> onUpdateSettings { it.copy(searchUnitConverterEnabled = c) } }
                                    )
                                    SettingSwitchRow(
                                        title = "Save Recent Search History",
                                        checked = settings.searchSaveHistory,
                                        onCheckedChange = { c -> onUpdateSettings { it.copy(searchSaveHistory = c) } }
                                    )
                                    LiquidGlassOutlinedButton(
                                        onClick = onClearSearchHistory,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text("Clear Recent Search History", color = glass.textPrimary)
                                    }
                                }
                            }
                        }
                    }
                }

                composable(SettingsRoute.ANIMATIONS.route) {
                    SettingsPageScaffold(
                        title = SettingsRoute.ANIMATIONS.title,
                        canNavigateBack = true,
                        onBack = { navController.popBackStack() },
                        onClose = onCloseSettings
                    ) {
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            item {
                                SettingSectionCard("Motion & 120Hz Transitions") {
                                    SettingChoiceRow(
                                        title = "Home Page Transition",
                                        options = PageTransitionType.entries.map { it to it.label },
                                        selected = settings.pageTransition,
                                        onSelected = { t -> onUpdateSettings { it.copy(pageTransition = t) } }
                                    )
                                    SettingSliderRow(
                                        title = "Animation Speed",
                                        valueLabel = "${(settings.animationSpeed * 100f).roundToInt()}%",
                                        value = settings.animationSpeed,
                                        valueRange = 0.5f..2.0f,
                                        onValueChange = { v -> onUpdateSettings { it.copy(animationSpeed = v) } }
                                    )
                                    SettingSwitchRow(
                                        title = "Gyroscope Spatial Parallax",
                                        subtitle = "Subtle foreground depth tilt (paused automatically in Battery Saver)",
                                        checked = settings.gyroParallaxEnabled,
                                        onCheckedChange = { c -> onUpdateSettings { it.copy(gyroParallaxEnabled = c) } }
                                    )
                                    SettingSwitchRow(
                                        title = "App Launch Spring Feedback",
                                        checked = settings.appLaunchZoomAnimation,
                                        onCheckedChange = { c -> onUpdateSettings { it.copy(appLaunchZoomAnimation = c) } }
                                    )
                                }
                            }
                        }
                    }
                }

                composable(SettingsRoute.WALLPAPER.route) {
                    SettingsPageScaffold(
                        title = SettingsRoute.WALLPAPER.title,
                        canNavigateBack = true,
                        onBack = { navController.popBackStack() },
                        onClose = onCloseSettings
                    ) {
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            item {
                                SettingSectionCard("Wallpaper Source") {
                                    LiquidGlassOutlinedButton(
                                        onClick = onPickCustomWallpaper,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text("Import Custom Wallpaper Image", color = glass.textPrimary)
                                    }
                                    if (!settings.customWallpaperUri.isNullOrBlank()) {
                                        LiquidGlassOutlinedButton(
                                            onClick = { onUpdateSettings { it.copy(customWallpaperUri = null) } },
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text("Clear Custom Wallpaper (Use System Wallpaper)", color = glass.textPrimary)
                                        }
                                    }
                                    LiquidGlassOutlinedButton(
                                        onClick = onOpenSystemWallpaperPicker,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text("Open System Wallpaper Picker", color = glass.textPrimary)
                                    }
                                }
                            }
                            item {
                                SettingSectionCard("Wallpaper Effects") {
                                    SettingSliderRow(
                                        title = "Wallpaper Blur (API 31+)",
                                        valueLabel = "${settings.wallpaperBlurDp} dp",
                                        value = settings.wallpaperBlurDp.toFloat(),
                                        valueRange = 0f..25f,
                                        onValueChange = { v -> onUpdateSettings { it.copy(wallpaperBlurDp = v.roundToInt().coerceIn(0, 25)) } }
                                    )
                                    SettingSliderRow(
                                        title = "Wallpaper Dimming",
                                        valueLabel = "${settings.wallpaperDimAlpha.roundPercent()}%",
                                        value = settings.wallpaperDimAlpha,
                                        valueRange = 0f..0.75f,
                                        onValueChange = { v -> onUpdateSettings { it.copy(wallpaperDimAlpha = v) } }
                                    )
                                    SettingSwitchRow(
                                        title = "Swipe Wallpaper Parallax",
                                        checked = settings.wallpaperParallax,
                                        onCheckedChange = { c -> onUpdateSettings { it.copy(wallpaperParallax = c) } }
                                    )
                                }
                            }
                        }
                    }
                }

                composable(SettingsRoute.APPEARANCE.route) {
                    SettingsPageScaffold(
                        title = SettingsRoute.APPEARANCE.title,
                        canNavigateBack = true,
                        onBack = { navController.popBackStack() },
                        onClose = onCloseSettings
                    ) {
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            item {
                                SettingSectionCard("Theme & Schedule") {
                                    SettingChoiceRow(
                                        title = "Theme Mode",
                                        options = listOf(
                                            ThemeMode.SYSTEM to "System",
                                            ThemeMode.DARK to "Dark",
                                            ThemeMode.LIGHT to "Light"
                                        ),
                                        selected = settings.themeMode,
                                        onSelected = { mode -> onUpdateSettings { it.copy(themeMode = mode) } }
                                    )
                                    SettingSwitchRow(
                                        title = "Scheduled Dark/Light Theme",
                                        checked = settings.scheduledThemeEnabled,
                                        onCheckedChange = { c -> onUpdateSettings { it.copy(scheduledThemeEnabled = c) } }
                                    )
                                    if (settings.scheduledThemeEnabled) {
                                        SettingSliderRow(
                                            title = "Dark Mode Start Hour",
                                            valueLabel = "${settings.darkStartHour}:00",
                                            value = settings.darkStartHour.toFloat(),
                                            valueRange = 0f..23f,
                                            steps = 22,
                                            onValueChange = { v -> onUpdateSettings { it.copy(darkStartHour = v.roundToInt().coerceIn(0, 23)) } }
                                        )
                                        SettingSliderRow(
                                            title = "Dark Mode End Hour",
                                            valueLabel = "${settings.darkEndHour}:00",
                                            value = settings.darkEndHour.toFloat(),
                                            valueRange = 0f..23f,
                                            steps = 22,
                                            onValueChange = { v -> onUpdateSettings { it.copy(darkEndHour = v.roundToInt().coerceIn(0, 23)) } }
                                        )
                                    }
                                }
                            }
                            item {
                                SettingSectionCard("Accent & Glass") {
                                    SettingSwitchRow(
                                        title = "Adaptive Wallpaper Accent",
                                        checked = settings.useWallpaperAccent,
                                        onCheckedChange = { c -> onUpdateSettings { it.copy(useWallpaperAccent = c) } }
                                    )
                                    SettingColorRow(
                                        title = "Manual Accent Color",
                                        colors = listOf(
                                            0xFFE2E8F0L to "Silver",
                                            0xFFF8FAFCL to "Pure",
                                            0xFF94A3B8L to "Steel",
                                            0xFF64748BL to "Slate"
                                        ),
                                        selectedArgb = settings.accentColorArgb,
                                        onSelect = { argb -> onUpdateSettings { it.copy(accentColorArgb = argb) } }
                                    )
                                    SettingSliderRow(
                                        title = "Liquid Glass Opacity",
                                        valueLabel = "${settings.glassOpacity.roundPercent()}%",
                                        value = settings.glassOpacity,
                                        valueRange = 0.25f..0.95f,
                                        onValueChange = { v -> onUpdateSettings { it.copy(glassOpacity = v) } }
                                    )
                                }
                            }
                        }
                    }
                }

                composable(SettingsRoute.THEMES.route) {
                    SettingsPageScaffold(
                        title = SettingsRoute.THEMES.title,
                        canNavigateBack = true,
                        onBack = { navController.popBackStack() },
                        onClose = onCloseSettings
                    ) {
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            item {
                                SettingSectionCard("Liquid Glass Presets") {
                                    SettingChoiceRow(
                                        title = "Choose Theme Preset",
                                        options = ThemePreset.entries.map { it to it.label },
                                        selected = settings.themePreset,
                                        onSelected = onSelectThemePreset
                                    )
                                }
                            }
                        }
                    }
                }

                composable(SettingsRoute.BACKUP_RESTORE.route) {
                    SettingsPageScaffold(
                        title = SettingsRoute.BACKUP_RESTORE.title,
                        canNavigateBack = true,
                        onBack = { navController.popBackStack() },
                        onClose = onCloseSettings
                    ) {
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            item {
                                SettingSectionCard("Local JSON Backup (SAF)") {
                                    LiquidGlassOutlinedButton(
                                        onClick = onExportBackup,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text("Export Backup JSON File", color = glass.textPrimary)
                                    }
                                    LiquidGlassOutlinedButton(
                                        onClick = onPickImportBackup,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text("Import & Restore Backup JSON", color = glass.textPrimary)
                                    }
                                    if (!backupStatusMessage.isNullOrBlank()) {
                                        Text(
                                            text = backupStatusMessage,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = glass.accent
                                        )
                                        TextButton(onClick = onClearBackupStatus) {
                                            Text("Dismiss", color = glass.textSecondary)
                                        }
                                    }
                                }
                            }
                            item {
                                SettingSectionCard("Reset Launcher Settings") {
                                    Text(
                                        text = "Restores all visual, grid, dock, gesture, and theme settings to factory defaults without deleting your apps.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = glass.textSecondary
                                    )
                                    LiquidGlassOutlinedButton(
                                        onClick = { showResetConfirm = true },
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text("Reset All Settings to Defaults", color = glass.textPrimary)
                                    }
                                }
                            }
                        }
                    }
                }

                composable(SettingsRoute.PERFORMANCE.route) {
                    SettingsPageScaffold(
                        title = SettingsRoute.PERFORMANCE.title,
                        canNavigateBack = true,
                        onBack = { navController.popBackStack() },
                        onClose = onCloseSettings
                    ) {
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            item {
                                SettingSectionCard("Power & Blur Engine") {
                                    SettingChoiceRow(
                                        title = "Performance Mode",
                                        options = PerformanceMode.entries.map { it to it.label },
                                        selected = settings.performanceMode,
                                        onSelected = { mode -> onUpdateSettings { it.copy(performanceMode = mode) } }
                                    )
                                    SettingSwitchRow(
                                        title = "Follow System Battery Saver",
                                        subtitle = "Automatically disables live blur & gyro parallax when Battery Saver is active",
                                        checked = settings.followSystemBatterySaver,
                                        onCheckedChange = { c -> onUpdateSettings { it.copy(followSystemBatterySaver = c) } }
                                    )
                                    SettingSwitchRow(
                                        title = "Enable Real Backdrop Blur (Android 12+)",
                                        checked = settings.enableGlassBlur,
                                        onCheckedChange = { c -> onUpdateSettings { it.copy(enableGlassBlur = c) } }
                                    )
                                    LiquidGlassOutlinedButton(
                                        onClick = onClearIconCache,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text("Flush In-Memory Icon Cache", color = glass.textPrimary)
                                    }
                                }
                            }
                        }
                    }
                }

                composable(SettingsRoute.PRIVACY.route) {
                    SettingsPageScaffold(
                        title = SettingsRoute.PRIVACY.title,
                        canNavigateBack = true,
                        onBack = { navController.popBackStack() },
                        onClose = onCloseSettings
                    ) {
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            item {
                                SettingSectionCard("Data & Permissions") {
                                    Text(
                                        text = "ALIUM stores your home layout, app overrides, search history, and backups strictly on-device. No analytics, trackers, or cloud uploads.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = glass.textSecondary
                                    )
                                    SettingSwitchRow(
                                        title = "Include Contacts in Search",
                                        checked = settings.searchContactsEnabled,
                                        onCheckedChange = { c -> onUpdateSettings { it.copy(searchContactsEnabled = c) } }
                                    )
                                    SettingSwitchRow(
                                        title = "Save Local Recent Search History",
                                        checked = settings.searchSaveHistory,
                                        onCheckedChange = { c -> onUpdateSettings { it.copy(searchSaveHistory = c) } }
                                    )
                                    LiquidGlassOutlinedButton(
                                        onClick = onClearSearchHistory,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text("Clear Search History", color = glass.textPrimary)
                                    }
                                }
                            }
                        }
                    }
                }

                composable(SettingsRoute.ACCESSIBILITY.route) {
                    SettingsPageScaffold(
                        title = SettingsRoute.ACCESSIBILITY.title,
                        canNavigateBack = true,
                        onBack = { navController.popBackStack() },
                        onClose = onCloseSettings
                    ) {
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            item {
                                SettingSectionCard("Visual & Tactile Comfort") {
                                    SettingSwitchRow(
                                        title = "Reduced Motion",
                                        subtitle = "Minimizes spring scale and spatial transition motion",
                                        checked = settings.reducedMotion,
                                        onCheckedChange = { c -> onUpdateSettings { it.copy(reducedMotion = c) } }
                                    )
                                    SettingSwitchRow(
                                        title = "High Contrast Glass Borders",
                                        checked = settings.highContrast,
                                        onCheckedChange = { c -> onUpdateSettings { it.copy(highContrast = c) } }
                                    )
                                    SettingSliderRow(
                                        title = "Launcher Font Scale",
                                        valueLabel = "${settings.fontScale.roundPercent()}%",
                                        value = settings.fontScale,
                                        valueRange = 0.85f..1.35f,
                                        onValueChange = { v -> onUpdateSettings { it.copy(fontScale = v) } }
                                    )
                                    SettingSwitchRow(
                                        title = "Haptic Feedback",
                                        checked = settings.hapticFeedback,
                                        onCheckedChange = { c -> onUpdateSettings { it.copy(hapticFeedback = c) } }
                                    )
                                }
                            }
                        }
                    }
                }

                composable(SettingsRoute.ABOUT.route) {
                    SettingsPageScaffold(
                        title = SettingsRoute.ABOUT.title,
                        canNavigateBack = true,
                        onBack = { navController.popBackStack() },
                        onClose = onCloseSettings
                    ) {
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            item {
                                SettingSectionCard("ALIUM Home Launcher") {
                                    Text(
                                        text = "Version ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = glass.textPrimary
                                    )
                                    Text(
                                        text = "Package: ${BuildConfig.APPLICATION_ID}\nSpatial Liquid Glass • Kotlin + Jetpack Compose + Material 3 + Room",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = glass.textSecondary
                                    )
                                    LiquidGlassOutlinedButton(
                                        onClick = onOpenDefaultHomeChooser,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = if (isDefaultLauncher) "ALIUM is Default Home (Change)" else "Set ALIUM as Default Home",
                                            color = glass.textPrimary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (pendingBackupPreview != null) {
        AlertDialog(
            onDismissRequest = onCancelRestoreBackup,
            title = { Text("Restore ALIUM Backup?") },
            text = {
                Text(
                    "Schema v${pendingBackupPreview.schemaVersion} • " +
                        "${pendingBackupPreview.pageCount} pages, " +
                        "${pendingBackupPreview.folderCount} folders, " +
                        "${pendingBackupPreview.itemCount} items.\n\n" +
                        "This replaces your current home layout and settings. Existing widgets cannot transfer OS widget IDs and can be re-added after restore."
                )
            },
            confirmButton = {
                TextButton(onClick = onConfirmRestoreBackup) {
                    Text("Restore")
                }
            },
            dismissButton = {
                TextButton(onClick = onCancelRestoreBackup) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showResetConfirm) {
        AlertDialog(
            onDismissRequest = { showResetConfirm = false },
            title = { Text("Reset All Settings?") },
            text = {
                Text("All ALIUM visual, grid, dock, gesture, and theme settings will return to defaults.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showResetConfirm = false
                        onResetAllSettings()
                    }
                ) {
                    Text("Reset")
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetConfirm = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun SettingsPageScaffold(
    title: String,
    canNavigateBack: Boolean,
    onBack: () -> Unit,
    onClose: () -> Unit,
    content: @Composable () -> Unit
) {
    val glass = LocalAliumGlass.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (canNavigateBack) {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = "Back",
                            tint = glass.textPrimary
                        )
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = glass.textPrimary
                )
            }
            IconButton(onClick = onClose) {
                Icon(Icons.Outlined.Close, contentDescription = "Close Settings", tint = glass.textPrimary)
            }
        }
        Box(modifier = Modifier.weight(1f)) {
            content()
        }
    }
}
