package com.alium.launcher.ui.home

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.net.Uri
import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Redo
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Contrast
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.material.icons.outlined.SkipPrevious
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.alium.launcher.R
import com.alium.launcher.data.apps.AppShortcutItem
import com.alium.launcher.data.apps.IconCache
import com.alium.launcher.data.apps.InstalledApp
import com.alium.launcher.data.db.HomeItemEntity
import com.alium.launcher.data.db.HomePageEntity
import com.alium.launcher.data.icons.IconPackManager
import com.alium.launcher.data.notifications.ActiveMediaInfo
import com.alium.launcher.data.search.ContactSearchResult
import com.alium.launcher.data.settings.GestureAction
import com.alium.launcher.data.settings.PageIndicatorStyle
import com.alium.launcher.data.settings.PageTransitionType
import com.alium.launcher.data.settings.PerformanceMode
import com.alium.launcher.data.settings.ThemeMode
import com.alium.launcher.data.settings.ThemePreset
import com.alium.launcher.data.widgets.AliumWidgetHostManager
import com.alium.launcher.data.widgets.WidgetProviderItem
import com.alium.launcher.domain.gesture.GestureInput
import com.alium.launcher.domain.gesture.RawGestureType
import com.alium.launcher.ui.components.LiquidGlassOutlinedButton
import com.alium.launcher.ui.components.LiquidGlassSurface
import com.alium.launcher.ui.drawer.AppDrawerScreen
import com.alium.launcher.ui.search.UnifiedSearchOverlay
import com.alium.launcher.ui.settings.SettingsScreenHost
import com.alium.launcher.ui.theme.AliumColors
import com.alium.launcher.ui.theme.LocalAliumGlass
import com.alium.launcher.ui.theme.LocalAliumVisualPolicy
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun HomeScreen(
    state: HomeUiState,
    iconCache: IconCache,
    iconPackManager: IconPackManager,
    widgetHostManager: AliumWidgetHostManager,
    pagerState: PagerState,
    realPageCount: Int,
    loadIcon: suspend (String, String) -> ImageBitmap?,
    buildCacheKey: (String) -> String,
    onLaunchHomeItem: (HomeItemEntity) -> Unit,
    onLaunchApp: (componentName: String, packageName: String) -> Unit,
    onLaunchShortcut: (AppShortcutItem) -> Unit,
    onSetDefaultHomeClick: () -> Unit,
    onToggleAllApps: (Boolean) -> Unit,
    onToggleSearch: (Boolean) -> Unit,
    onToggleSettings: (Boolean) -> Unit,
    onToggleHomeMenu: (Boolean) -> Unit,
    onToggleWidgetPicker: (Boolean) -> Unit,
    onCycleThemeMode: () -> Unit,
    onUndoLayout: () -> Unit,
    onRedoLayout: () -> Unit,
    onMoveToHomeCell: (itemId: Long, pageId: Long, cellX: Int, cellY: Int) -> Unit,
    onMoveToDockSlot: (itemId: Long, dockPageIndex: Int, slotX: Int) -> Unit,
    onCancelMoving: () -> Unit,
    onStartMovingItem: (HomeItemEntity) -> Unit,
    onOpenFolder: (Long?) -> Unit,
    onRenameFolder: (Long, String) -> Unit,
    onUpdateFolderAppearance: (Long, String, Long) -> Unit,
    onAddAppToFolder: (InstalledApp, Long) -> Unit,
    onRemoveFromFolderToHome: (HomeItemEntity) -> Unit,
    onDeleteFolder: (Long) -> Unit,
    onToggleEditWidget: (Long?) -> Unit,
    onResizeWidgetBy: (HomeItemEntity, Int, Int) -> Unit,
    onConfigureWidget: (Int) -> Unit,
    onRemoveHomeItem: (Long) -> Unit,
    onSelectWidgetProvider: (WidgetProviderItem) -> Unit,
    onAddPage: () -> Unit,
    onRemovePage: (Long) -> Unit,
    onToggleHomeLock: () -> Unit,
    onOpenContextMenu: (AppActionTarget) -> Unit,
    onDismissContextMenu: () -> Unit,
    onOpenEditAppDialog: (AppActionTarget) -> Unit,
    onDismissEditAppDialog: () -> Unit,
    onSaveAppCustomization: (
        AppActionTarget,
        String?,
        String?,
        Boolean,
        String?,
        String?,
        GestureAction
    ) -> Unit,
    onPickCustomAppIconImage: () -> Unit,
    onResetCustomAppIcon: (AppActionTarget) -> Unit,
    onPinAppToHome: (AppActionTarget) -> Unit,
    onPinShortcutToHome: (AppShortcutItem) -> Unit,
    onToggleHideApp: (AppActionTarget) -> Unit,
    onOpenAppInfo: (String) -> Unit,
    onUninstallApp: (String) -> Unit,
    onGestureInput: (GestureInput) -> Unit,
    onExecuteGestureAction: (GestureAction) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onLaunchAppFromSearch: (InstalledApp) -> Unit,
    onCallContact: (ContactSearchResult) -> Unit,
    onRequestContactsPermission: () -> Unit,
    onWebSearch: (String) -> Unit,
    onClearSearchHistory: () -> Unit,
    onMediaPlayPause: () -> Unit,
    onMediaNext: () -> Unit,
    onMediaPrev: () -> Unit,
    onUpdateSettings: ((com.alium.launcher.data.settings.AliumSettings) -> com.alium.launcher.data.settings.AliumSettings) -> Unit,
    onSelectThemePreset: (ThemePreset) -> Unit,
    onResetAllSettings: () -> Unit,
    onOpenNotificationAccessSettings: () -> Unit,
    onPickCustomWallpaper: () -> Unit,
    onOpenSystemWallpaperPicker: () -> Unit,
    onExportBackup: () -> Unit,
    onPickImportBackup: () -> Unit,
    onConfirmRestoreBackup: () -> Unit,
    onCancelRestoreBackup: () -> Unit,
    onClearIconCache: () -> Unit,
    onDismissStatusMessage: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val glass = LocalAliumGlass.current
    val policy = LocalAliumVisualPolicy.current
    val settings = state.settings
    val scope = rememberCoroutineScope()

    val effectivePages = remember(state.pages) {
        state.pages.ifEmpty { listOf(HomePageEntity(id = 1L, orderIndex = 0, isDefault = true)) }
    }
    val currentRealPageIndex = if (effectivePages.isEmpty()) 0 else pagerState.currentPage % effectivePages.size
    val currentPage = effectivePages[currentRealPageIndex]

    val folderItemsByFolderId = remember(state.allItems) {
        state.allItems
            .filter { it.container == HomeItemEntity.CONTAINER_FOLDER }
            .groupBy { it.folderId }
    }
    val dockItemsByPage = remember(state.allItems) {
        state.allItems
            .filter { it.container == HomeItemEntity.CONTAINER_DOCK }
            .groupBy { it.pageId.toInt().coerceAtLeast(0) }
    }

    // Optional lifecycle-safe gyroscope spatial parallax
    var gyroOffsetX by remember { mutableFloatStateOf(0f) }
    var gyroOffsetY by remember { mutableFloatStateOf(0f) }
    val enableGyro = settings.gyroParallaxEnabled &&
        !policy.reducedMotion &&
        policy.performanceMode != PerformanceMode.BATTERY_SAVER

    DisposableEffect(enableGyro) {
        if (!enableGyro) {
            gyroOffsetX = 0f
            gyroOffsetY = 0f
            onDispose { }
        } else {
            val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
            val sensor = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
            val listener = object : SensorEventListener {
                override fun onSensorChanged(event: SensorEvent) {
                    gyroOffsetX = (event.values[0] * 1.4f).coerceIn(-12f, 12f)
                    gyroOffsetY = ((event.values[1] - 4f) * 1.1f).coerceIn(-12f, 12f)
                }

                override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
            }
            if (sensor != null) {
                sensorManager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI)
            }
            onDispose {
                sensorManager?.unregisterListener(listener)
            }
        }
    }

    val dockPagerState = rememberPagerState(pageCount = { settings.dockPages.coerceIn(1, 3) })

    Box(
        modifier = modifier.fillMaxSize()
    ) {
        // Wallpaper layer (Custom image or transparent over system wallpaper)
        val wallpaperUri = settings.customWallpaperUri
        if (!wallpaperUri.isNullOrBlank()) {
            val parallaxX = if (settings.wallpaperParallax && !policy.reducedMotion) {
                -(pagerState.currentPageOffsetFraction * 24f)
            } else {
                0f
            }
            val blurModifier = if (
                settings.wallpaperBlurDp > 0 &&
                policy.allowLiveBlur &&
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
            ) {
                Modifier.blur(settings.wallpaperBlurDp.dp)
            } else {
                Modifier
            }
            AsyncImage(
                model = Uri.parse(wallpaperUri),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = 1.06f
                        scaleY = 1.06f
                        translationX = parallaxX
                    }
                    .then(blurModifier)
            )
        }

        // Subtle Spatial Liquid Glass scrim
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            AliumColors.Obsidian.copy(alpha = (settings.wallpaperDimAlpha + 0.08f).coerceIn(0f, 0.85f)),
                            AliumColors.DeepSlate.copy(alpha = (settings.wallpaperDimAlpha * 0.65f).coerceIn(0f, 0.7f)),
                            AliumColors.Obsidian.copy(alpha = (settings.wallpaperDimAlpha + 0.14f).coerceIn(0f, 0.9f))
                        )
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .graphicsLayer {
                    translationX = gyroOffsetX
                    translationY = gyroOffsetY
                }
                .padding(horizontal = settings.gridHorizontalPaddingDp.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            HomeTopHeader(
                themeMode = settings.themeMode,
                isDefaultLauncher = state.isDefaultLauncher,
                homeLocked = settings.homeLocked,
                canUndo = state.undoRedo.canUndo,
                canRedo = state.undoRedo.canRedo,
                movingItem = state.movingItem,
                onCancelMoving = onCancelMoving,
                onUndo = onUndoLayout,
                onRedo = onRedoLayout,
                onCycleThemeMode = onCycleThemeMode,
                onOpenSearch = { onToggleSearch(true) },
                onOpenSettings = { onToggleSettings(true) },
                onSetDefaultHomeClick = onSetDefaultHomeClick,
                onOpenAllApps = { onToggleAllApps(true) }
            )

            if (settings.showMediaCard && state.activeMedia != null) {
                Spacer(modifier = Modifier.height(6.dp))
                LiveMediaGlassBar(
                    media = state.activeMedia,
                    onPrev = onMediaPrev,
                    onPlayPause = onMediaPlayPause,
                    onNext = onMediaNext
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Multi-page home workspace with gestures
            var verticalSwipeSum by remember { mutableFloatStateOf(0f) }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .pointerInput(settings, state.movingItem) {
                        detectTransformGestures { _, pan, zoom, _ ->
                            if (state.movingItem != null) return@detectTransformGestures
                            if (zoom <= 0.84f) {
                                onGestureInput(
                                    GestureInput(
                                        type = RawGestureType.PINCH_IN,
                                        pointerCount = 2,
                                        scaleDelta = zoom
                                    )
                                )
                            } else if (zoom >= 1.18f) {
                                onGestureInput(
                                    GestureInput(
                                        type = RawGestureType.PINCH_OUT,
                                        pointerCount = 2,
                                        scaleDelta = zoom
                                    )
                                )
                            } else if (abs(pan.y) > 40f && abs(pan.y) > abs(pan.x)) {
                                // Handled cleanly via single-finger vertical gesture below
                            }
                        }
                    }
                    .pointerInput(settings, state.movingItem, pagerState.isScrollInProgress) {
                        detectDragGestures(
                            onDragStart = { verticalSwipeSum = 0f },
                            onDragEnd = {
                                if (state.movingItem == null && !pagerState.isScrollInProgress) {
                                    if (verticalSwipeSum < -60f) {
                                        onGestureInput(
                                            GestureInput(
                                                type = RawGestureType.SWIPE_UP,
                                                deltaY = verticalSwipeSum
                                            )
                                        )
                                    } else if (verticalSwipeSum > 60f) {
                                        onGestureInput(
                                            GestureInput(
                                                type = RawGestureType.SWIPE_DOWN,
                                                deltaY = verticalSwipeSum
                                            )
                                        )
                                    }
                                }
                                verticalSwipeSum = 0f
                            },
                            onDragCancel = { verticalSwipeSum = 0f },
                            onDrag = { _, dragAmount ->
                                if (abs(dragAmount.y) > abs(dragAmount.x)) {
                                    verticalSwipeSum += dragAmount.y
                                }
                            }
                        )
                    }
                    .pointerInput(settings, state.movingItem) {
                        detectTapGestures(
                            onDoubleTap = {
                                if (state.movingItem == null) {
                                    onGestureInput(GestureInput(type = RawGestureType.DOUBLE_TAP))
                                }
                            },
                            onLongPress = {
                                if (state.movingItem == null && state.editingWidgetId == null) {
                                    onToggleHomeMenu(true)
                                }
                            }
                        )
                    }
            ) {
                if (state.isLoadingApps && state.allItems.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        LiquidGlassSurface(shape = RoundedCornerShape(20.dp)) {
                            Row(
                                modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = glass.accent
                                )
                                Text(
                                    text = stringResource(R.string.loading_apps),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = glass.textPrimary
                                )
                            }
                        }
                    }
                } else {
                    HorizontalPager(
                        state = pagerState,
                        modifier = Modifier.fillMaxSize(),
                        userScrollEnabled = state.movingItem == null
                    ) { virtualIndex ->
                        val pageIdx = virtualIndex % effectivePages.size
                        val pageEntity = effectivePages[pageIdx]
                        val pageItems = remember(state.allItems, pageEntity.id) {
                            state.allItems.filter {
                                it.container == HomeItemEntity.CONTAINER_HOME &&
                                    it.pageId == pageEntity.id
                            }
                        }
                        val pageOffset = (
                            (pagerState.currentPage - virtualIndex) +
                                pagerState.currentPageOffsetFraction
                            ).coerceIn(-1f, 1f)

                        HomeGridPage(
                            pageEntity = pageEntity,
                            pageItems = pageItems,
                            folderItemsByFolderId = folderItemsByFolderId,
                            state = state,
                            iconCache = iconCache,
                            widgetHostManager = widgetHostManager,
                            loadIcon = loadIcon,
                            buildCacheKey = buildCacheKey,
                            onLaunchHomeItem = onLaunchHomeItem,
                            onOpenFolder = onOpenFolder,
                            onOpenContextMenu = onOpenContextMenu,
                            onToggleEditWidget = onToggleEditWidget,
                            onResizeWidgetBy = onResizeWidgetBy,
                            onConfigureWidget = onConfigureWidget,
                            onRemoveHomeItem = onRemoveHomeItem,
                            onMoveToHomeCell = onMoveToHomeCell,
                            onStartMovingItem = onStartMovingItem,
                            onExecuteGestureAction = onExecuteGestureAction,
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    if (!policy.reducedMotion) {
                                        applyPageTransition(
                                            type = settings.pageTransition,
                                            offset = pageOffset,
                                            speed = settings.animationSpeed
                                        )
                                    }
                                }
                        )
                    }
                }
            }

            if (settings.pageIndicatorStyle != PageIndicatorStyle.NONE) {
                Spacer(modifier = Modifier.height(6.dp))
                HomePageIndicatorRow(
                    pageCount = realPageCount.coerceAtLeast(1),
                    currentPage = currentRealPageIndex,
                    style = settings.pageIndicatorStyle,
                    onSelectPage = { idx ->
                        scope.launch {
                            val targetVirtual = if (settings.infinitePageScroll && realPageCount > 1) {
                                val base = pagerState.currentPage - (pagerState.currentPage % realPageCount)
                                base + idx
                            } else {
                                idx
                            }
                            pagerState.animateScrollToPage(targetVirtual)
                        }
                    }
                )
            }

            if (settings.dockEnabled) {
                Spacer(modifier = Modifier.height(8.dp))
                DockContainer(
                    dockPagerState = dockPagerState,
                    dockItemsByPage = dockItemsByPage,
                    folderItemsByFolderId = folderItemsByFolderId,
                    state = state,
                    iconCache = iconCache,
                    loadIcon = loadIcon,
                    buildCacheKey = buildCacheKey,
                    onLaunchHomeItem = onLaunchHomeItem,
                    onOpenFolder = onOpenFolder,
                    onOpenContextMenu = onOpenContextMenu,
                    onMoveToDockSlot = onMoveToDockSlot,
                    onStartMovingItem = onStartMovingItem,
                    onExecuteGestureAction = onExecuteGestureAction
                )
            }
        }

        // Open Folder popup
        val openFolderId = state.openFolderId
        val openFolder = openFolderId?.let { state.folders[it] }
        if (openFolder != null) {
            FolderModalSheet(
                folder = openFolder,
                items = folderItemsByFolderId[openFolder.id].orEmpty().sortedBy { it.customOrder },
                allInstalledApps = state.installedApps,
                badges = state.badges,
                settings = settings,
                iconCache = iconCache,
                loadIcon = loadIcon,
                onLaunchItem = onLaunchHomeItem,
                onRenameFolder = { newTitle -> onRenameFolder(openFolder.id, newTitle) },
                onUpdateFolderAppearance = { layout, bg ->
                    onUpdateFolderAppearance(openFolder.id, layout, bg)
                },
                onAddAppToFolder = { app -> onAddAppToFolder(app, openFolder.id) },
                onRemoveFromFolderToHome = onRemoveFromFolderToHome,
                onDeleteFolder = { onDeleteFolder(openFolder.id) },
                onClose = { onOpenFolder(null) }
            )
        }

        // App Drawer
        AnimatedVisibility(
            visible = state.isAllAppsOpen,
            enter = fadeIn() + slideInVertically { it / 6 },
            exit = fadeOut() + slideOutVertically { it / 6 }
        ) {
            AppDrawerScreen(
                installedApps = state.installedApps,
                overridesMap = state.overrides,
                badges = state.badges,
                settings = settings,
                isLoadingApps = state.isLoadingApps,
                iconCache = iconCache,
                loadIcon = loadIcon,
                buildCacheKey = buildCacheKey,
                onLaunchApp = onLaunchApp,
                onAppLongPress = onOpenContextMenu,
                onOpenSettings = { onToggleSettings(true) },
                onClose = { onToggleAllApps(false) }
            )
        }

        // Unified Search
        AnimatedVisibility(
            visible = state.isSearchOpen,
            enter = fadeIn() + slideInVertically { -it / 8 },
            exit = fadeOut() + slideOutVertically { -it / 8 }
        ) {
            UnifiedSearchOverlay(
                query = state.searchQuery,
                results = state.searchResults,
                recentSearches = state.recentSearches,
                badges = state.badges,
                settings = settings,
                iconCache = iconCache,
                loadIcon = loadIcon,
                onQueryChange = onSearchQueryChange,
                onLaunchApp = onLaunchAppFromSearch,
                onLaunchShortcut = onLaunchShortcut,
                onCallContact = onCallContact,
                onRequestContactsPermission = onRequestContactsPermission,
                onWebSearch = onWebSearch,
                onClearHistory = onClearSearchHistory,
                onClose = { onToggleSearch(false) }
            )
        }

        // Home Canvas Long-Press Menu
        if (state.isHomeMenuOpen) {
            HomeCanvasMenuOverlay(
                homeLocked = settings.homeLocked,
                canRemoveCurrentPage = effectivePages.size > 1,
                onAddWidget = { onToggleWidgetPicker(true) },
                onAddPage = onAddPage,
                onRemoveCurrentPage = { onRemovePage(currentPage.id) },
                onToggleHomeLock = onToggleHomeLock,
                onOpenWallpaperSettings = {
                    onToggleHomeMenu(false)
                    onToggleSettings(true)
                },
                onOpenSettings = {
                    onToggleHomeMenu(false)
                    onToggleSettings(true)
                },
                onDismiss = { onToggleHomeMenu(false) }
            )
        }

        // Widget Picker
        if (state.isWidgetPickerOpen) {
            WidgetPickerSheet(
                widgetHostManager = widgetHostManager,
                onSelectWidget = onSelectWidgetProvider,
                onDismiss = { onToggleWidgetPicker(false) }
            )
        }

        // App Context Menu
        val ctxTarget = state.contextTarget
        if (ctxTarget != null) {
            val isHidden = state.overrides[ctxTarget.componentName]?.isHidden == true
            AppContextMenuOverlay(
                target = ctxTarget,
                shortcuts = state.contextShortcuts,
                isHidden = isHidden,
                onLaunchShortcut = onLaunchShortcut,
                onPinShortcut = onPinShortcutToHome,
                onPinAppToHome = { onPinAppToHome(ctxTarget) },
                onStartMoveMode = ctxTarget.homeItem?.let { item ->
                    { onStartMovingItem(item) }
                },
                onRemoveFromHome = ctxTarget.homeItem?.let { item ->
                    {
                        onRemoveHomeItem(item.id)
                        onDismissContextMenu()
                    }
                },
                onEditApp = { onOpenEditAppDialog(ctxTarget) },
                onToggleHideApp = { onToggleHideApp(ctxTarget) },
                onOpenAppInfo = { onOpenAppInfo(ctxTarget.packageName) },
                onUninstallApp = { onUninstallApp(ctxTarget.packageName) },
                onDismiss = onDismissContextMenu
            )
        }

        // Edit App Icon/Label/Swipe Dialog
        val editTarget = state.editingAppTarget
        if (editTarget != null) {
            EditAppCustomizationDialog(
                target = editTarget,
                existingOverride = state.overrides[editTarget.componentName],
                installedPacks = state.installedIconPacks,
                iconPackManager = iconPackManager,
                onPickCustomImage = onPickCustomAppIconImage,
                onSave = { customLabel, categoryTag, badgesEnabled, packPkg, packDrawable, swipe ->
                    onSaveAppCustomization(
                        editTarget,
                        customLabel,
                        categoryTag,
                        badgesEnabled,
                        packPkg,
                        packDrawable,
                        swipe
                    )
                },
                onResetIcon = { onResetCustomAppIcon(editTarget) },
                onDismiss = onDismissEditAppDialog
            )
        }

        // Full 18-Screen Settings Graph
        if (state.isSettingsOpen) {
            SettingsScreenHost(
                settings = settings,
                installedIconPacks = state.installedIconPacks,
                isDefaultLauncher = state.isDefaultLauncher,
                notificationAccessGranted = state.notificationAccessGranted,
                contactsPermissionGranted = state.contactsPermissionGranted,
                pendingBackupPreview = state.pendingBackupPreview,
                backupStatusMessage = state.statusMessage,
                onUpdateSettings = onUpdateSettings,
                onSelectThemePreset = onSelectThemePreset,
                onResetAllSettings = onResetAllSettings,
                onOpenDefaultHomeChooser = onSetDefaultHomeClick,
                onOpenNotificationAccessSettings = onOpenNotificationAccessSettings,
                onRequestContactsPermission = onRequestContactsPermission,
                onPickCustomWallpaper = onPickCustomWallpaper,
                onOpenSystemWallpaperPicker = onOpenSystemWallpaperPicker,
                onOpenWidgetPicker = { onToggleWidgetPicker(true) },
                onExportBackup = onExportBackup,
                onPickImportBackup = onPickImportBackup,
                onConfirmRestoreBackup = onConfirmRestoreBackup,
                onCancelRestoreBackup = onCancelRestoreBackup,
                onClearBackupStatus = onDismissStatusMessage,
                onClearSearchHistory = onClearSearchHistory,
                onClearIconCache = onClearIconCache,
                onCloseSettings = { onToggleSettings(false) }
            )
        }

        val status = state.statusMessage
        if (!status.isNullOrBlank() && !state.isSettingsOpen) {
            Snackbar(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(16.dp),
                action = {
                    TextButton(onClick = onDismissStatusMessage) {
                        Text(text = stringResource(R.string.close))
                    }
                }
            ) {
                Text(text = status)
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HomeGridPage(
    pageEntity: HomePageEntity,
    pageItems: List<HomeItemEntity>,
    folderItemsByFolderId: Map<Long, List<HomeItemEntity>>,
    state: HomeUiState,
    iconCache: IconCache,
    widgetHostManager: AliumWidgetHostManager,
    loadIcon: suspend (String, String) -> ImageBitmap?,
    buildCacheKey: (String) -> String,
    onLaunchHomeItem: (HomeItemEntity) -> Unit,
    onOpenFolder: (Long?) -> Unit,
    onOpenContextMenu: (AppActionTarget) -> Unit,
    onToggleEditWidget: (Long?) -> Unit,
    onResizeWidgetBy: (HomeItemEntity, Int, Int) -> Unit,
    onConfigureWidget: (Int) -> Unit,
    onRemoveHomeItem: (Long) -> Unit,
    onMoveToHomeCell: (itemId: Long, pageId: Long, cellX: Int, cellY: Int) -> Unit,
    onStartMovingItem: (HomeItemEntity) -> Unit,
    onExecuteGestureAction: (GestureAction) -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalAliumGlass.current
    val settings = state.settings
    val movingItem = state.movingItem

    BoxWithConstraints(modifier = modifier) {
        val cols = settings.gridColumns.coerceAtLeast(1)
        val rows = settings.gridRows.coerceAtLeast(1)
        val cellWidthDp = maxWidth / cols
        val cellHeightDp = maxHeight / rows
        val adaptiveIconSize = (cellHeightDp * 0.54f).coerceIn(36.dp, settings.iconSizeDp.dp)
        val showGridLabels = settings.showHomeLabels && cellHeightDp >= 72.dp

        // Drop-target grid cells when movingItem != null
        if (movingItem != null) {
            for (r in 0 until rows) {
                for (c in 0 until cols) {
                    val isSameSource = movingItem.container == HomeItemEntity.CONTAINER_HOME &&
                        movingItem.pageId == pageEntity.id &&
                        movingItem.cellX == c &&
                        movingItem.cellY == r
                    Box(
                        modifier = Modifier
                            .offset(x = cellWidthDp * c, y = cellHeightDp * r)
                            .size(width = cellWidthDp, height = cellHeightDp)
                            .padding(3.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(
                                if (isSameSource) glass.accent.copy(alpha = 0.25f)
                                else glass.panelBase.copy(alpha = 0.28f)
                            )
                            .border(
                                BorderStroke(
                                    width = 1.dp,
                                    color = if (isSameSource) glass.accent else glass.panelEdge.copy(alpha = 0.65f)
                                ),
                                shape = RoundedCornerShape(16.dp)
                            )
                            .clickable {
                                onMoveToHomeCell(movingItem.id, pageEntity.id, c, r)
                            }
                    )
                }
            }
        }

        for (item in pageItems) {
            val itemW = cellWidthDp * item.spanX.coerceIn(1, cols)
            val itemH = cellHeightDp * item.spanY.coerceIn(1, rows)
            val offsetX = cellWidthDp * item.cellX.coerceIn(0, cols - 1)
            val offsetY = cellHeightDp * item.cellY.coerceIn(0, rows - 1)

            Box(
                modifier = Modifier
                    .offset(x = offsetX, y = offsetY)
                    .size(width = itemW, height = itemH),
                contentAlignment = Alignment.Center
            ) {
                when (item.itemType) {
                    HomeItemEntity.TYPE_WIDGET -> {
                        val isWidgetEditing = state.editingWidgetId == item.id
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .combinedClickable(
                                    onClick = {},
                                    onLongClick = {
                                        onToggleEditWidget(if (isWidgetEditing) null else item.id)
                                    }
                                )
                        ) {
                            WidgetHostTile(
                                item = item,
                                settings = settings,
                                widgetHostManager = widgetHostManager,
                                isEditing = isWidgetEditing,
                                onToggleEdit = { onToggleEditWidget(null) },
                                onResizeBy = { dx, dy -> onResizeWidgetBy(item, dx, dy) },
                                onConfigureWidget = onConfigureWidget,
                                onRemoveWidget = { onRemoveHomeItem(item.id) }
                            )
                        }
                    }

                    HomeItemEntity.TYPE_FOLDER -> {
                        val folder = state.folders[item.folderId]
                        val folderApps = folderItemsByFolderId[item.folderId].orEmpty()
                        val folderBadgeTotal = if (settings.badgesEnabled) {
                            folderApps.sumOf { state.badges[it.packageName]?.count ?: 0 }
                        } else {
                            0
                        }
                        FolderIconTile(
                            title = folder?.title ?: item.label,
                            previewItems = folderApps,
                            iconSize = adaptiveIconSize,
                            showLabel = showGridLabels,
                            hapticEnabled = settings.hapticFeedback,
                            iconCache = iconCache,
                            loadIcon = loadIcon,
                            onGlassSurface = false,
                            iconShape = settings.iconShape,
                            badgeCount = folderBadgeTotal,
                            badgeStyle = settings.badgeStyle,
                            badgeColor = Color(settings.badgeColorArgb),
                            badgeScale = settings.badgeScale,
                            labelSizeSp = settings.labelSizeSp,
                            folderBackgroundColor = folder?.let { Color(it.backgroundArgb) },
                            onClick = {
                                if (movingItem != null && movingItem.id != item.id) {
                                    onMoveToHomeCell(movingItem.id, pageEntity.id, item.cellX, item.cellY)
                                } else {
                                    onOpenFolder(item.folderId)
                                }
                            },
                            onLongClick = {
                                if (!settings.homeLocked) onStartMovingItem(item)
                            }
                        )
                    }

                    else -> {
                        val ov = state.overrides[item.componentName]
                        val displayLabel = ov?.customLabel?.takeIf { it.isNotBlank() } ?: item.label
                        val badgeCount = if (settings.badgesEnabled && (ov?.badgesEnabled != false)) {
                            state.badges[item.packageName]?.count ?: 0
                        } else {
                            0
                        }
                        val swipeAction = GestureAction.entries.firstOrNull { it.name == item.swipeAction }

                        AppIconTile(
                            label = displayLabel,
                            componentName = item.componentName,
                            packageName = item.packageName,
                            iconSize = adaptiveIconSize,
                            showLabel = showGridLabels,
                            hapticEnabled = settings.hapticFeedback,
                            iconCache = iconCache,
                            loadIcon = loadIcon,
                            onGlassSurface = false,
                            iconShape = settings.iconShape,
                            iconCacheKey = buildCacheKey(item.componentName),
                            badgeCount = badgeCount,
                            badgeStyle = settings.badgeStyle,
                            badgeColor = Color(settings.badgeColorArgb),
                            badgeScale = settings.badgeScale,
                            labelSizeSp = settings.labelSizeSp,
                            onClick = {
                                if (movingItem != null && movingItem.id != item.id) {
                                    onMoveToHomeCell(movingItem.id, pageEntity.id, item.cellX, item.cellY)
                                } else {
                                    onLaunchHomeItem(item)
                                }
                            },
                            onLongClick = {
                                onOpenContextMenu(
                                    AppActionTarget(
                                        componentName = item.componentName,
                                        packageName = item.packageName,
                                        label = displayLabel,
                                        homeItem = item,
                                        isFromDrawer = false
                                    )
                                )
                            },
                            onSwipeUp = swipeAction?.takeIf { it != GestureAction.NONE }?.let { act ->
                                { onExecuteGestureAction(act) }
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DockContainer(
    dockPagerState: PagerState,
    dockItemsByPage: Map<Int, List<HomeItemEntity>>,
    folderItemsByFolderId: Map<Long, List<HomeItemEntity>>,
    state: HomeUiState,
    iconCache: IconCache,
    loadIcon: suspend (String, String) -> ImageBitmap?,
    buildCacheKey: (String) -> String,
    onLaunchHomeItem: (HomeItemEntity) -> Unit,
    onOpenFolder: (Long?) -> Unit,
    onOpenContextMenu: (AppActionTarget) -> Unit,
    onMoveToDockSlot: (itemId: Long, dockPageIndex: Int, slotX: Int) -> Unit,
    onStartMovingItem: (HomeItemEntity) -> Unit,
    onExecuteGestureAction: (GestureAction) -> Unit
) {
    val glass = LocalAliumGlass.current
    val settings = state.settings
    val movingItem = state.movingItem

    val dockContent: @Composable () -> Unit = {
        HorizontalPager(
            state = dockPagerState,
            modifier = Modifier.fillMaxWidth()
        ) { dockPageIdx ->
            val slotMap = remember(dockItemsByPage, dockPageIdx) {
                dockItemsByPage[dockPageIdx].orEmpty().associateBy { it.cellX }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                for (slot in 0 until settings.dockColumns) {
                    val dockItem = slotMap[slot]
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .then(
                                if (movingItem != null && movingItem.itemType != HomeItemEntity.TYPE_WIDGET) {
                                    Modifier
                                        .clip(RoundedCornerShape(16.dp))
                                        .border(1.dp, glass.accent.copy(alpha = 0.65f), RoundedCornerShape(16.dp))
                                        .clickable {
                                            onMoveToDockSlot(movingItem.id, dockPageIdx, slot)
                                        }
                                } else {
                                    Modifier
                                }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        if (dockItem != null) {
                            if (dockItem.itemType == HomeItemEntity.TYPE_FOLDER) {
                                val folder = state.folders[dockItem.folderId]
                                val folderApps = folderItemsByFolderId[dockItem.folderId].orEmpty()
                                val badgeTotal = if (settings.badgesEnabled) {
                                    folderApps.sumOf { state.badges[it.packageName]?.count ?: 0 }
                                } else {
                                    0
                                }
                                FolderIconTile(
                                    title = folder?.title ?: dockItem.label,
                                    previewItems = folderApps,
                                    iconSize = (settings.iconSizeDp - 4).coerceIn(36, 56).dp,
                                    showLabel = settings.showDockLabels,
                                    hapticEnabled = settings.hapticFeedback,
                                    iconCache = iconCache,
                                    loadIcon = loadIcon,
                                    onGlassSurface = settings.dockBackgroundEnabled,
                                    iconShape = settings.iconShape,
                                    badgeCount = badgeTotal,
                                    badgeStyle = settings.badgeStyle,
                                    badgeColor = Color(settings.badgeColorArgb),
                                    badgeScale = settings.badgeScale,
                                    labelSizeSp = settings.labelSizeSp,
                                    onClick = {
                                        if (movingItem != null && movingItem.id != dockItem.id) {
                                            onMoveToDockSlot(movingItem.id, dockPageIdx, slot)
                                        } else {
                                            onOpenFolder(dockItem.folderId)
                                        }
                                    },
                                    onLongClick = {
                                        if (!settings.homeLocked) onStartMovingItem(dockItem)
                                    }
                                )
                            } else {
                                val ov = state.overrides[dockItem.componentName]
                                val displayLabel = ov?.customLabel?.takeIf { it.isNotBlank() } ?: dockItem.label
                                val badgeCount = if (settings.badgesEnabled && (ov?.badgesEnabled != false)) {
                                    state.badges[dockItem.packageName]?.count ?: 0
                                } else {
                                    0
                                }
                                val swipeAction = GestureAction.entries.firstOrNull { it.name == dockItem.swipeAction }
                                AppIconTile(
                                    label = displayLabel,
                                    componentName = dockItem.componentName,
                                    packageName = dockItem.packageName,
                                    iconSize = (settings.iconSizeDp - 4).coerceIn(36, 56).dp,
                                    showLabel = settings.showDockLabels,
                                    hapticEnabled = settings.hapticFeedback,
                                    iconCache = iconCache,
                                    loadIcon = loadIcon,
                                    onGlassSurface = settings.dockBackgroundEnabled,
                                    iconShape = settings.iconShape,
                                    iconCacheKey = buildCacheKey(dockItem.componentName),
                                    badgeCount = badgeCount,
                                    badgeStyle = settings.badgeStyle,
                                    badgeColor = Color(settings.badgeColorArgb),
                                    badgeScale = settings.badgeScale,
                                    labelSizeSp = settings.labelSizeSp,
                                    onClick = {
                                        if (movingItem != null && movingItem.id != dockItem.id) {
                                            onMoveToDockSlot(movingItem.id, dockPageIdx, slot)
                                        } else {
                                            onLaunchHomeItem(dockItem)
                                        }
                                    },
                                    onLongClick = {
                                        onOpenContextMenu(
                                            AppActionTarget(
                                                componentName = dockItem.componentName,
                                                packageName = dockItem.packageName,
                                                label = displayLabel,
                                                homeItem = dockItem,
                                                isFromDrawer = false
                                            )
                                        )
                                    },
                                    onSwipeUp = swipeAction?.takeIf { it != GestureAction.NONE }?.let { act ->
                                        { onExecuteGestureAction(act) }
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (settings.dockBackgroundEnabled) {
        LiquidGlassSurface(
            modifier = Modifier
                .fillMaxWidth()
                .background(glass.panelBase.copy(alpha = settings.dockOpacity * 0.25f), RoundedCornerShape(28.dp)),
            shape = RoundedCornerShape(28.dp)
        ) {
            dockContent()
        }
    } else {
        Box(modifier = Modifier.fillMaxWidth()) {
            dockContent()
        }
    }
}

@Composable
private fun HomeTopHeader(
    themeMode: ThemeMode,
    isDefaultLauncher: Boolean,
    homeLocked: Boolean,
    canUndo: Boolean,
    canRedo: Boolean,
    movingItem: HomeItemEntity?,
    onCancelMoving: () -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onCycleThemeMode: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenSettings: () -> Unit,
    onSetDefaultHomeClick: () -> Unit,
    onOpenAllApps: () -> Unit
) {
    val glass = LocalAliumGlass.current
    val allAppsLabel = stringResource(R.string.all_apps)
    val setDefaultLabel = stringResource(R.string.set_default_home)
    val themeModeLabel = when (themeMode) {
        ThemeMode.SYSTEM -> "Auto"
        ThemeMode.DARK -> "Dark"
        ThemeMode.LIGHT -> "Light"
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        LiquidGlassSurface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 6.dp)
                ) {
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = glass.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = when {
                            homeLocked -> "Locked Layout"
                            isDefaultLauncher -> stringResource(R.string.default_home_active)
                            else -> "Spatial Liquid Glass"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = glass.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (canUndo) {
                        IconButton(onClick = onUndo, modifier = Modifier.size(38.dp)) {
                            Icon(Icons.AutoMirrored.Outlined.Undo, contentDescription = "Undo", tint = glass.textPrimary)
                        }
                    }
                    if (canRedo) {
                        IconButton(onClick = onRedo, modifier = Modifier.size(38.dp)) {
                            Icon(Icons.AutoMirrored.Outlined.Redo, contentDescription = "Redo", tint = glass.textPrimary)
                        }
                    }
                    IconButton(onClick = onOpenSearch, modifier = Modifier.size(38.dp)) {
                        Icon(Icons.Outlined.Search, contentDescription = "Search", tint = glass.textPrimary)
                    }
                    IconButton(onClick = onOpenSettings, modifier = Modifier.size(38.dp)) {
                        Icon(Icons.Outlined.Settings, contentDescription = "Settings", tint = glass.textPrimary)
                    }

                    LiquidGlassOutlinedButton(
                        onClick = onCycleThemeMode,
                        modifier = Modifier.semantics {
                            contentDescription = "Theme: $themeModeLabel"
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Contrast,
                            contentDescription = null,
                            tint = glass.textPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = themeModeLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = glass.textPrimary,
                            maxLines = 1
                        )
                    }

                    LiquidGlassOutlinedButton(
                        onClick = onOpenAllApps,
                        modifier = Modifier.semantics { contentDescription = allAppsLabel }
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Apps,
                            contentDescription = null,
                            tint = glass.textPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = allAppsLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = glass.textPrimary,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        if (movingItem != null) {
            LiquidGlassSurface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Moving \"${movingItem.label}\" — tap destination cell, app (to fold), or dock",
                        style = MaterialTheme.typography.labelSmall,
                        color = glass.accent,
                        modifier = Modifier.weight(1f),
                        maxLines = 2
                    )
                    TextButton(onClick = onCancelMoving) {
                        Text("Cancel", color = glass.textPrimary)
                    }
                }
            }
        } else if (!isDefaultLauncher) {
            LiquidGlassOutlinedButton(
                onClick = onSetDefaultHomeClick,
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics { contentDescription = setDefaultLabel },
                shape = RoundedCornerShape(18.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Home,
                    contentDescription = null,
                    tint = glass.textPrimary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = setDefaultLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = glass.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun LiveMediaGlassBar(
    media: ActiveMediaInfo,
    onPrev: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit
) {
    val glass = LocalAliumGlass.current
    LiquidGlassSurface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Icon(
                imageVector = Icons.Outlined.MusicNote,
                contentDescription = null,
                tint = glass.accent,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = media.title,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = glass.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = media.artist,
                    style = MaterialTheme.typography.labelSmall,
                    color = glass.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onPrev, modifier = Modifier.size(34.dp)) {
                    Icon(Icons.Outlined.SkipPrevious, contentDescription = "Previous", tint = glass.textPrimary)
                }
                IconButton(onClick = onPlayPause, modifier = Modifier.size(34.dp)) {
                    Icon(
                        imageVector = if (media.isPlaying) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                        contentDescription = if (media.isPlaying) "Pause" else "Play",
                        tint = glass.textPrimary
                    )
                }
                IconButton(onClick = onNext, modifier = Modifier.size(34.dp)) {
                    Icon(Icons.Outlined.SkipNext, contentDescription = "Next", tint = glass.textPrimary)
                }
            }
        }
    }
}

@Composable
private fun HomePageIndicatorRow(
    pageCount: Int,
    currentPage: Int,
    style: PageIndicatorStyle,
    onSelectPage: (Int) -> Unit
) {
    val glass = LocalAliumGlass.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (style == PageIndicatorStyle.LINE) {
            val activeFrac = (currentPage + 1f) / pageCount.coerceAtLeast(1)
            Box(
                modifier = Modifier
                    .width(96.dp)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(glass.panelEdge)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(activeFrac)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(glass.accent)
                )
            }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                for (i in 0 until pageCount) {
                    val active = i == currentPage
                    val w = if (style == PageIndicatorStyle.PILL && active) 22.dp else 7.dp
                    Box(
                        modifier = Modifier
                            .size(width = w, height = 7.dp)
                            .clip(CircleShape)
                            .background(if (active) glass.accent else glass.panelEdge)
                            .clickable { onSelectPage(i) }
                    )
                }
            }
        }
    }
}

private fun androidx.compose.ui.graphics.GraphicsLayerScope.applyPageTransition(
    type: PageTransitionType,
    offset: Float,
    speed: Float
) {
    val clamped = offset.coerceIn(-1f, 1f)
    val absOff = abs(clamped)
    val factor = speed.coerceIn(0.5f, 1.5f)
    when (type) {
        PageTransitionType.SLIDE -> Unit
        PageTransitionType.FADE -> {
            alpha = (1f - absOff * 0.85f).coerceIn(0.1f, 1f)
        }
        PageTransitionType.ZOOM -> {
            val scale = (1f - absOff * 0.18f * factor).coerceIn(0.75f, 1f)
            scaleX = scale
            scaleY = scale
            alpha = (1f - absOff * 0.45f).coerceIn(0.25f, 1f)
        }
        PageTransitionType.CUBE -> {
            cameraDistance = 16f * density
            rotationY = clamped * 48f
            transformOrigin = if (clamped < 0f) TransformOrigin(1f, 0.5f) else TransformOrigin(0f, 0.5f)
        }
        PageTransitionType.CARD_STACK -> {
            if (clamped < 0f) {
                val scale = (1f - absOff * 0.14f).coerceIn(0.8f, 1f)
                scaleX = scale
                scaleY = scale
                alpha = (1f - absOff * 0.6f).coerceIn(0.2f, 1f)
            }
        }
        PageTransitionType.SPATIAL_DEPTH -> {
            val scale = (1f - absOff * 0.1f).coerceIn(0.85f, 1f)
            scaleX = scale
            scaleY = scale
            alpha = (1f - absOff * 0.35f).coerceIn(0.3f, 1f)
            rotationY = clamped * 12f
        }
    }
}

internal fun Offset.toGridCell(cellWidthPx: Float, cellHeightPx: Float, cols: Int, rows: Int): Pair<Int, Int> {
    val x = (this.x / cellWidthPx.coerceAtLeast(1f)).roundToInt().coerceIn(0, cols - 1)
    val y = (this.y / cellHeightPx.coerceAtLeast(1f)).roundToInt().coerceIn(0, rows - 1)
    return x to y
}
