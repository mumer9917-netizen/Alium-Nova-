package com.alium.launcher.data.home

import com.alium.launcher.data.apps.InstalledApp
import com.alium.launcher.data.db.HomeDao
import com.alium.launcher.data.db.HomeItemEntity
import com.alium.launcher.data.db.HomePageEntity
import com.alium.launcher.domain.grid.GridCellItem
import com.alium.launcher.domain.grid.GridEngine
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

class HomeLayoutRepository(
    private val homeDao: HomeDao,
    private val gridEngine: GridEngine,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) {

    fun observePages(): Flow<List<HomePageEntity>> = homeDao.observePages()

    fun observeItems(): Flow<List<HomeItemEntity>> = homeDao.observeAllItems()

    suspend fun seedInitialLayoutIfNeeded(
        installedApps: List<InstalledApp>,
        columns: Int,
        rows: Int,
        dockColumns: Int
    ) = withContext(ioDispatcher) {
        if (installedApps.isEmpty()) return@withContext
        if (homeDao.getPagesOnce().isNotEmpty()) return@withContext

        val defaultPage = HomePageEntity(orderIndex = 0, isDefault = true)
        val seedItems = mutableListOf<HomeItemEntity>()

        val dockApps = pickDefaultDockApps(installedApps, dockColumns)
        val dockComponentSet = dockApps.mapTo(mutableSetOf()) { it.componentName }

        dockApps.forEachIndexed { index, app ->
            seedItems += HomeItemEntity(
                container = HomeItemEntity.CONTAINER_DOCK,
                pageId = 0L,
                folderId = HomeItemEntity.NO_FOLDER,
                itemType = HomeItemEntity.TYPE_APP,
                componentName = app.componentName,
                packageName = app.packageName,
                label = app.label,
                cellX = index,
                cellY = 0,
                spanX = 1,
                spanY = 1,
                uniqueSlotKey = "app:${app.componentName}"
            )
        }

        val homeCandidates = installedApps
            .filterNot { it.componentName in dockComponentSet }
            .take((columns * 2).coerceAtMost(columns * rows))

        val placedGridItems = mutableListOf<GridCellItem>()
        var syntheticId = 1L
        for (app in homeCandidates) {
            val spot = gridEngine.findFreeSpot(
                columns = columns,
                rows = rows,
                pagesInOrder = listOf(1L),
                itemsByPage = mapOf(1L to placedGridItems),
                preferredPageId = 1L
            )
            if (!spot.requiresNewPage) {
                placedGridItems += GridCellItem(
                    id = syntheticId++,
                    pageId = 1L,
                    cellX = spot.cellX,
                    cellY = spot.cellY
                )
                seedItems += HomeItemEntity(
                    container = HomeItemEntity.CONTAINER_HOME,
                    pageId = 0L,
                    folderId = HomeItemEntity.NO_FOLDER,
                    itemType = HomeItemEntity.TYPE_APP,
                    componentName = app.componentName,
                    packageName = app.packageName,
                    label = app.label,
                    cellX = spot.cellX,
                    cellY = spot.cellY,
                    spanX = 1,
                    spanY = 1,
                    uniqueSlotKey = "app:${app.componentName}"
                )
            }
        }

        homeDao.seedInitialLayoutIfEmpty(
            pages = listOf(defaultPage),
            items = seedItems
        )
    }

    private fun pickDefaultDockApps(
        installedApps: List<InstalledApp>,
        dockColumns: Int
    ): List<InstalledApp> {
        val preferredKeywords = listOf("phone", "dialer", "message", "chrome", "browser", "camera")
        val picked = mutableListOf<InstalledApp>()
        for (keyword in preferredKeywords) {
            if (picked.size >= dockColumns) break
            val match = installedApps.firstOrNull { app ->
                app !in picked &&
                    (app.label.lowercase().contains(keyword) ||
                        app.packageName.lowercase().contains(keyword))
            }
            if (match != null) {
                picked += match
            }
        }
        for (app in installedApps) {
            if (picked.size >= dockColumns) break
            if (app !in picked) {
                picked += app
            }
        }
        return picked
    }
}
