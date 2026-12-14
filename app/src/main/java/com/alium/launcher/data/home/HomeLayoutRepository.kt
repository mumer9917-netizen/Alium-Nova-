package com.alium.launcher.data.home

import com.alium.launcher.data.apps.AppShortcutItem
import com.alium.launcher.data.apps.InstalledApp
import com.alium.launcher.data.db.FolderEntity
import com.alium.launcher.data.db.HomeDao
import com.alium.launcher.data.db.HomeItemEntity
import com.alium.launcher.data.db.HomePageEntity
import com.alium.launcher.data.settings.GestureAction
import com.alium.launcher.domain.grid.GridCellItem
import com.alium.launcher.domain.grid.GridEngine
import com.alium.launcher.domain.grid.GridOperationResult
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

data class LayoutUndoRedoState(
    val canUndo: Boolean = false,
    val canRedo: Boolean = false
)

sealed interface LayoutActionOutcome {
    data object Success : LayoutActionOutcome
    data class WidgetRemoved(val appWidgetId: Int) : LayoutActionOutcome
    data class Failure(val message: String) : LayoutActionOutcome
}

class HomeLayoutRepository(
    private val homeDao: HomeDao,
    private val gridEngine: GridEngine,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) {

    private data class LayoutSnapshot(
        val pages: List<HomePageEntity>,
        val folders: List<FolderEntity>,
        val items: List<HomeItemEntity>
    )

    private val undoStack = ArrayDeque<LayoutSnapshot>()
    private val redoStack = ArrayDeque<LayoutSnapshot>()

    private val _undoRedoState = MutableStateFlow(LayoutUndoRedoState())
    val undoRedoState: StateFlow<LayoutUndoRedoState> = _undoRedoState.asStateFlow()

    fun observePages(): Flow<List<HomePageEntity>> = homeDao.observePages()

    fun observeItems(): Flow<List<HomeItemEntity>> = homeDao.observeAllItems()

    fun observeFolders(): Flow<List<FolderEntity>> = homeDao.observeFolders()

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
                uniqueSlotKey = "dock:app:${app.componentName}:$index"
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
                    uniqueSlotKey = "home:app:${app.componentName}:${spot.cellX}:${spot.cellY}"
                )
            }
        }

        homeDao.seedInitialLayoutIfEmpty(
            pages = listOf(defaultPage),
            items = seedItems
        )
    }

    suspend fun addPage(): Long = withContext(ioDispatcher) {
        pushUndoSnapshot()
        val pages = homeDao.getPagesOnce()
        val nextOrder = (pages.maxOfOrNull { it.orderIndex } ?: -1) + 1
        homeDao.insertPage(
            HomePageEntity(
                orderIndex = nextOrder,
                isDefault = pages.isEmpty()
            )
        )
    }

    suspend fun removePage(pageId: Long): List<Int> = withContext(ioDispatcher) {
        val pages = homeDao.getPagesOnce()
        if (pages.size <= 1) return@withContext emptyList()
        pushUndoSnapshot()
        val removedWidgetIds = homeDao.getAllItemsOnce()
            .filter {
                it.container == HomeItemEntity.CONTAINER_HOME &&
                    it.pageId == pageId &&
                    it.itemType == HomeItemEntity.TYPE_WIDGET &&
                    it.appWidgetId != HomeItemEntity.NO_WIDGET_ID
            }
            .map { it.appWidgetId }

        homeDao.deleteHomeItemsOnPage(pageId)
        homeDao.deletePageById(pageId)

        val remaining = homeDao.getPagesOnce().sortedBy { it.orderIndex }
        val reindexed = remaining.mapIndexed { idx, p ->
            p.copy(orderIndex = idx, isDefault = idx == 0)
        }
        homeDao.updatePages(reindexed)
        removedWidgetIds
    }

    suspend fun pinAppToHome(
        app: InstalledApp,
        preferredPageId: Long,
        columns: Int,
        rows: Int
    ): LayoutActionOutcome = withContext(ioDispatcher) {
        pushUndoSnapshot()
        val pages = ensureAtLeastOnePage()
        val allHomeItems = homeDao.getAllItemsOnce()
            .filter { it.container == HomeItemEntity.CONTAINER_HOME }

        val pagesOrder = pages.sortedBy { it.orderIndex }.map { it.id }
        val itemsByPage = allHomeItems.groupBy { it.pageId }.mapValues { (_, list) ->
            list.map { it.toGridCellItem() }
        }
        val spot = gridEngine.findFreeSpot(
            columns = columns,
            rows = rows,
            pagesInOrder = pagesOrder,
            itemsByPage = itemsByPage,
            preferredPageId = preferredPageId
        )

        val targetPageId = if (spot.requiresNewPage || spot.pageId == null) {
            homeDao.insertPage(
                HomePageEntity(
                    orderIndex = pages.size,
                    isDefault = false
                )
            )
        } else {
            spot.pageId
        }

        homeDao.insertItem(
            HomeItemEntity(
                container = HomeItemEntity.CONTAINER_HOME,
                pageId = targetPageId,
                folderId = HomeItemEntity.NO_FOLDER,
                itemType = HomeItemEntity.TYPE_APP,
                componentName = app.componentName,
                packageName = app.packageName,
                label = app.label,
                cellX = spot.cellX,
                cellY = spot.cellY,
                spanX = 1,
                spanY = 1,
                uniqueSlotKey = "home:app:${app.componentName}:${System.nanoTime()}"
            )
        )
        LayoutActionOutcome.Success
    }

    suspend fun pinShortcutToHome(
        shortcut: AppShortcutItem,
        preferredPageId: Long,
        columns: Int,
        rows: Int
    ): LayoutActionOutcome = withContext(ioDispatcher) {
        pushUndoSnapshot()
        val pages = ensureAtLeastOnePage()
        val allHomeItems = homeDao.getAllItemsOnce()
            .filter { it.container == HomeItemEntity.CONTAINER_HOME }
        val pagesOrder = pages.sortedBy { it.orderIndex }.map { it.id }
        val itemsByPage = allHomeItems.groupBy { it.pageId }.mapValues { (_, list) ->
            list.map { it.toGridCellItem() }
        }
        val spot = gridEngine.findFreeSpot(
            columns = columns,
            rows = rows,
            pagesInOrder = pagesOrder,
            itemsByPage = itemsByPage,
            preferredPageId = preferredPageId
        )
        val targetPageId = if (spot.requiresNewPage || spot.pageId == null) {
            homeDao.insertPage(HomePageEntity(orderIndex = pages.size, isDefault = false))
        } else {
            spot.pageId
        }

        homeDao.insertItem(
            HomeItemEntity(
                container = HomeItemEntity.CONTAINER_HOME,
                pageId = targetPageId,
                folderId = HomeItemEntity.NO_FOLDER,
                itemType = HomeItemEntity.TYPE_SHORTCUT,
                componentName = "${shortcut.packageName}#shortcut:${shortcut.id}",
                packageName = shortcut.packageName,
                label = shortcut.shortLabel,
                cellX = spot.cellX,
                cellY = spot.cellY,
                spanX = 1,
                spanY = 1,
                uniqueSlotKey = "shortcut:${shortcut.packageName}:${shortcut.id}:${System.nanoTime()}"
            )
        )
        LayoutActionOutcome.Success
    }

    suspend fun placeWidget(
        appWidgetId: Int,
        providerFlatten: String,
        packageName: String,
        label: String,
        spanX: Int,
        spanY: Int,
        preferredPageId: Long,
        columns: Int,
        rows: Int
    ): LayoutActionOutcome = withContext(ioDispatcher) {
        pushUndoSnapshot()
        val safeSpanX = spanX.coerceIn(1, columns)
        val safeSpanY = spanY.coerceIn(1, rows)
        val pages = ensureAtLeastOnePage()
        val allHomeItems = homeDao.getAllItemsOnce()
            .filter { it.container == HomeItemEntity.CONTAINER_HOME }
        val pagesOrder = pages.sortedBy { it.orderIndex }.map { it.id }
        val itemsByPage = allHomeItems.groupBy { it.pageId }.mapValues { (_, list) ->
            list.map { it.toGridCellItem() }
        }

        val spot = gridEngine.findFreeSpot(
            columns = columns,
            rows = rows,
            pagesInOrder = pagesOrder,
            itemsByPage = itemsByPage,
            preferredPageId = preferredPageId,
            spanX = safeSpanX,
            spanY = safeSpanY
        )

        val targetPageId = if (spot.requiresNewPage || spot.pageId == null) {
            homeDao.insertPage(HomePageEntity(orderIndex = pages.size, isDefault = false))
        } else {
            spot.pageId
        }

        homeDao.insertItem(
            HomeItemEntity(
                container = HomeItemEntity.CONTAINER_HOME,
                pageId = targetPageId,
                folderId = HomeItemEntity.NO_FOLDER,
                itemType = HomeItemEntity.TYPE_WIDGET,
                componentName = providerFlatten,
                packageName = packageName,
                label = label,
                cellX = spot.cellX,
                cellY = spot.cellY,
                spanX = safeSpanX,
                spanY = safeSpanY,
                appWidgetId = appWidgetId,
                uniqueSlotKey = "widget:$appWidgetId"
            )
        )
        LayoutActionOutcome.Success
    }

    suspend fun resizeWidget(
        itemId: Long,
        newSpanX: Int,
        newSpanY: Int,
        columns: Int,
        rows: Int
    ): LayoutActionOutcome = withContext(ioDispatcher) {
        val target = homeDao.getItemById(itemId)
            ?: return@withContext LayoutActionOutcome.Failure("Widget not found")
        val pageItems = homeDao.getAllItemsOnce()
            .filter { it.container == HomeItemEntity.CONTAINER_HOME && it.pageId == target.pageId }
            .map { it.toGridCellItem() }

        return@withContext when (
            val result = gridEngine.resize(
                columns = columns,
                rows = rows,
                allItems = pageItems,
                itemId = itemId,
                newSpanX = newSpanX,
                newSpanY = newSpanY
            )
        ) {
            is GridOperationResult.Success -> {
                pushUndoSnapshot()
                homeDao.updateItem(target.copy(spanX = newSpanX, spanY = newSpanY))
                LayoutActionOutcome.Success
            }
            is GridOperationResult.Failure -> LayoutActionOutcome.Failure(result.reason)
        }
    }

    suspend fun moveItemToHomeCell(
        itemId: Long,
        targetPageId: Long,
        targetX: Int,
        targetY: Int,
        columns: Int,
        rows: Int,
        defaultFolderLayout: String = FolderEntity.LAYOUT_GRID
    ): LayoutActionOutcome = withContext(ioDispatcher) {
        val dragged = homeDao.getItemById(itemId)
            ?: return@withContext LayoutActionOutcome.Failure("Item not found")

        val allItems = homeDao.getAllItemsOnce()
        val destinationHomeItems = allItems.filter {
            it.container == HomeItemEntity.CONTAINER_HOME && it.pageId == targetPageId
        }

        // Check if dropping a 1x1 app onto another 1x1 app or existing folder to fold/insert
        if (dragged.spanX == 1 && dragged.spanY == 1 &&
            (dragged.itemType == HomeItemEntity.TYPE_APP || dragged.itemType == HomeItemEntity.TYPE_SHORTCUT)
        ) {
            val occupant = destinationHomeItems.firstOrNull { other ->
                other.id != dragged.id &&
                    targetX in other.cellX until (other.cellX + other.spanX) &&
                    targetY in other.cellY until (other.cellY + other.spanY)
            }
            if (occupant != null && occupant.itemType == HomeItemEntity.TYPE_FOLDER) {
                return@withContext moveItemIntoFolderInternal(dragged, occupant.folderId)
            }
            if (occupant != null &&
                (occupant.itemType == HomeItemEntity.TYPE_APP || occupant.itemType == HomeItemEntity.TYPE_SHORTCUT)
            ) {
                return@withContext createFolderInternal(dragged, occupant, defaultFolderLayout)
            }
        }

        val gridItems = allItems
            .filter { it.container == HomeItemEntity.CONTAINER_HOME || it.id == dragged.id }
            .map {
                if (it.id == dragged.id && it.container != HomeItemEntity.CONTAINER_HOME) {
                    it.toGridCellItem().copy(pageId = -999L)
                } else {
                    it.toGridCellItem()
                }
            }

        return@withContext when (
            val moveResult = gridEngine.move(
                columns = columns,
                rows = rows,
                allItems = gridItems,
                itemId = dragged.id,
                targetPageId = targetPageId,
                targetX = targetX,
                targetY = targetY
            )
        ) {
            is GridOperationResult.Success -> {
                pushUndoSnapshot()
                homeDao.updateItem(
                    dragged.copy(
                        container = HomeItemEntity.CONTAINER_HOME,
                        pageId = targetPageId,
                        folderId = HomeItemEntity.NO_FOLDER,
                        cellX = targetX,
                        cellY = targetY
                    )
                )
                LayoutActionOutcome.Success
            }
            is GridOperationResult.Failure -> LayoutActionOutcome.Failure(moveResult.reason)
        }
    }

    suspend fun moveItemToDockSlot(
        itemId: Long,
        dockPageIndex: Int,
        slotX: Int,
        dockColumns: Int
    ): LayoutActionOutcome = withContext(ioDispatcher) {
        if (slotX !in 0 until dockColumns) {
            return@withContext LayoutActionOutcome.Failure("Invalid dock slot")
        }
        val dragged = homeDao.getItemById(itemId)
            ?: return@withContext LayoutActionOutcome.Failure("Item not found")
        if (dragged.itemType == HomeItemEntity.TYPE_WIDGET) {
            return@withContext LayoutActionOutcome.Failure("Widgets cannot be placed in the dock")
        }

        val dockPageId = dockPageIndex.toLong()
        val dockItems = homeDao.getAllItemsOnce()
            .filter { it.container == HomeItemEntity.CONTAINER_DOCK && it.pageId == dockPageId }
        val occupant = dockItems.firstOrNull { it.cellX == slotX && it.id != dragged.id }

        pushUndoSnapshot()
        if (occupant != null && occupant.itemType == HomeItemEntity.TYPE_FOLDER) {
            return@withContext moveItemIntoFolderInternal(dragged, occupant.folderId)
        }
        if (occupant != null) {
            // Swap occupant into dragged item's previous slot if from home/dock, otherwise fail cleanly
            homeDao.updateItem(
                occupant.copy(
                    container = dragged.container,
                    pageId = dragged.pageId,
                    folderId = dragged.folderId,
                    cellX = dragged.cellX,
                    cellY = dragged.cellY
                )
            )
        }
        homeDao.updateItem(
            dragged.copy(
                container = HomeItemEntity.CONTAINER_DOCK,
                pageId = dockPageId,
                folderId = HomeItemEntity.NO_FOLDER,
                cellX = slotX,
                cellY = 0
            )
        )
        LayoutActionOutcome.Success
    }

    suspend fun addAppToFolder(
        app: InstalledApp,
        folderId: Long
    ): LayoutActionOutcome = withContext(ioDispatcher) {
        val folder = homeDao.getFolderById(folderId)
            ?: return@withContext LayoutActionOutcome.Failure("Folder not found")
        pushUndoSnapshot()
        val existingFolderItems = homeDao.getAllItemsOnce()
            .filter { it.container == HomeItemEntity.CONTAINER_FOLDER && it.folderId == folder.id }
        val nextOrder = (existingFolderItems.maxOfOrNull { it.customOrder } ?: -1) + 1
        homeDao.insertItem(
            HomeItemEntity(
                container = HomeItemEntity.CONTAINER_FOLDER,
                pageId = 0L,
                folderId = folder.id,
                itemType = HomeItemEntity.TYPE_APP,
                componentName = app.componentName,
                packageName = app.packageName,
                label = app.label,
                cellX = nextOrder,
                cellY = 0,
                spanX = 1,
                spanY = 1,
                uniqueSlotKey = "folder:${folder.id}:app:${app.componentName}:${System.nanoTime()}",
                customOrder = nextOrder
            )
        )
        LayoutActionOutcome.Success
    }

    suspend fun removeItemFromFolderToHome(
        itemId: Long,
        preferredPageId: Long,
        columns: Int,
        rows: Int
    ): LayoutActionOutcome = withContext(ioDispatcher) {
        val item = homeDao.getItemById(itemId)
            ?: return@withContext LayoutActionOutcome.Failure("Item not found")
        if (item.container != HomeItemEntity.CONTAINER_FOLDER) {
            return@withContext LayoutActionOutcome.Failure("Item is not in a folder")
        }
        pushUndoSnapshot()
        val pages = ensureAtLeastOnePage()
        val allHomeItems = homeDao.getAllItemsOnce()
            .filter { it.container == HomeItemEntity.CONTAINER_HOME }
        val pagesOrder = pages.sortedBy { it.orderIndex }.map { it.id }
        val itemsByPage = allHomeItems.groupBy { it.pageId }.mapValues { (_, list) ->
            list.map { it.toGridCellItem() }
        }
        val spot = gridEngine.findFreeSpot(
            columns = columns,
            rows = rows,
            pagesInOrder = pagesOrder,
            itemsByPage = itemsByPage,
            preferredPageId = preferredPageId
        )
        val targetPageId = if (spot.requiresNewPage || spot.pageId == null) {
            homeDao.insertPage(HomePageEntity(orderIndex = pages.size, isDefault = false))
        } else {
            spot.pageId
        }
        homeDao.updateItem(
            item.copy(
                container = HomeItemEntity.CONTAINER_HOME,
                pageId = targetPageId,
                folderId = HomeItemEntity.NO_FOLDER,
                cellX = spot.cellX,
                cellY = spot.cellY
            )
        )
        LayoutActionOutcome.Success
    }

    suspend fun renameFolder(folderId: Long, newTitle: String) = withContext(ioDispatcher) {
        val folder = homeDao.getFolderById(folderId) ?: return@withContext
        val clean = newTitle.trim().ifBlank { "Folder" }
        pushUndoSnapshot()
        homeDao.updateFolder(folder.copy(title = clean))
        val folderSlotItem = homeDao.getAllItemsOnce()
            .firstOrNull { it.itemType == HomeItemEntity.TYPE_FOLDER && it.folderId == folderId }
        if (folderSlotItem != null) {
            homeDao.updateItem(folderSlotItem.copy(label = clean))
        }
    }

    suspend fun updateFolderAppearance(
        folderId: Long,
        layoutStyle: String,
        backgroundArgb: Long
    ) = withContext(ioDispatcher) {
        val folder = homeDao.getFolderById(folderId) ?: return@withContext
        pushUndoSnapshot()
        homeDao.updateFolder(folder.copy(layoutStyle = layoutStyle, backgroundArgb = backgroundArgb))
    }

    suspend fun deleteFolder(folderId: Long) = withContext(ioDispatcher) {
        pushUndoSnapshot()
        homeDao.deleteItemsInFolder(folderId)
        homeDao.getAllItemsOnce()
            .filter { it.itemType == HomeItemEntity.TYPE_FOLDER && it.folderId == folderId }
            .forEach { homeDao.deleteItemById(it.id) }
        homeDao.deleteFolderById(folderId)
    }

    suspend fun removeItem(itemId: Long): LayoutActionOutcome = withContext(ioDispatcher) {
        val item = homeDao.getItemById(itemId)
            ?: return@withContext LayoutActionOutcome.Failure("Item not found")
        pushUndoSnapshot()
        if (item.itemType == HomeItemEntity.TYPE_FOLDER && item.folderId != HomeItemEntity.NO_FOLDER) {
            homeDao.deleteItemsInFolder(item.folderId)
            homeDao.deleteFolderById(item.folderId)
        }
        homeDao.deleteItemById(itemId)
        if (item.itemType == HomeItemEntity.TYPE_WIDGET && item.appWidgetId != HomeItemEntity.NO_WIDGET_ID) {
            LayoutActionOutcome.WidgetRemoved(item.appWidgetId)
        } else {
            LayoutActionOutcome.Success
        }
    }

    suspend fun updateItemSwipeAction(itemId: Long, action: GestureAction) = withContext(ioDispatcher) {
        val item = homeDao.getItemById(itemId) ?: return@withContext
        pushUndoSnapshot()
        homeDao.updateItem(
            item.copy(swipeAction = if (action == GestureAction.NONE) null else action.name)
        )
    }

    suspend fun updateItemsLabelForComponent(componentName: String, customLabel: String?) =
        withContext(ioDispatcher) {
            val all = homeDao.getAllItemsOnce()
                .filter { it.componentName == componentName && !customLabel.isNullOrBlank() }
                .map { it.copy(label = customLabel!!) }
            if (all.isNotEmpty()) {
                homeDao.updateItems(all)
            }
        }

    suspend fun undo(): Boolean = withContext(ioDispatcher) {
        val previous = undoStack.removeLastOrNull() ?: return@withContext false
        val current = captureCurrentSnapshot()
        redoStack.addLast(current)
        if (redoStack.size > MAX_HISTORY) redoStack.removeFirst()
        restoreSnapshot(previous)
        publishUndoRedoState()
        true
    }

    suspend fun redo(): Boolean = withContext(ioDispatcher) {
        val next = redoStack.removeLastOrNull() ?: return@withContext false
        val current = captureCurrentSnapshot()
        undoStack.addLast(current)
        if (undoStack.size > MAX_HISTORY) undoStack.removeFirst()
        restoreSnapshot(next)
        publishUndoRedoState()
        true
    }

    private suspend fun moveItemIntoFolderInternal(
        dragged: HomeItemEntity,
        folderId: Long
    ): LayoutActionOutcome {
        if (folderId == HomeItemEntity.NO_FOLDER) {
            return LayoutActionOutcome.Failure("Invalid folder id")
        }
        pushUndoSnapshot()
        val existingCount = homeDao.getAllItemsOnce()
            .count { it.container == HomeItemEntity.CONTAINER_FOLDER && it.folderId == folderId }
        homeDao.updateItem(
            dragged.copy(
                container = HomeItemEntity.CONTAINER_FOLDER,
                pageId = 0L,
                folderId = folderId,
                cellX = existingCount,
                cellY = 0
            )
        )
        return LayoutActionOutcome.Success
    }

    private suspend fun createFolderInternal(
        dragged: HomeItemEntity,
        occupant: HomeItemEntity,
        layoutStyle: String
    ): LayoutActionOutcome {
        pushUndoSnapshot()
        val folderId = homeDao.insertFolder(
            FolderEntity(
                title = "Folder",
                layoutStyle = layoutStyle
            )
        )
        val folderSlotItem = HomeItemEntity(
            container = occupant.container,
            pageId = occupant.pageId,
            folderId = folderId,
            itemType = HomeItemEntity.TYPE_FOLDER,
            componentName = "folder:$folderId",
            packageName = "",
            label = "Folder",
            cellX = occupant.cellX,
            cellY = occupant.cellY,
            spanX = 1,
            spanY = 1,
            uniqueSlotKey = "folder:$folderId"
        )
        homeDao.updateItem(
            occupant.copy(
                container = HomeItemEntity.CONTAINER_FOLDER,
                pageId = 0L,
                folderId = folderId,
                cellX = 0,
                cellY = 0,
                customOrder = 0
            )
        )
        homeDao.updateItem(
            dragged.copy(
                container = HomeItemEntity.CONTAINER_FOLDER,
                pageId = 0L,
                folderId = folderId,
                cellX = 1,
                cellY = 0,
                customOrder = 1
            )
        )
        homeDao.insertItem(folderSlotItem)
        return LayoutActionOutcome.Success
    }

    private suspend fun ensureAtLeastOnePage(): List<HomePageEntity> {
        val existing = homeDao.getPagesOnce()
        if (existing.isNotEmpty()) return existing
        val newId = homeDao.insertPage(HomePageEntity(orderIndex = 0, isDefault = true))
        return listOf(HomePageEntity(id = newId, orderIndex = 0, isDefault = true))
    }

    private suspend fun pushUndoSnapshot() {
        val snap = captureCurrentSnapshot()
        undoStack.addLast(snap)
        if (undoStack.size > MAX_HISTORY) {
            undoStack.removeFirst()
        }
        redoStack.clear()
        publishUndoRedoState()
    }

    private suspend fun captureCurrentSnapshot(): LayoutSnapshot {
        return LayoutSnapshot(
            pages = homeDao.getPagesOnce(),
            folders = homeDao.getFoldersOnce(),
            items = homeDao.getAllItemsOnce()
        )
    }

    private suspend fun restoreSnapshot(snapshot: LayoutSnapshot) {
        val overrides = homeDao.getAppOverridesOnce()
        homeDao.replaceEntireSnapshot(
            pages = snapshot.pages,
            folders = snapshot.folders,
            items = snapshot.items,
            overrides = overrides
        )
    }

    private fun publishUndoRedoState() {
        _undoRedoState.value = LayoutUndoRedoState(
            canUndo = undoStack.isNotEmpty(),
            canRedo = redoStack.isNotEmpty()
        )
    }

    private fun HomeItemEntity.toGridCellItem(): GridCellItem {
        return GridCellItem(
            id = id,
            pageId = pageId,
            cellX = cellX,
            cellY = cellY,
            spanX = spanX,
            spanY = spanY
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

    companion object {
        private const val MAX_HISTORY = 20
    }
}
