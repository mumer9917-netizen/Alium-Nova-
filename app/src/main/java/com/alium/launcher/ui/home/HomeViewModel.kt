package com.alium.launcher.ui.home

import android.content.Intent
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.alium.launcher.data.apps.AppRepository
import com.alium.launcher.data.apps.IconCache
import com.alium.launcher.data.apps.InstalledApp
import com.alium.launcher.data.apps.LauncherPackageHelper
import com.alium.launcher.data.db.HomeItemEntity
import com.alium.launcher.data.db.HomePageEntity
import com.alium.launcher.data.home.HomeLayoutRepository
import com.alium.launcher.data.settings.AliumSettings
import com.alium.launcher.data.settings.SettingsRepository
import com.alium.launcher.data.settings.ThemeMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

@Immutable
data class HomeUiState(
    val settings: AliumSettings = AliumSettings(),
    val pages: List<HomePageEntity> = emptyList(),
    val homeItems: List<HomeItemEntity> = emptyList(),
    val dockItems: List<HomeItemEntity> = emptyList(),
    val installedApps: List<InstalledApp> = emptyList(),
    val isLoadingApps: Boolean = true,
    val isDefaultLauncher: Boolean = false,
    val isAllAppsOpen: Boolean = false,
    val launchError: Boolean = false
)

class HomeViewModel(
    private val settingsRepository: SettingsRepository,
    private val appRepository: AppRepository,
    private val homeLayoutRepository: HomeLayoutRepository,
    private val packageHelper: LauncherPackageHelper,
    val iconCache: IconCache
) : ViewModel() {

    private val reloadMutex = Mutex()
    private val isDefaultLauncherFlow = MutableStateFlow(packageHelper.isDefaultLauncher())
    private val isAllAppsOpenFlow = MutableStateFlow(false)
    private val launchErrorFlow = MutableStateFlow(false)

    private val layoutTupleFlow = combine(
        settingsRepository.settingsFlow.onStart { emit(AliumSettings()) },
        homeLayoutRepository.observePages().onStart { emit(emptyList()) },
        homeLayoutRepository.observeItems().onStart { emit(emptyList()) }
    ) { settings, pages, items ->
        Triple(settings, pages, items)
    }

    private val appsTupleFlow = combine(
        appRepository.installedApps,
        appRepository.isLoading,
        isDefaultLauncherFlow,
        isAllAppsOpenFlow,
        launchErrorFlow
    ) { apps, loading, isDefault, allAppsOpen, launchError ->
        AppsUiMeta(
            apps = apps,
            isLoading = loading,
            isDefaultLauncher = isDefault,
            isAllAppsOpen = allAppsOpen,
            launchError = launchError
        )
    }

    val uiState: StateFlow<HomeUiState> = combine(layoutTupleFlow, appsTupleFlow) { layout, meta ->
        val (settings, pages, items) = layout
        val defaultPageId = pages.firstOrNull()?.id
        val homeItems = items.filter {
            it.container == HomeItemEntity.CONTAINER_HOME &&
                (defaultPageId == null || it.pageId == defaultPageId)
        }
        val dockItems = items
            .filter { it.container == HomeItemEntity.CONTAINER_DOCK }
            .sortedBy { it.cellX }

        HomeUiState(
            settings = settings,
            pages = pages,
            homeItems = homeItems,
            dockItems = dockItems,
            installedApps = meta.apps,
            isLoadingApps = meta.isLoading,
            isDefaultLauncher = meta.isDefaultLauncher,
            isAllAppsOpen = meta.isAllAppsOpen,
            launchError = meta.launchError
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = HomeUiState()
    )

    init {
        reloadInstalledApps()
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

    fun onLauncherResumed() {
        appRepository.startObservingPackages()
        refreshDefaultLauncherStatus()
        reloadInstalledApps()
    }

    fun onLauncherPaused() {
        appRepository.stopObservingPackages()
    }

    fun refreshDefaultLauncherStatus() {
        isDefaultLauncherFlow.value = packageHelper.isDefaultLauncher()
    }

    fun createDefaultHomeIntent(): Intent = packageHelper.createDefaultHomeChooserIntent()

    fun setAllAppsOpen(open: Boolean) {
        isAllAppsOpenFlow.value = open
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

    fun launchApp(componentName: String, packageName: String) {
        val launched = appRepository.launchApp(componentName, packageName)
        if (!launched) {
            launchErrorFlow.value = true
        } else {
            isAllAppsOpenFlow.value = false
        }
    }

    fun dismissLaunchError() {
        launchErrorFlow.value = false
    }

    suspend fun loadIcon(componentName: String, packageName: String) =
        appRepository.loadIcon(componentName, packageName)

    private data class AppsUiMeta(
        val apps: List<InstalledApp>,
        val isLoading: Boolean,
        val isDefaultLauncher: Boolean,
        val isAllAppsOpen: Boolean,
        val launchError: Boolean
    )

    class Factory(
        private val settingsRepository: SettingsRepository,
        private val appRepository: AppRepository,
        private val homeLayoutRepository: HomeLayoutRepository,
        private val packageHelper: LauncherPackageHelper,
        private val iconCache: IconCache
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return HomeViewModel(
                settingsRepository = settingsRepository,
                appRepository = appRepository,
                homeLayoutRepository = homeLayoutRepository,
                packageHelper = packageHelper,
                iconCache = iconCache
            ) as T
        }
    }
}
