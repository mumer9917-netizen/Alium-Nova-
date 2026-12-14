package com.alium.launcher.data.apps

import android.content.pm.LauncherApps
import android.os.UserHandle
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class AppRepository(
    private val packageHelper: LauncherPackageHelper,
    private val iconCache: IconCache,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) {

    private val repoScope = CoroutineScope(SupervisorJob() + ioDispatcher)

    private val _installedApps = MutableStateFlow<List<InstalledApp>>(emptyList())
    val installedApps: StateFlow<List<InstalledApp>> = _installedApps.asStateFlow()

    private val _isLoading = MutableStateFlow(true)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private var callbackRegistered = false

    private val packageCallback = object : LauncherApps.Callback() {
        override fun onPackageRemoved(packageName: String, user: UserHandle) {
            iconCache.invalidatePackage(packageName)
            refreshAppsAsync()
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

    suspend fun loadIcon(componentName: String, packageName: String) = withContext(ioDispatcher) {
        packageHelper.loadAppIcon(componentName, packageName)
    }

    fun launchApp(componentName: String, packageName: String): Boolean {
        return packageHelper.launchApp(componentName, packageName)
    }

    private fun refreshAppsAsync() {
        repoScope.launch {
            _installedApps.value = packageHelper.queryInstalledApps()
        }
    }
}
