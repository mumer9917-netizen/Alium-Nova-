package com.alium.launcher.di

import android.content.Context
import com.alium.launcher.data.apps.AppRepository
import com.alium.launcher.data.apps.IconCache
import com.alium.launcher.data.apps.LauncherPackageHelper
import com.alium.launcher.data.db.AliumDatabase
import com.alium.launcher.data.home.HomeLayoutRepository
import com.alium.launcher.data.settings.SettingsRepository
import com.alium.launcher.domain.grid.GridEngine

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

    val iconCache: IconCache by lazy {
        IconCache()
    }

    val packageHelper: LauncherPackageHelper by lazy {
        LauncherPackageHelper(
            context = appContext,
            iconCache = iconCache
        )
    }

    val appRepository: AppRepository by lazy {
        AppRepository(
            packageHelper = packageHelper,
            iconCache = iconCache
        )
    }

    val homeLayoutRepository: HomeLayoutRepository by lazy {
        HomeLayoutRepository(
            homeDao = database.homeDao(),
            gridEngine = gridEngine
        )
    }

    fun onTrimMemory(level: Int) {
        iconCache.onTrimMemory(level)
    }
}
