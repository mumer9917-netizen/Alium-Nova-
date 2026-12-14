package com.alium.launcher.ui.home

import android.appwidget.AppWidgetProviderInfo
import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.alium.launcher.data.apps.AppRepository
import com.alium.launcher.data.apps.AppShortcutItem
import com.alium.launcher.data.apps.IconCache
import com.alium.launcher.data.apps.InstalledApp
import com.alium.launcher.data.apps.LauncherPackageHelper
import com.alium.launcher.data.backup.BackupManager
import com.alium.launcher.data.backup.BackupPreview
import com.alium.launcher.data.backup.BackupValidationResult
import com.alium.launcher.data.backup.ParsedBackupPayload
import com.alium.launcher.data.backup.RestoreResult
import com.alium.launcher.data.db.AppOverrideEntity
import com.alium.launcher.data.db.FolderEntity
import com.alium.launcher.data.db.HomeItemEntity
import com.alium.launcher.data.db.HomePageEntity
import com.alium.launcher.data.home.HomeLayoutRepository
import com.alium.launcher.data.home.LayoutActionOutcome
import com.alium.launcher.data.home.LayoutUndoRedoState
import com.alium.launcher.data.icons.IconPackInfo
import com.alium.launcher.data.icons.IconPackManager
import com.alium.launcher.data.notifications.ActiveMediaInfo
import com.alium.launcher.data.notifications.NotificationBadgeRepository
import com.alium.launcher.data.notifications.NotificationSummary
import com.alium.launcher.data.search.ContactSearchResult
import com.alium.launcher.data.search.SearchRepository
import com.alium.launcher.data.search.UnifiedSearchResults
import com.alium.launcher.data.settings.AliumSettings
import com.alium.launcher.data.settings.GestureAction
import com.alium.launcher.data.settings.SettingsRepository
import com.alium.launcher.data.settings.ThemeMode
import com.alium.launcher.data.settings.ThemePreset
import com.alium.launcher.data.widgets.AliumWidgetHostManager
import com.alium.launcher.data.widgets.WidgetProviderItem
import com.alium.launcher.domain.gesture.GestureEngine
import com.alium.launcher.domain.gesture.GestureInput
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

sealed interface LauncherOneShotEvent {
    data class BindWidget(val appWidgetId: Int, val intent: Intent) : LauncherOneShotEvent
    data class ConfigureWidget(val appWidgetId: Int, val intent: Intent) : LauncherOneShotEvent
    data class LaunchIntent(val intent: Intent) : LauncherOneShotEvent
    data object RequestContactsPermission : LauncherOneShotEvent
    data object ExpandNotificationsShade : LauncherOneShotEvent
    data class NavigateToHomePage(val pageIndex: Int) : LauncherOneShotEvent
}

@Immutable
data class HomeUiState(
    val settings: AliumSettings = AliumSettings(),
    val pages: List<HomePageEntity> = emptyList(),
    val allItems: List<HomeItemEntity> = emptyList(),
    val folders: Map<Long, FolderEntity> = emptyMap(),
    val overrides: Map<String, AppOverrideEntity> = emptyMap(),
    val installedApps: List<InstalledApp> = emptyList(),
    val badges: Map<String, NotificationSummary> = emptyMap(),
    val activeMedia: ActiveMediaInfo? = null,
    val notificationAccessGranted: Boolean = false,
    val contactsPermissionGranted: Boolean = false,
    val undoRedo: LayoutUndoRedoState = LayoutUndoRedoState(),
    val installedIconPacks: List<IconPackInfo> = emptyList(),
    val isLoadingApps: Boolean = true,
    val isDefaultLauncher: Boolean = false,
    val isAllAppsOpen: Boolean = false,
    val isSearchOpen: Boolean = false,
    val isSettingsOpen: Boolean = false,
    val isHomeMenuOpen: Boolean = false,
    val isWidgetPickerOpen: Boolean = false,
    val openFolderId: Long? = null,
    val movingItem: HomeItemEntity? = null,
    val editingWidgetId: Long? = null,
    val contextTarget: AppActionTarget? = null,
    val contextShortcuts: List<AppShortcutItem> = emptyList(),
    val editingAppTarget: AppActionTarget? = null,
    val searchQuery: String = "",
    val searchResults: UnifiedSearchResults = UnifiedSearchResults(),
    val recentSearches: List<String> = emptyList(),
    val pendingBackupPreview: BackupPreview? = null,
    val statusMessage: String? = null
)

class HomeViewModel(
    private val settingsRepository: SettingsRepository,
    private val appRepository: AppRepository,
    private val homeLayoutRepository: HomeLayoutRepository,
    private val packageHelper: LauncherPackageHelper,
    val iconCache: IconCache,
    val iconPackManager: IconPackManager,
    private val notificationBadgeRepository: NotificationBadgeRepository,
    val widgetHostManager: AliumWidgetHostManager,
    private val gestureEngine: GestureEngine,
    private val searchRepository: SearchRepository,
    private val backupManager: BackupManager
) : ViewModel() {

    private val reloadMutex = Mutex()
    private val isDefaultLauncherFlow = MutableStateFlow(packageHelper.isDefaultLauncher())
    private val isAllAppsOpenFlow = MutableStateFlow(false)
    private val isSearchOpenFlow = MutableStateFlow(false)
    private val isSettingsOpenFlow = MutableStateFlow(false)
    private val isHomeMenuOpenFlow = MutableStateFlow(false)
    private val isWidgetPickerOpenFlow = MutableStateFlow(false)
    private val openFolderIdFlow = MutableStateFlow<Long?>(null)
    private val movingItemFlow = MutableStateFlow<HomeItemEntity?>(null)
    private val editingWidgetIdFlow = MutableStateFlow<Long?>(null)
    private val contextTargetFlow = MutableStateFlow<AppActionTarget?>(null)
    private val contextShortcutsFlow = MutableStateFlow<List<AppShortcutItem>>(emptyList())
    private val editingAppTargetFlow = MutableStateFlow<AppActionTarget?>(null)
    private val installedPacksFlow = MutableStateFlow<List<IconPackInfo>>(emptyList())
    private val searchQueryFlow = MutableStateFlow("")
    private val searchResultsFlow = MutableStateFlow(UnifiedSearchResults())
    private val pendingBackupFlow = MutableStateFlow<Pair<BackupPreview, ParsedBackupPayload>?>(null)
    private val statusMessageFlow = MutableStateFlow<String?>(null)
    private val contactsPermFlow = MutableStateFlow(searchRepository.hasContactsPermission())

    private var pendingWidgetDraft: PendingWidgetDraft? = null
    private var currentHomePageIndex: Int = 0

    private val _events = MutableSharedFlow<LauncherOneShotEvent>(extraBufferCapacity = 16)
    val events: SharedFlow<LauncherOneShotEvent> = _events.asSharedFlow()

    private data class PendingWidgetDraft(
        val appWidgetId: Int,
        val provider: WidgetProviderItem,
        val targetPageId: Long
    )

    private val coreDataFlow = combine(
        settingsRepository.settingsFlow.onStart { emit(AliumSettings()) },
        homeLayoutRepository.observePages().onStart { emit(emptyList()) },
        homeLayoutRepository.observeItems().onStart { emit(emptyList()) },
        homeLayoutRepository.observeFolders().onStart { emit(emptyList()) },
        appRepository.observeAppOverrides().onStart { emit(emptyList()) }
    ) { settings, pages, items, folders, overrides ->
        CoreData(
            settings = settings,
            pages = pages,
            items = items,
            folders = folders.associateBy { it.id },
            overrides = overrides.associateBy { it.componentName }
        )
    }

    private val liveSignalsFlow = combine(
        appRepository.installedApps,
        appRepository.isLoading,
        notificationBadgeRepository.badgeMap,
        notificationBadgeRepository.activeMedia,
        notificationBadgeRepository.isPermissionGranted
    ) { apps, loading, badges, media, notifPerm ->
        LiveSignals(apps, loading, badges, media, notifPerm)
    }

    private val overlaysFlow = combine(
        isAllAppsOpenFlow,
        isSearchOpenFlow,
        isSettingsOpenFlow,
        isHomeMenuOpenFlow,
        isWidgetPickerOpenFlow
    ) { allApps, search, settings, homeMenu, widgets ->
        OverlayFlags(allApps, search, settings, homeMenu, widgets)
    }

    private val interactionFlow = combine(
        openFolderIdFlow,
        movingItemFlow,
        editingWidgetIdFlow,
        contextTargetFlow,
        editingAppTargetFlow
    ) { folderId, moving, editingWidget, ctxTarget, editTarget ->
        InteractionState(folderId, moving, editingWidget, ctxTarget, editTarget)
    }

    private val auxFlow = combine(
        homeLayoutRepository.undoRedoState,
        installedPacksFlow,
        searchQueryFlow,
        searchResultsFlow,
        searchRepository.recentSearchesFlow.onStart { emit(emptyList()) }
    ) { undoRedo, packs, query, results, recents ->
        AuxState(undoRedo, packs, query, results, recents)
    }

    private val statusFlow = combine(
        isDefaultLauncherFlow,
        contactsPermFlow,
        contextShortcutsFlow,
        pendingBackupFlow,
        statusMessageFlow
    ) { isDefault, contactsPerm, shortcuts, pendingBackup, status ->
        StatusMeta(isDefault, contactsPerm, shortcuts, pendingBackup?.first, status)
    }

    private val combinedUpperFlow = combine(coreDataFlow, liveSignalsFlow, overlaysFlow) { core, live, overlays ->
        Triple(core, live, overlays)
    }

    private val combinedLowerFlow = combine(interactionFlow, auxFlow, statusFlow) { inter, aux, status ->
        Triple(inter, aux, status)
    }

    val uiState: StateFlow<HomeUiState> = combine(combinedUpperFlow, combinedLowerFlow) { upper, lower ->
        val (core, live, overlays) = upper
        val (inter, aux, status) = lower
        HomeUiState(
            settings = core.settings,
            pages = core.pages,
            allItems = core.items,
            folders = core.folders,
            overrides = core.overrides,
            installedApps = live.apps,
            badges = live.badges,
            activeMedia = live.media,
            notificationAccessGranted = live.notificationPerm,
            contactsPermissionGranted = status.contactsPerm,
            undoRedo = aux.undoRedo,
            installedIconPacks = aux.packs,
            isLoadingApps = live.isLoading,
            isDefaultLauncher = status.isDefault,
            isAllAppsOpen = overlays.allApps,
            isSearchOpen = overlays.search,
            isSettingsOpen = overlays.settings,
            isHomeMenuOpen = overlays.homeMenu,
            isWidgetPickerOpen = overlays.widgets,
            openFolderId = inter.openFolderId,
            movingItem = inter.movingItem,
            editingWidgetId = inter.editingWidgetId,
            contextTarget = inter.contextTarget,
            contextShortcuts = status.shortcuts,
            editingAppTarget = inter.editTarget,
            searchQuery = aux.query,
            searchResults = aux.results,
            recentSearches = aux.recents,
            pendingBackupPreview = status.pendingBackupPreview,
            statusMessage = status.statusMessage
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = HomeUiState()
    )

    init {
        reloadInstalledApps()
        refreshIconPacks()
    }

    fun reloadInstalledApps() {
        viewModelScope.launch {
            reloadMutex.withLock {
                val apps = appRepository.loadAppsAsync()
                val currentSettings = uiState.value.settings
                homeLayoutRepository.seedInitialLayoutIfNeeded(
                    installedApps = apps,
                    columns = currentSettings.gridColumns,
                    rows = currentSettings.gridRows,
                    dockColumns = currentSettings.dockColumns
                )
            }
        }
    }

    fun refreshIconPacks() {
        viewModelScope.launch(Dispatchers.IO) {
            installedPacksFlow.value = iconPackManager.queryInstalledIconPacks()
        }
    }

    fun onLauncherResumed() {
        appRepository.startObservingPackages()
        refreshDefaultLauncherStatus()
        notificationBadgeRepository.refreshPermissionState()
        contactsPermFlow.value = searchRepository.hasContactsPermission()
        refreshIconPacks()
        reloadInstalledApps()
    }

    fun onLauncherPaused() {
        appRepository.stopObservingPackages()
    }

    fun refreshDefaultLauncherStatus() {
        isDefaultLauncherFlow.value = packageHelper.isDefaultLauncher()
    }

    fun refreshContactsPermission() {
        contactsPermFlow.value = searchRepository.hasContactsPermission()
        if (searchQueryFlow.value.isNotBlank()) {
            onSearchQueryChange(searchQueryFlow.value)
        }
    }

    fun createDefaultHomeIntent(): Intent = packageHelper.createDefaultHomeChooserIntent()

    fun setCurrentHomePageIndex(index: Int) {
        currentHomePageIndex = index.coerceAtLeast(0)
    }

    fun closeAllOverlays() {
        isAllAppsOpenFlow.value = false
        isSearchOpenFlow.value = false
        isSettingsOpenFlow.value = false
        isHomeMenuOpenFlow.value = false
        isWidgetPickerOpenFlow.value = false
        openFolderIdFlow.value = null
        movingItemFlow.value = null
        editingWidgetIdFlow.value = null
        contextTargetFlow.value = null
        editingAppTargetFlow.value = null
    }

    fun setAllAppsOpen(open: Boolean) {
        isAllAppsOpenFlow.value = open
        if (open) {
            isSearchOpenFlow.value = false
            isSettingsOpenFlow.value = false
            isHomeMenuOpenFlow.value = false
        }
    }

    fun setSearchOpen(open: Boolean) {
        isSearchOpenFlow.value = open
        if (open) {
            isAllAppsOpenFlow.value = false
            isSettingsOpenFlow.value = false
            isHomeMenuOpenFlow.value = false
            onSearchQueryChange(searchQueryFlow.value)
        }
    }

    fun setSettingsOpen(open: Boolean) {
        isSettingsOpenFlow.value = open
        if (open) {
            isAllAppsOpenFlow.value = false
            isSearchOpenFlow.value = false
            isHomeMenuOpenFlow.value = false
        }
    }

    fun setHomeMenuOpen(open: Boolean) {
        isHomeMenuOpenFlow.value = open
    }

    fun setWidgetPickerOpen(open: Boolean) {
        isWidgetPickerOpenFlow.value = open
        if (open) isHomeMenuOpenFlow.value = false
    }

    fun setOpenFolderId(folderId: Long?) {
        openFolderIdFlow.value = folderId
    }

    fun setEditingWidgetId(itemId: Long?) {
        editingWidgetIdFlow.value = itemId
    }

    fun cancelMovingItem() {
        movingItemFlow.value = null
    }

    fun dismissStatusMessage() {
        statusMessageFlow.value = null
    }

    fun cycleThemeMode() {
        val next = when (uiState.value.settings.themeMode) {
            ThemeMode.SYSTEM -> ThemeMode.DARK
            ThemeMode.DARK -> ThemeMode.LIGHT
            ThemeMode.LIGHT -> ThemeMode.SYSTEM
        }
        viewModelScope.launch {
            settingsRepository.setThemeMode(next)
        }
    }

    fun updateSettings(transform: (AliumSettings) -> AliumSettings) {
        viewModelScope.launch {
            settingsRepository.updateSettings(transform)
        }
    }

    fun selectThemePreset(preset: ThemePreset) {
        viewModelScope.launch {
            settingsRepository.setThemePreset(preset)
        }
    }

    fun resetAllSettings() {
        viewModelScope.launch {
            settingsRepository.resetToDefaults()
            iconCache.clear()
            statusMessageFlow.value = "All ALIUM settings reset to defaults."
        }
    }

    fun launchApp(componentName: String, packageName: String) {
        val launched = appRepository.launchApp(componentName, packageName)
        if (!launched) {
            statusMessageFlow.value = "Unable to open this app."
        } else {
            isAllAppsOpenFlow.value = false
            isSearchOpenFlow.value = false
        }
    }

    fun launchHomeItem(item: HomeItemEntity) {
        if (item.itemType == HomeItemEntity.TYPE_SHORTCUT) {
            val shortcutId = item.componentName.substringAfter("#shortcut:", "")
            if (shortcutId.isBlank() || !appRepository.launchShortcut(item.packageName, shortcutId)) {
                statusMessageFlow.value = "Unable to open shortcut."
            }
        } else {
            launchApp(item.componentName, item.packageName)
        }
    }

    fun launchShortcut(shortcut: AppShortcutItem) {
        if (!appRepository.launchShortcut(shortcut.packageName, shortcut.id)) {
            statusMessageFlow.value = "Unable to launch shortcut."
        } else {
            isSearchOpenFlow.value = false
        }
    }

    fun openAppContextMenu(target: AppActionTarget) {
        contextTargetFlow.value = target
        contextShortcutsFlow.value = emptyList()
        viewModelScope.launch {
            contextShortcutsFlow.value = appRepository.getShortcuts(target.packageName, target.componentName)
        }
    }

    fun dismissContextMenu() {
        contextTargetFlow.value = null
        contextShortcutsFlow.value = emptyList()
    }

    fun openEditAppDialog(target: AppActionTarget) {
        contextTargetFlow.value = null
        editingAppTargetFlow.value = target
    }

    fun dismissEditAppDialog() {
        editingAppTargetFlow.value = null
    }

    fun startMovingItem(item: HomeItemEntity) {
        if (uiState.value.settings.homeLocked) {
            statusMessageFlow.value = "Home layout is locked. Unlock it in Home Screen settings to move items."
            return
        }
        contextTargetFlow.value = null
        movingItemFlow.value = item
    }

    fun saveAppCustomization(
        target: AppActionTarget,
        customLabel: String?,
        categoryTag: String?,
        badgesEnabled: Boolean,
        packPkg: String?,
        packDrawable: String?,
        swipeAction: GestureAction
    ) {
        viewModelScope.launch {
            val existing = uiState.value.overrides[target.componentName]
            appRepository.saveAppOverride(
                AppOverrideEntity(
                    componentName = target.componentName,
                    customLabel = customLabel,
                    customIconUri = existing?.customIconUri,
                    customIconPackPkg = packPkg,
                    customIconDrawable = packDrawable,
                    isHidden = existing?.isHidden ?: false,
                    categoryTag = categoryTag,
                    usageCount = existing?.usageCount ?: 0,
                    lastLaunchedAt = existing?.lastLaunchedAt ?: 0L,
                    badgesEnabled = badgesEnabled
                )
            )
            homeLayoutRepository.updateItemsLabelForComponent(target.componentName, customLabel)
            target.homeItem?.let { homeItem ->
                homeLayoutRepository.updateItemSwipeAction(homeItem.id, swipeAction)
            }
            statusMessageFlow.value = "Saved customization for ${customLabel ?: target.label}."
        }
    }

    fun applyCustomIconUriToEditingApp(uri: Uri) {
        val target = editingAppTargetFlow.value ?: return
        viewModelScope.launch {
            val existing = uiState.value.overrides[target.componentName]
            appRepository.updateCustomLabelAndIcon(
                componentName = target.componentName,
                customLabel = existing?.customLabel,
                customIconUri = uri.toString(),
                customIconPackPkg = null,
                customIconDrawable = null
            )
            statusMessageFlow.value = "Custom icon updated."
        }
    }

    fun resetCustomIconForTarget(target: AppActionTarget) {
        viewModelScope.launch {
            val existing = uiState.value.overrides[target.componentName]
            appRepository.updateCustomLabelAndIcon(
                componentName = target.componentName,
                customLabel = existing?.customLabel,
                customIconUri = null,
                customIconPackPkg = null,
                customIconDrawable = null
            )
            statusMessageFlow.value = "Icon reset to default."
        }
    }

    fun toggleHideApp(target: AppActionTarget) {
        viewModelScope.launch {
            val currentlyHidden = uiState.value.overrides[target.componentName]?.isHidden == true
            appRepository.setAppHidden(target.componentName, !currentlyHidden)
            statusMessageFlow.value = if (!currentlyHidden) {
                "${target.label} hidden from App Drawer."
            } else {
                "${target.label} restored to App Drawer."
            }
        }
    }

    fun openAppInfo(packageName: String) {
        appRepository.openAppInfo(packageName)
    }

    fun uninstallApp(packageName: String) {
        _events.tryEmit(LauncherOneShotEvent.LaunchIntent(appRepository.createUninstallIntent(packageName)))
    }

    fun pinAppToHome(target: AppActionTarget) {
        val state = uiState.value
        val pageId = state.pages.getOrNull(currentHomePageIndex)?.id
            ?: state.pages.firstOrNull()?.id
            ?: 1L
        val app = state.installedApps.firstOrNull { it.componentName == target.componentName }
            ?: InstalledApp(target.componentName, target.packageName, "", target.label)
        viewModelScope.launch {
            homeLayoutRepository.pinAppToHome(
                app = app,
                preferredPageId = pageId,
                columns = state.settings.gridColumns,
                rows = state.settings.gridRows
            )
            isAllAppsOpenFlow.value = false
            statusMessageFlow.value = "Added ${target.label} to Home Screen."
        }
    }

    fun pinShortcutToHome(shortcut: AppShortcutItem) {
        val state = uiState.value
        val pageId = state.pages.getOrNull(currentHomePageIndex)?.id
            ?: state.pages.firstOrNull()?.id
            ?: 1L
        viewModelScope.launch {
            homeLayoutRepository.pinShortcutToHome(
                shortcut = shortcut,
                preferredPageId = pageId,
                columns = state.settings.gridColumns,
                rows = state.settings.gridRows
            )
            statusMessageFlow.value = "Pinned shortcut ${shortcut.shortLabel} to Home."
        }
    }

    fun moveItemToHomeCell(itemId: Long, targetPageId: Long, cellX: Int, cellY: Int) {
        val state = uiState.value
        if (state.settings.homeLocked) return
        viewModelScope.launch {
            val outcome = homeLayoutRepository.moveItemToHomeCell(
                itemId = itemId,
                targetPageId = targetPageId,
                targetX = cellX,
                targetY = cellY,
                columns = state.settings.gridColumns,
                rows = state.settings.gridRows,
                defaultFolderLayout = state.settings.folderLayout.name
            )
            movingItemFlow.value = null
            if (outcome is LayoutActionOutcome.Failure) {
                statusMessageFlow.value = outcome.message
            }
        }
    }

    fun moveItemToDockSlot(itemId: Long, dockPageIndex: Int, slotX: Int) {
        val state = uiState.value
        if (state.settings.homeLocked) return
        viewModelScope.launch {
            val outcome = homeLayoutRepository.moveItemToDockSlot(
                itemId = itemId,
                dockPageIndex = dockPageIndex,
                slotX = slotX,
                dockColumns = state.settings.dockColumns
            )
            movingItemFlow.value = null
            if (outcome is LayoutActionOutcome.Failure) {
                statusMessageFlow.value = outcome.message
            }
        }
    }

    fun removeHomeItem(itemId: Long) {
        viewModelScope.launch {
            when (val outcome = homeLayoutRepository.removeItem(itemId)) {
                is LayoutActionOutcome.WidgetRemoved -> {
                    widgetHostManager.deleteAppWidgetId(outcome.appWidgetId)
                    editingWidgetIdFlow.value = null
                }
                is LayoutActionOutcome.Failure -> statusMessageFlow.value = outcome.message
                LayoutActionOutcome.Success -> Unit
            }
        }
    }

    fun addPage() {
        viewModelScope.launch {
            homeLayoutRepository.addPage()
            statusMessageFlow.value = "Added new Home page."
        }
    }

    fun removePage(pageId: Long) {
        viewModelScope.launch {
            val removedWidgetIds = homeLayoutRepository.removePage(pageId)
            removedWidgetIds.forEach { widgetHostManager.deleteAppWidgetId(it) }
            statusMessageFlow.value = "Removed page."
        }
    }

    fun renameFolder(folderId: Long, newTitle: String) {
        viewModelScope.launch {
            homeLayoutRepository.renameFolder(folderId, newTitle)
        }
    }

    fun updateFolderAppearance(folderId: Long, layoutStyle: String, bgArgb: Long) {
        viewModelScope.launch {
            homeLayoutRepository.updateFolderAppearance(folderId, layoutStyle, bgArgb)
        }
    }

    fun addAppToFolder(app: InstalledApp, folderId: Long) {
        viewModelScope.launch {
            homeLayoutRepository.addAppToFolder(app, folderId)
        }
    }

    fun removeItemFromFolderToHome(item: HomeItemEntity) {
        val state = uiState.value
        val pageId = state.pages.getOrNull(currentHomePageIndex)?.id
            ?: state.pages.firstOrNull()?.id
            ?: 1L
        viewModelScope.launch {
            homeLayoutRepository.removeItemFromFolderToHome(
                itemId = item.id,
                preferredPageId = pageId,
                columns = state.settings.gridColumns,
                rows = state.settings.gridRows
            )
        }
    }

    fun deleteFolder(folderId: Long) {
        openFolderIdFlow.value = null
        viewModelScope.launch {
            homeLayoutRepository.deleteFolder(folderId)
        }
    }

    fun beginAddWidget(provider: WidgetProviderItem) {
        val state = uiState.value
        val pageId = state.pages.getOrNull(currentHomePageIndex)?.id
            ?: state.pages.firstOrNull()?.id
            ?: 1L
        isWidgetPickerOpenFlow.value = false

        val widgetId = widgetHostManager.allocateAppWidgetId()
        pendingWidgetDraft = PendingWidgetDraft(
            appWidgetId = widgetId,
            provider = provider,
            targetPageId = pageId
        )

        if (widgetHostManager.bindWidgetIfAllowed(widgetId, provider.provider)) {
            proceedToConfigureOrPlace(widgetId, provider.info)
        } else {
            val bindIntent = widgetHostManager.createBindWidgetIntent(widgetId, provider.provider)
            _events.tryEmit(LauncherOneShotEvent.BindWidget(widgetId, bindIntent))
        }
    }

    fun onWidgetBindResult(granted: Boolean) {
        val draft = pendingWidgetDraft ?: return
        if (!granted) {
            widgetHostManager.deleteAppWidgetId(draft.appWidgetId)
            pendingWidgetDraft = null
            statusMessageFlow.value = "Widget permission was not granted."
            return
        }
        proceedToConfigureOrPlace(draft.appWidgetId, draft.provider.info)
    }

    fun onWidgetConfigureResult(succeeded: Boolean) {
        val draft = pendingWidgetDraft ?: return
        if (!succeeded) {
            widgetHostManager.deleteAppWidgetId(draft.appWidgetId)
            pendingWidgetDraft = null
            return
        }
        finalizeWidgetPlacement(draft)
    }

    private fun proceedToConfigureOrPlace(appWidgetId: Int, info: AppWidgetProviderInfo) {
        val draft = pendingWidgetDraft ?: return
        val configureIntent = widgetHostManager.createConfigureIntent(info, appWidgetId)
        if (configureIntent != null) {
            _events.tryEmit(LauncherOneShotEvent.ConfigureWidget(appWidgetId, configureIntent))
        } else {
            finalizeWidgetPlacement(draft)
        }
    }

    private fun finalizeWidgetPlacement(draft: PendingWidgetDraft) {
        pendingWidgetDraft = null
        val state = uiState.value
        val (spanX, spanY) = widgetHostManager.computeInitialSpan(
            info = draft.provider.info,
            maxCols = state.settings.gridColumns,
            maxRows = state.settings.gridRows
        )
        viewModelScope.launch {
            homeLayoutRepository.placeWidget(
                appWidgetId = draft.appWidgetId,
                providerFlatten = draft.provider.provider.flattenToString(),
                packageName = draft.provider.packageName,
                label = draft.provider.widgetLabel,
                spanX = spanX,
                spanY = spanY,
                preferredPageId = draft.targetPageId,
                columns = state.settings.gridColumns,
                rows = state.settings.gridRows
            )
            statusMessageFlow.value = "Added ${draft.provider.widgetLabel} widget."
        }
    }

    fun reconfigureExistingWidget(appWidgetId: Int) {
        val info = widgetHostManager.getAppWidgetInfo(appWidgetId) ?: return
        val intent = widgetHostManager.createConfigureIntent(info, appWidgetId) ?: return
        _events.tryEmit(LauncherOneShotEvent.ConfigureWidget(appWidgetId, intent))
    }

    fun resizeWidgetBy(item: HomeItemEntity, dx: Int, dy: Int) {
        val state = uiState.value
        val newX = (item.spanX + dx).coerceIn(1, state.settings.gridColumns)
        val newY = (item.spanY + dy).coerceIn(1, state.settings.gridRows)
        if (newX == item.spanX && newY == item.spanY) return
        viewModelScope.launch {
            val outcome = homeLayoutRepository.resizeWidget(
                itemId = item.id,
                newSpanX = newX,
                newSpanY = newY,
                columns = state.settings.gridColumns,
                rows = state.settings.gridRows
            )
            if (outcome is LayoutActionOutcome.Failure) {
                statusMessageFlow.value = "Not enough free grid space to resize widget."
            }
        }
    }

    fun undoLayout() {
        viewModelScope.launch {
            homeLayoutRepository.undo()
        }
    }

    fun redoLayout() {
        viewModelScope.launch {
            homeLayoutRepository.redo()
        }
    }

    fun onGestureInput(input: GestureInput) {
        val state = uiState.value
        val resolution = gestureEngine.resolve(input, state.settings)
        if (!resolution.consumed) return
        executeGestureAction(resolution.action)
    }

    fun executeGestureAction(action: GestureAction) {
        val state = uiState.value
        when (action) {
            GestureAction.NONE -> Unit
            GestureAction.OPEN_DRAWER -> setAllAppsOpen(true)
            GestureAction.OPEN_SEARCH -> setSearchOpen(true)
            GestureAction.OPEN_SETTINGS -> setSettingsOpen(true)
            GestureAction.EXPAND_NOTIFICATIONS -> {
                _events.tryEmit(LauncherOneShotEvent.ExpandNotificationsShade)
            }
            GestureAction.TOGGLE_HOME_LOCK -> {
                updateSettings { it.copy(homeLocked = !it.homeLocked) }
                statusMessageFlow.value = if (!state.settings.homeLocked) {
                    "Home layout locked."
                } else {
                    "Home layout unlocked."
                }
            }
            GestureAction.TOGGLE_DOCK -> {
                updateSettings { it.copy(dockEnabled = !it.dockEnabled) }
            }
            GestureAction.NEXT_PAGE -> {
                val maxIdx = (state.pages.size - 1).coerceAtLeast(0)
                val target = (currentHomePageIndex + 1).coerceAtMost(maxIdx)
                _events.tryEmit(LauncherOneShotEvent.NavigateToHomePage(target))
            }
            GestureAction.PREV_PAGE -> {
                val target = (currentHomePageIndex - 1).coerceAtLeast(0)
                _events.tryEmit(LauncherOneShotEvent.NavigateToHomePage(target))
            }
        }
    }

    fun onSearchQueryChange(newQuery: String) {
        searchQueryFlow.value = newQuery
        val state = uiState.value
        viewModelScope.launch {
            searchResultsFlow.value = searchRepository.search(
                query = newQuery,
                installedApps = state.installedApps,
                settings = state.settings
            )
        }
    }

    fun launchAppFromSearch(app: InstalledApp) {
        if (uiState.value.settings.searchSaveHistory && searchQueryFlow.value.isNotBlank()) {
            viewModelScope.launch { searchRepository.recordRecentSearch(searchQueryFlow.value) }
        }
        launchApp(app.componentName, app.packageName)
    }

    fun callContact(contact: ContactSearchResult) {
        _events.tryEmit(
            LauncherOneShotEvent.LaunchIntent(searchRepository.createContactDialIntent(contact.phoneNumber))
        )
    }

    fun launchWebSearch(query: String) {
        val state = uiState.value
        if (state.settings.searchSaveHistory && query.isNotBlank()) {
            viewModelScope.launch { searchRepository.recordRecentSearch(query) }
        }
        _events.tryEmit(
            LauncherOneShotEvent.LaunchIntent(
                searchRepository.createWebSearchIntent(query, state.settings.searchProvider)
            )
        )
    }

    fun requestContactsPermission() {
        _events.tryEmit(LauncherOneShotEvent.RequestContactsPermission)
    }

    fun clearSearchHistory() {
        viewModelScope.launch {
            searchRepository.clearRecentSearches()
            statusMessageFlow.value = "Search history cleared."
        }
    }

    fun openNotificationAccessSettings() {
        _events.tryEmit(
            LauncherOneShotEvent.LaunchIntent(notificationBadgeRepository.createNotificationAccessIntent())
        )
    }

    fun toggleMediaPlayPause() {
        notificationBadgeRepository.togglePlayPause()
    }

    fun skipMediaNext() {
        notificationBadgeRepository.skipNext()
    }

    fun skipMediaPrevious() {
        notificationBadgeRepository.skipPrevious()
    }

    fun exportBackupToUri(uri: Uri) {
        viewModelScope.launch {
            backupManager.exportToUri(uri)
                .onSuccess { preview ->
                    statusMessageFlow.value =
                        "Backup exported (${preview.pageCount} pages, ${preview.itemCount} items)."
                }
                .onFailure { err ->
                    statusMessageFlow.value = "Export failed: ${err.message ?: "unknown error"}"
                }
        }
    }

    fun validateBackupFromUri(uri: Uri) {
        viewModelScope.launch {
            when (val res = backupManager.validateBackupUri(uri)) {
                is BackupValidationResult.Valid -> {
                    pendingBackupFlow.value = res.preview to res.payload
                }
                is BackupValidationResult.Invalid -> {
                    statusMessageFlow.value = "Invalid backup: ${res.reason}"
                }
            }
        }
    }

    fun confirmPendingBackupRestore() {
        val pending = pendingBackupFlow.value ?: return
        pendingBackupFlow.value = null
        viewModelScope.launch {
            when (
                val res = backupManager.applyValidatedBackup(pending.second) { clearedIds ->
                    clearedIds.forEach { widgetHostManager.deleteAppWidgetId(it) }
                }
            ) {
                is RestoreResult.Success -> {
                    iconCache.clear()
                    statusMessageFlow.value = buildString {
                        append("Restored ${res.pagesRestored} pages and ${res.itemsRestored} items.")
                        if (res.widgetsRemovedCount > 0) {
                            append(" (${res.widgetsRemovedCount} widgets require manual re-add.)")
                        }
                    }
                }
                is RestoreResult.Failure -> {
                    statusMessageFlow.value = res.reason
                }
            }
        }
    }

    fun cancelPendingBackupRestore() {
        pendingBackupFlow.value = null
    }

    fun clearIconCache() {
        iconCache.clear()
        iconPackManager.invalidateCache()
        statusMessageFlow.value = "Icon cache cleared."
    }

    fun buildIconCacheKey(componentName: String): String {
        val state = uiState.value
        val ov = state.overrides[componentName]
        return packageHelper.buildIconCacheKey(
            componentNameString = componentName,
            override = ov,
            globalIconPackPkg = state.settings.iconPackPackage,
            iconShape = state.settings.iconShape,
            monochrome = state.settings.monochromeThemedIcons,
            accentArgb = Color(state.settings.accentColorArgb).toArgb()
        )
    }

    suspend fun loadIcon(componentName: String, packageName: String): ImageBitmap? {
        val state = uiState.value
        val ov = state.overrides[componentName]
        return withContext(Dispatchers.IO) {
            appRepository.loadIcon(
                componentName = componentName,
                packageName = packageName,
                override = ov,
                globalIconPackPkg = state.settings.iconPackPackage,
                iconShape = state.settings.iconShape,
                monochrome = state.settings.monochromeThemedIcons,
                accentArgb = Color(state.settings.accentColorArgb).toArgb()
            )
        }
    }

    private data class CoreData(
        val settings: AliumSettings,
        val pages: List<HomePageEntity>,
        val items: List<HomeItemEntity>,
        val folders: Map<Long, FolderEntity>,
        val overrides: Map<String, AppOverrideEntity>
    )

    private data class LiveSignals(
        val apps: List<InstalledApp>,
        val isLoading: Boolean,
        val badges: Map<String, NotificationSummary>,
        val media: ActiveMediaInfo?,
        val notificationPerm: Boolean
    )

    private data class OverlayFlags(
        val allApps: Boolean,
        val search: Boolean,
        val settings: Boolean,
        val homeMenu: Boolean,
        val widgets: Boolean
    )

    private data class InteractionState(
        val openFolderId: Long?,
        val movingItem: HomeItemEntity?,
        val editingWidgetId: Long?,
        val contextTarget: AppActionTarget?,
        val editTarget: AppActionTarget?
    )

    private data class AuxState(
        val undoRedo: LayoutUndoRedoState,
        val packs: List<IconPackInfo>,
        val query: String,
        val results: UnifiedSearchResults,
        val recents: List<String>
    )

    private data class StatusMeta(
        val isDefault: Boolean,
        val contactsPerm: Boolean,
        val shortcuts: List<AppShortcutItem>,
        val pendingBackupPreview: BackupPreview?,
        val statusMessage: String?
    )

    class Factory(
        private val settingsRepository: SettingsRepository,
        private val appRepository: AppRepository,
        private val homeLayoutRepository: HomeLayoutRepository,
        private val packageHelper: LauncherPackageHelper,
        private val iconCache: IconCache,
        private val iconPackManager: IconPackManager,
        private val notificationBadgeRepository: NotificationBadgeRepository,
        private val widgetHostManager: AliumWidgetHostManager,
        private val gestureEngine: GestureEngine,
        private val searchRepository: SearchRepository,
        private val backupManager: BackupManager
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return HomeViewModel(
                settingsRepository = settingsRepository,
                appRepository = appRepository,
                homeLayoutRepository = homeLayoutRepository,
                packageHelper = packageHelper,
                iconCache = iconCache,
                iconPackManager = iconPackManager,
                notificationBadgeRepository = notificationBadgeRepository,
                widgetHostManager = widgetHostManager,
                gestureEngine = gestureEngine,
                searchRepository = searchRepository,
                backupManager = backupManager
            ) as T
        }
    }
}
