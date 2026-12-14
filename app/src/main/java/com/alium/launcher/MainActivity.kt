package com.alium.launcher

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.alium.launcher.ui.home.HomeScreen
import com.alium.launcher.ui.home.HomeViewModel
import com.alium.launcher.ui.home.LauncherOneShotEvent
import com.alium.launcher.ui.theme.AliumTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private val viewModel: HomeViewModel by viewModels {
        val container = (application as AliumApplication).container
        HomeViewModel.Factory(
            settingsRepository = container.settingsRepository,
            appRepository = container.appRepository,
            homeLayoutRepository = container.homeLayoutRepository,
            packageHelper = container.packageHelper,
            iconCache = container.iconCache,
            iconPackManager = container.iconPackManager,
            notificationBadgeRepository = container.notificationBadgeRepository,
            widgetHostManager = container.widgetHostManager,
            gestureEngine = container.gestureEngine,
            searchRepository = container.searchRepository,
            backupManager = container.backupManager
        )
    }

    private val defaultHomeLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        viewModel.refreshDefaultLauncherStatus()
    }

    private val bindWidgetLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        viewModel.onWidgetBindResult(result.resultCode == Activity.RESULT_OK)
    }

    private val configureWidgetLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        viewModel.onWidgetConfigureResult(result.resultCode == Activity.RESULT_OK)
    }

    private val contactsPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        viewModel.refreshContactsPermission()
    }

    private val pickCustomWallpaperLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            viewModel.updateSettings { it.copy(customWallpaperUri = uri.toString()) }
        }
    }

    private val pickCustomAppIconLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            viewModel.applyCustomIconUriToEditingApp(uri)
        }
    }

    private val exportBackupLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            viewModel.exportBackupToUri(uri)
        }
    }

    private val importBackupLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.validateBackupFromUri(uri)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            val scope = rememberCoroutineScope()
            val realPageCount = state.pages.size.coerceAtLeast(1)
            val virtualPageCount = if (state.settings.infinitePageScroll && realPageCount > 1) {
                realPageCount * 200
            } else {
                realPageCount
            }
            val initialPage = if (state.settings.infinitePageScroll && realPageCount > 1) {
                realPageCount * 100
            } else {
                0
            }
            val pagerState = rememberPagerState(
                initialPage = initialPage,
                pageCount = { virtualPageCount }
            )

            LaunchedEffect(pagerState.settledPage, realPageCount) {
                viewModel.setCurrentHomePageIndex(pagerState.settledPage % realPageCount)
            }

            LaunchedEffect(Unit) {
                viewModel.events.collect { event ->
                    when (event) {
                        is LauncherOneShotEvent.BindWidget -> {
                            runCatching { bindWidgetLauncher.launch(event.intent) }
                                .onFailure { viewModel.onWidgetBindResult(false) }
                        }
                        is LauncherOneShotEvent.ConfigureWidget -> {
                            runCatching { configureWidgetLauncher.launch(event.intent) }
                                .onFailure { viewModel.onWidgetConfigureResult(false) }
                        }
                        is LauncherOneShotEvent.LaunchIntent -> {
                            runCatching { startActivity(event.intent) }
                        }
                        LauncherOneShotEvent.RequestContactsPermission -> {
                            contactsPermissionLauncher.launch(Manifest.permission.READ_CONTACTS)
                        }
                        LauncherOneShotEvent.ExpandNotificationsShade -> {
                            expandStatusBarNotifications()
                        }
                        is LauncherOneShotEvent.NavigateToHomePage -> {
                            scope.launch {
                                val target = event.pageIndex.coerceIn(0, (realPageCount - 1).coerceAtLeast(0))
                                pagerState.animateScrollToPage(target)
                            }
                        }
                    }
                }
            }

            val hasOpenOverlay = state.isAllAppsOpen ||
                state.isSearchOpen ||
                state.isSettingsOpen ||
                state.isHomeMenuOpen ||
                state.isWidgetPickerOpen ||
                state.openFolderId != null ||
                state.movingItem != null ||
                state.contextTarget != null ||
                state.editingAppTarget != null

            BackHandler(enabled = hasOpenOverlay || state.isDefaultLauncher) {
                when {
                    state.editingAppTarget != null -> viewModel.dismissEditAppDialog()
                    state.contextTarget != null -> viewModel.dismissContextMenu()
                    state.movingItem != null -> viewModel.cancelMovingItem()
                    state.openFolderId != null -> viewModel.setOpenFolderId(null)
                    state.isWidgetPickerOpen -> viewModel.setWidgetPickerOpen(false)
                    state.isHomeMenuOpen -> viewModel.setHomeMenuOpen(false)
                    state.isSearchOpen -> viewModel.setSearchOpen(false)
                    state.isAllAppsOpen -> viewModel.setAllAppsOpen(false)
                    state.isSettingsOpen -> viewModel.setSettingsOpen(false)
                }
            }

            AliumTheme(settings = state.settings) {
                HomeScreen(
                    state = state,
                    iconCache = viewModel.iconCache,
                    iconPackManager = viewModel.iconPackManager,
                    widgetHostManager = viewModel.widgetHostManager,
                    pagerState = pagerState,
                    realPageCount = realPageCount,
                    loadIcon = viewModel::loadIcon,
                    buildCacheKey = viewModel::buildIconCacheKey,
                    onLaunchHomeItem = viewModel::launchHomeItem,
                    onLaunchApp = viewModel::launchApp,
                    onLaunchShortcut = viewModel::launchShortcut,
                    onSetDefaultHomeClick = ::openDefaultHomeChooser,
                    onToggleAllApps = viewModel::setAllAppsOpen,
                    onToggleSearch = viewModel::setSearchOpen,
                    onToggleSettings = viewModel::setSettingsOpen,
                    onToggleHomeMenu = viewModel::setHomeMenuOpen,
                    onToggleWidgetPicker = viewModel::setWidgetPickerOpen,
                    onCycleThemeMode = viewModel::cycleThemeMode,
                    onUndoLayout = viewModel::undoLayout,
                    onRedoLayout = viewModel::redoLayout,
                    onMoveToHomeCell = viewModel::moveItemToHomeCell,
                    onMoveToDockSlot = viewModel::moveItemToDockSlot,
                    onCancelMoving = viewModel::cancelMovingItem,
                    onStartMovingItem = viewModel::startMovingItem,
                    onOpenFolder = viewModel::setOpenFolderId,
                    onRenameFolder = viewModel::renameFolder,
                    onUpdateFolderAppearance = viewModel::updateFolderAppearance,
                    onAddAppToFolder = viewModel::addAppToFolder,
                    onRemoveFromFolderToHome = viewModel::removeItemFromFolderToHome,
                    onDeleteFolder = viewModel::deleteFolder,
                    onToggleEditWidget = viewModel::setEditingWidgetId,
                    onResizeWidgetBy = viewModel::resizeWidgetBy,
                    onConfigureWidget = viewModel::reconfigureExistingWidget,
                    onRemoveHomeItem = viewModel::removeHomeItem,
                    onSelectWidgetProvider = viewModel::beginAddWidget,
                    onAddPage = viewModel::addPage,
                    onRemovePage = viewModel::removePage,
                    onToggleHomeLock = {
                        viewModel.updateSettings { it.copy(homeLocked = !it.homeLocked) }
                    },
                    onOpenContextMenu = viewModel::openAppContextMenu,
                    onDismissContextMenu = viewModel::dismissContextMenu,
                    onOpenEditAppDialog = viewModel::openEditAppDialog,
                    onDismissEditAppDialog = viewModel::dismissEditAppDialog,
                    onSaveAppCustomization = viewModel::saveAppCustomization,
                    onPickCustomAppIconImage = {
                        pickCustomAppIconLauncher.launch(arrayOf("image/*"))
                    },
                    onResetCustomAppIcon = viewModel::resetCustomIconForTarget,
                    onPinAppToHome = viewModel::pinAppToHome,
                    onPinShortcutToHome = viewModel::pinShortcutToHome,
                    onToggleHideApp = viewModel::toggleHideApp,
                    onOpenAppInfo = viewModel::openAppInfo,
                    onUninstallApp = viewModel::uninstallApp,
                    onGestureInput = viewModel::onGestureInput,
                    onExecuteGestureAction = viewModel::executeGestureAction,
                    onSearchQueryChange = viewModel::onSearchQueryChange,
                    onLaunchAppFromSearch = viewModel::launchAppFromSearch,
                    onCallContact = viewModel::callContact,
                    onRequestContactsPermission = viewModel::requestContactsPermission,
                    onWebSearch = viewModel::launchWebSearch,
                    onClearSearchHistory = viewModel::clearSearchHistory,
                    onMediaPlayPause = viewModel::toggleMediaPlayPause,
                    onMediaNext = viewModel::skipMediaNext,
                    onMediaPrev = viewModel::skipMediaPrevious,
                    onUpdateSettings = viewModel::updateSettings,
                    onSelectThemePreset = viewModel::selectThemePreset,
                    onResetAllSettings = viewModel::resetAllSettings,
                    onOpenNotificationAccessSettings = viewModel::openNotificationAccessSettings,
                    onPickCustomWallpaper = {
                        pickCustomWallpaperLauncher.launch(arrayOf("image/*"))
                    },
                    onOpenSystemWallpaperPicker = {
                        runCatching {
                            startActivity(Intent(Intent.ACTION_SET_WALLPAPER))
                        }
                    },
                    onExportBackup = {
                        exportBackupLauncher.launch("alium-backup.json")
                    },
                    onPickImportBackup = {
                        importBackupLauncher.launch(arrayOf("application/json", "*/*"))
                    },
                    onConfirmRestoreBackup = viewModel::confirmPendingBackupRestore,
                    onCancelRestoreBackup = viewModel::cancelPendingBackupRestore,
                    onClearIconCache = viewModel::clearIconCache,
                    onDismissStatusMessage = viewModel::dismissStatusMessage
                )
            }
        }
    }

    override fun onStart() {
        super.onStart()
        viewModel.widgetHostManager.startListening()
    }

    override fun onStop() {
        viewModel.widgetHostManager.stopListening()
        super.onStop()
    }

    override fun onResume() {
        super.onResume()
        viewModel.onLauncherResumed()
    }

    override fun onPause() {
        viewModel.onLauncherPaused()
        super.onPause()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        viewModel.closeAllOverlays()
    }

    private fun openDefaultHomeChooser() {
        runCatching {
            defaultHomeLauncher.launch(viewModel.createDefaultHomeIntent())
        }
    }

    @SuppressLint("WrongConstant")
    private fun expandStatusBarNotifications() {
        runCatching {
            val statusBarService = getSystemService("statusbar") ?: return
            val statusBarClass = Class.forName("android.app.StatusBarManager")
            val expand = statusBarClass.getMethod("expandNotificationsPanel")
            expand.invoke(statusBarService)
        }
    }
}
