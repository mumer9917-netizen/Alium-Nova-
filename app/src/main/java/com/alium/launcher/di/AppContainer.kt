package com.alium.launcher.di

import android.content.Context
import com.alium.launcher.data.apps.AppRepository
import com.alium.launcher.data.apps.IconCache
import com.alium.launcher.data.apps.LauncherPackageHelper
import com.alium.launcher.data.db.AliumDatabase
import com.alium.launcher.data.home.HomeLayoutRepository
import com.alium.launcher.data.icons.IconPackManager
import com.alium.launcher.data.notifications.NotificationBadgeRepository
import com.alium.launcher.data.search.SearchRepository
import com.alium.launcher.data.settings.SettingsRepository
import com.alium.launcher.data.widgets.AliumWidgetHostManager
import com.alium.launcher.domain.gesture.GestureEngine
import com.alium.launcher.domain.grid.GridEngine
import com.alium.launcher.domain.search.SearchEngine

/**
 * Hilt-free manual dependency injection container for ALIUM.
 */
class AppContainer(context: Context) {

    private val appContext: Context = context.applicationContext

    val database: AliumDatabase by lazy {
        AliumDatabase.build(appContext)
    }

    val settingsRepository: SettingsRepository by lazy {
        SettingsRepository(appContext)
    }

    val gridEngine: GridEngine by lazy {
        GridEngine()
    }

    val gestureEngine: GestureEngine by lazy {
        GestureEngine()
    }

    val searchEngine: SearchEngine by lazy {
        SearchEngine()
    }

    val iconCache: IconCache by lazy {
        IconCache()
    }

    val iconPackManager: IconPackManager by lazy {
        IconPackManager(appContext)
    }

    val notificationBadgeRepository: NotificationBadgeRepository by lazy {
        NotificationBadgeRepository(appContext)
    }

    val widgetHostManager: AliumWidgetHostManager by lazy {
        AliumWidgetHostManager(appContext)
    }

    val packageHelper: LauncherPackageHelper by lazy {
        LauncherPackageHelper(
            context = appContext,
            iconCache = iconCache,
            iconPackManager = iconPackManager
        )
    }

    val appRepository: AppRepository by lazy {
        AppRepository(
            packageHelper = packageHelper,
            iconCache = iconCache,
            homeDao = database.homeDao()
        )
    }

    val homeLayoutRepository: HomeLayoutRepository by lazy {
        HomeLayoutRepository(
            homeDao = database.homeDao(),
            gridEngine = gridEngine
        )
    }

    val searchRepository: SearchRepository by lazy {
        SearchRepository(
            context = appContext,
            appRepository = appRepository,
            searchEngine = searchEngine
        )
    }

    val backupManager: com.alium.launcher.data.backup.BackupManager by lazy {
        com.alium.launcher.data.backup.BackupManager(
            context = appContext,
            homeDao = database.homeDao(),
            settingsRepository = settingsRepository
        )
    }

    fun onTrimMemory(level: Int) {
        iconCache.onTrimMemory(level)
    }
}
