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

    @Query("SELECT * FROM home_items ORDER BY pageId ASC, cellY ASC, cellX ASC")
    fun observeAllItems(): Flow<List<HomeItemEntity>>

    @Query("SELECT * FROM home_items ORDER BY pageId ASC, cellY ASC, cellX ASC")
    suspend fun getAllItemsOnce(): List<HomeItemEntity>

    @Query("SELECT COUNT(*) FROM home_items WHERE container = :container")
    suspend fun countItemsInContainer(container: String): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertItemsIgnoreDuplicates(items: List<HomeItemEntity>): List<Long>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertItem(item: HomeItemEntity): Long

    @Update
    suspend fun updateItem(item: HomeItemEntity)

    @Query("DELETE FROM home_items WHERE id = :itemId")
    suspend fun deleteItemById(itemId: Long)

    @Query("DELETE FROM home_items WHERE packageName = :packageName")
    suspend fun deleteItemsByPackage(packageName: String)

    @Query("SELECT * FROM app_overrides")
    fun observeAppOverrides(): Flow<List<AppOverrideEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAppOverride(override: AppOverrideEntity)

    @Query("UPDATE app_overrides SET usageCount = usageCount + 1, lastLaunchedAt = :timestamp WHERE componentName = :componentName")
    suspend fun incrementUsage(componentName: String, timestamp: Long)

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
}
