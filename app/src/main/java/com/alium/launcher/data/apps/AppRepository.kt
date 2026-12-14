package com.alium.launcher.data.apps

import android.content.Intent
import android.content.pm.LauncherApps
import android.os.UserHandle
import com.alium.launcher.data.db.AppOverrideEntity
import com.alium.launcher.data.db.HomeDao
import com.alium.launcher.data.settings.IconShape
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class AppRepository(
    private val packageHelper: LauncherPackageHelper,
    private val iconCache: IconCache,
    private val homeDao: HomeDao,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) {

    private val repoScope = CoroutineScope(SupervisorJob() + ioDispatcher)

    private val _installedApps = MutableStateFlow<List<InstalledApp>>(emptyList())
    val installedApps: StateFlow<List<InstalledApp>> = _installedApps.asStateFlow()

    private val _isLoading = MutableStateFlow(true)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _removedPackages = MutableStateFlow<String?>(null)
    val removedPackages: StateFlow<String?> = _removedPackages.asStateFlow()

    private var callbackRegistered = false

    fun observeAppOverrides(): Flow<List<AppOverrideEntity>> = homeDao.observeAppOverrides()

    private val packageCallback = object : LauncherApps.Callback() {
        override fun onPackageRemoved(packageName: String, user: UserHandle) {
            iconCache.invalidatePackage(packageName)
            _removedPackages.value = packageName
            repoScope.launch {
                homeDao.deleteItemsByPackage(packageName)
                _installedApps.value = packageHelper.queryInstalledApps()
            }
        }

        override fun onPackageAdded(packageName: String, user: UserHandle) {
            iconCache.invalidatePackage(packageName)
            refreshAppsAsync()
        }

        override fun onPackageChanged(packageName: String, user: UserHandle) {
            iconCache.invalidatePackage(packageName)
            refreshAppsAsync()
        }

        override fun onPackagesAvailable(
            packageNames: Array<out String>,
            user: UserHandle,
            replacing: Boolean
        ) {
            packageNames.forEach { iconCache.invalidatePackage(it) }
            refreshAppsAsync()
        }

        override fun onPackagesUnavailable(
            packageNames: Array<out String>,
            user: UserHandle,
            replacing: Boolean
        ) {
            packageNames.forEach { iconCache.invalidatePackage(it) }
            refreshAppsAsync()
        }
    }

    suspend fun loadAppsAsync(): List<InstalledApp> = withContext(ioDispatcher) {
        _isLoading.value = true
        val apps = packageHelper.queryInstalledApps()
        _installedApps.value = apps
        _isLoading.value = false
        apps
    }

    fun startObservingPackages() {
        if (!callbackRegistered) {
            packageHelper.registerPackageCallback(packageCallback)
            callbackRegistered = true
        }
    }

    fun stopObservingPackages() {
        if (callbackRegistered) {
            packageHelper.unregisterPackageCallback(packageCallback)
            callbackRegistered = false
        }
    }

    suspend fun loadIcon(
        componentName: String,
        packageName: String,
        override: AppOverrideEntity? = null,
        globalIconPackPkg: String? = null,
        iconShape: IconShape = IconShape.SQUIRCLE,
        monochrome: Boolean = false,
        accentArgb: Int = 0xFFE2E8F0.toInt()
    ) = withContext(ioDispatcher) {
        packageHelper.loadAppIcon(
            componentNameString = componentName,
            packageName = packageName,
            override = override,
            globalIconPackPkg = globalIconPackPkg,
            iconShape = iconShape,
            monochrome = monochrome,
            accentArgb = accentArgb
        )
    }

    fun launchApp(componentName: String, packageName: String): Boolean {
        val launched = packageHelper.launchApp(componentName, packageName)
        if (launched) {
            repoScope.launch {
                homeDao.recordAppLaunch(componentName, System.currentTimeMillis())
            }
        }
        return launched
    }

    suspend fun getShortcuts(packageName: String, componentName: String? = null): List<AppShortcutItem> =
        withContext(ioDispatcher) {
            packageHelper.queryAppShortcuts(packageName, componentName)
        }

    fun launchShortcut(packageName: String, shortcutId: String): Boolean {
        return packageHelper.launchShortcut(packageName, shortcutId)
    }

    fun openAppInfo(packageName: String): Boolean = packageHelper.openAppInfo(packageName)

    fun createUninstallIntent(packageName: String): Intent = packageHelper.createUninstallIntent(packageName)

    suspend fun saveAppOverride(override: AppOverrideEntity) = withContext(ioDispatcher) {
        homeDao.upsertAppOverride(override)
        iconCache.invalidatePackage(override.componentName.substringBefore('/'))
    }

    suspend fun setAppHidden(componentName: String, hidden: Boolean) = withContext(ioDispatcher) {
        val existing = homeDao.getAppOverride(componentName) ?: AppOverrideEntity(componentName = componentName)
        homeDao.upsertAppOverride(existing.copy(isHidden = hidden))
    }

    suspend fun setAppCategory(componentName: String, categoryTag: String?) = withContext(ioDispatcher) {
        val existing = homeDao.getAppOverride(componentName) ?: AppOverrideEntity(componentName = componentName)
        homeDao.upsertAppOverride(existing.copy(categoryTag = categoryTag?.takeIf { it.isNotBlank() }))
    }

    suspend fun setAppBadgesEnabled(componentName: String, enabled: Boolean) = withContext(ioDispatcher) {
        val existing = homeDao.getAppOverride(componentName) ?: AppOverrideEntity(componentName = componentName)
        homeDao.upsertAppOverride(existing.copy(badgesEnabled = enabled))
    }

    suspend fun updateCustomLabelAndIcon(
        componentName: String,
        customLabel: String?,
        customIconUri: String?,
        customIconPackPkg: String?,
        customIconDrawable: String?
    ) = withContext(ioDispatcher) {
        val existing = homeDao.getAppOverride(componentName) ?: AppOverrideEntity(componentName = componentName)
        homeDao.upsertAppOverride(
            existing.copy(
                customLabel = customLabel?.takeIf { it.isNotBlank() },
                customIconUri = customIconUri?.takeIf { it.isNotBlank() },
                customIconPackPkg = customIconPackPkg?.takeIf { it.isNotBlank() },
                customIconDrawable = customIconDrawable?.takeIf { it.isNotBlank() }
            )
        )
        iconCache.invalidatePackage(componentName.substringBefore('/'))
    }

    private fun refreshAppsAsync() {
        repoScope.launch {
            _installedApps.value = packageHelper.queryInstalledApps()
        }
    }
}
