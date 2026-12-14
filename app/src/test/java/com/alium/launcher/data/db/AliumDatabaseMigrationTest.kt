package com.alium.launcher.data.db

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class AliumDatabaseMigrationTest {

    @Test
    fun `migration 1 to 2 preserves existing pages folders items and app overrides`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "migration_test.db"
        context.deleteDatabase(dbName)

        // Create v1 schema manually and seed data
        val helper = object : SQLiteOpenHelper(context, dbName, null, 1) {
            override fun onCreate(db: SQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `home_pages` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `orderIndex` INTEGER NOT NULL,
                        `isDefault` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_home_pages_orderIndex` ON `home_pages` (`orderIndex`)"
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `home_items` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `container` TEXT NOT NULL,
                        `pageId` INTEGER NOT NULL,
                        `folderId` INTEGER NOT NULL,
                        `itemType` TEXT NOT NULL,
                        `componentName` TEXT NOT NULL,
                        `packageName` TEXT NOT NULL,
                        `label` TEXT NOT NULL,
                        `cellX` INTEGER NOT NULL,
                        `cellY` INTEGER NOT NULL,
                        `spanX` INTEGER NOT NULL,
                        `spanY` INTEGER NOT NULL,
                        `appWidgetId` INTEGER NOT NULL,
                        `uniqueSlotKey` TEXT NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_home_items_container_pageId_folderId_cellX_cellY` ON `home_items` (`container`, `pageId`, `folderId`, `cellX`, `cellY`)"
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_home_items_container_pageId_folderId_uniqueSlotKey` ON `home_items` (`container`, `pageId`, `folderId`, `uniqueSlotKey`)"
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `folders` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `title` TEXT NOT NULL,
                        `layoutStyle` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `app_overrides` (
                        `componentName` TEXT NOT NULL,
                        `customLabel` TEXT,
                        `customIconUri` TEXT,
                        `isHidden` INTEGER NOT NULL,
                        `categoryTag` TEXT,
                        `usageCount` INTEGER NOT NULL,
                        `lastLaunchedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`componentName`)
                    )
                    """.trimIndent()
                )
                db.execSQL("INSERT INTO `home_pages` (`id`, `orderIndex`, `isDefault`) VALUES (1, 0, 1)")
                db.execSQL("INSERT INTO `folders` (`id`, `title`, `layoutStyle`, `createdAt`) VALUES (3, 'Work', 'GRID', 1000)")
                db.execSQL(
                    "INSERT INTO `home_items` (`id`, `container`, `pageId`, `folderId`, `itemType`, `componentName`, `packageName`, `label`, `cellX`, `cellY`, `spanX`, `spanY`, `appWidgetId`, `uniqueSlotKey`) VALUES (10, 'HOME', 1, -1, 'APP', 'com.test/.Main', 'com.test', 'Test', 0, 0, 1, 1, -1, 'app:com.test/.Main')"
                )
                db.execSQL(
                    "INSERT INTO `app_overrides` (`componentName`, `customLabel`, `customIconUri`, `isHidden`, `categoryTag`, `usageCount`, `lastLaunchedAt`) VALUES ('com.test/.Main', 'CustomTest', NULL, 0, 'Tools', 5, 2000)"
                )
            }

            override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
        }
        helper.writableDatabase.close()

        val roomDb = Room.databaseBuilder(context, AliumDatabase::class.java, dbName)
            .addMigrations(*DatabaseMigrations.ALL_MIGRATIONS)
            .allowMainThreadQueries()
            .build()

        val pages = roomDb.homeDao().getPagesOnce()
        val folders = roomDb.homeDao().getFoldersOnce()
        val items = roomDb.homeDao().getAllItemsOnce()
        val overrides = roomDb.homeDao().getAppOverridesOnce()

        assertEquals(1, pages.size)
        assertEquals(1, folders.size)
        assertEquals(0xCC171C24L, folders.first().backgroundArgb)
        assertEquals(1, items.size)
        assertEquals("CustomTest", overrides.first().customLabel)
        assertTrue(overrides.first().badgesEnabled)

        roomDb.close()
        context.deleteDatabase(dbName)
    }
}
