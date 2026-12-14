package com.alium.launcher.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface HomeDao {

    @Query("SELECT * FROM home_pages ORDER BY orderIndex ASC")
    fun observePages(): Flow<List<HomePageEntity>>

    @Query("SELECT * FROM home_pages ORDER BY orderIndex ASC")
    suspend fun getPagesOnce(): List<HomePageEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertPage(page: HomePageEntity): Long

    @Update
    suspend fun updatePages(pages: List<HomePageEntity>)

    @Query("DELETE FROM home_pages WHERE id = :pageId")
    suspend fun deletePageById(pageId: Long)

    @Query("SELECT * FROM home_items ORDER BY pageId ASC, cellY ASC, cellX ASC, customOrder ASC")
    fun observeAllItems(): Flow<List<HomeItemEntity>>

    @Query("SELECT * FROM home_items ORDER BY pageId ASC, cellY ASC, cellX ASC, customOrder ASC")
    suspend fun getAllItemsOnce(): List<HomeItemEntity>

    @Query("SELECT * FROM home_items WHERE id = :itemId LIMIT 1")
    suspend fun getItemById(itemId: Long): HomeItemEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertItemsIgnoreDuplicates(items: List<HomeItemEntity>): List<Long>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertItem(item: HomeItemEntity): Long

    @Update
    suspend fun updateItem(item: HomeItemEntity)

    @Update
    suspend fun updateItems(items: List<HomeItemEntity>)

    @Query("DELETE FROM home_items WHERE id = :itemId")
    suspend fun deleteItemById(itemId: Long)

    @Query("DELETE FROM home_items WHERE pageId = :pageId AND container = 'HOME'")
    suspend fun deleteHomeItemsOnPage(pageId: Long)

    @Query("DELETE FROM home_items WHERE folderId = :folderId AND container = 'FOLDER'")
    suspend fun deleteItemsInFolder(folderId: Long)

    @Query("DELETE FROM home_items WHERE packageName = :packageName")
    suspend fun deleteItemsByPackage(packageName: String)

    @Query("SELECT * FROM folders ORDER BY createdAt ASC")
    fun observeFolders(): Flow<List<FolderEntity>>

    @Query("SELECT * FROM folders ORDER BY createdAt ASC")
    suspend fun getFoldersOnce(): List<FolderEntity>

    @Query("SELECT * FROM folders WHERE id = :folderId LIMIT 1")
    suspend fun getFolderById(folderId: Long): FolderEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertFolder(folder: FolderEntity): Long

    @Update
    suspend fun updateFolder(folder: FolderEntity)

    @Query("DELETE FROM folders WHERE id = :folderId")
    suspend fun deleteFolderById(folderId: Long)

    @Query("SELECT * FROM app_overrides")
    fun observeAppOverrides(): Flow<List<AppOverrideEntity>>

    @Query("SELECT * FROM app_overrides")
    suspend fun getAppOverridesOnce(): List<AppOverrideEntity>

    @Query("SELECT * FROM app_overrides WHERE componentName = :componentName LIMIT 1")
    suspend fun getAppOverride(componentName: String): AppOverrideEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAppOverride(override: AppOverrideEntity)

    @Query("DELETE FROM app_overrides WHERE componentName = :componentName")
    suspend fun deleteAppOverride(componentName: String)

    @Query("DELETE FROM home_pages")
    suspend fun clearAllPages()

    @Query("DELETE FROM home_items")
    suspend fun clearAllItems()

    @Query("DELETE FROM folders")
    suspend fun clearAllFolders()

    @Query("DELETE FROM app_overrides")
    suspend fun clearAllOverrides()

    @Transaction
    suspend fun recordAppLaunch(componentName: String, timestamp: Long) {
        val existing = getAppOverride(componentName)
        if (existing == null) {
            upsertAppOverride(
                AppOverrideEntity(
                    componentName = componentName,
                    usageCount = 1,
                    lastLaunchedAt = timestamp
                )
            )
        } else {
            upsertAppOverride(
                existing.copy(
                    usageCount = existing.usageCount + 1,
                    lastLaunchedAt = timestamp
                )
            )
        }
    }

    @Transaction
    suspend fun seedInitialLayoutIfEmpty(
        pages: List<HomePageEntity>,
        items: List<HomeItemEntity>
    ) {
        if (getPagesOnce().isEmpty()) {
            val insertedPageIds = pages.map { insertPage(it) }
            val defaultPageId = insertedPageIds.firstOrNull() ?: return
            val resolvedItems = items.map { item ->
                if (item.pageId <= 0L) item.copy(pageId = defaultPageId) else item
            }
            insertItemsIgnoreDuplicates(resolvedItems)
        }
    }

    @Transaction
    suspend fun replaceEntireSnapshot(
        pages: List<HomePageEntity>,
        folders: List<FolderEntity>,
        items: List<HomeItemEntity>,
        overrides: List<AppOverrideEntity>
    ) {
        clearAllItems()
        clearAllFolders()
        clearAllPages()
        clearAllOverrides()

        val pageIdMap = mutableMapOf<Long, Long>()
        pages.sortedBy { it.orderIndex }.forEach { oldPage ->
            val newId = insertPage(oldPage.copy(id = 0L))
            pageIdMap[oldPage.id] = newId
        }

        val folderIdMap = mutableMapOf<Long, Long>()
        folders.forEach { oldFolder ->
            val newId = insertFolder(oldFolder.copy(id = 0L))
            folderIdMap[oldFolder.id] = newId
        }

        val fallbackPageId = pageIdMap.values.firstOrNull()
            ?: insertPage(HomePageEntity(orderIndex = 0, isDefault = true))

        val remappedItems = items.map { item ->
            val mappedPageId = pageIdMap[item.pageId] ?: fallbackPageId
            val mappedFolderId = if (item.folderId != HomeItemEntity.NO_FOLDER) {
                folderIdMap[item.folderId] ?: HomeItemEntity.NO_FOLDER
            } else {
                HomeItemEntity.NO_FOLDER
            }
            val mappedComponent = if (item.itemType == HomeItemEntity.TYPE_FOLDER) {
                val oldFolderId = item.componentName.removePrefix("folder:").toLongOrNull()
                val newFolderId = oldFolderId?.let { folderIdMap[it] } ?: mappedFolderId
                "folder:$newFolderId"
            } else {
                item.componentName
            }
            val mappedSlotKey = if (item.itemType == HomeItemEntity.TYPE_FOLDER) {
                mappedComponent
            } else {
                item.uniqueSlotKey
            }
            item.copy(
                id = 0L,
                pageId = mappedPageId,
                folderId = mappedFolderId,
                componentName = mappedComponent,
                uniqueSlotKey = mappedSlotKey
            )
        }
        insertItemsIgnoreDuplicates(remappedItems)
        overrides.forEach { upsertAppOverride(it) }
    }
}
