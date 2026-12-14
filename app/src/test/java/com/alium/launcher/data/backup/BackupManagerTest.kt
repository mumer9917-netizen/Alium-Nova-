package com.alium.launcher.data.backup

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.alium.launcher.data.db.AliumDatabase
import com.alium.launcher.data.db.AppOverrideEntity
import com.alium.launcher.data.db.FolderEntity
import com.alium.launcher.data.db.HomeItemEntity
import com.alium.launcher.data.db.HomePageEntity
import com.alium.launcher.data.settings.AliumSettings
import com.alium.launcher.data.settings.SettingsRepository
import com.alium.launcher.data.settings.ThemeMode
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class BackupManagerTest {

    private lateinit var database: AliumDatabase
    private lateinit var settingsRepository: SettingsRepository
    private lateinit var backupManager: BackupManager

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        database = Room.inMemoryDatabaseBuilder(context, AliumDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        settingsRepository = SettingsRepository(context)
        backupManager = BackupManager(
            context = context,
            homeDao = database.homeDao(),
            settingsRepository = settingsRepository
        )
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `serialize and parse round-trips pages folders items and settings accurately`() = runTest {
        val settings = AliumSettings(themeMode = ThemeMode.DARK, gridColumns = 5, gridRows = 6)
        val pages = listOf(HomePageEntity(id = 10L, orderIndex = 0, isDefault = true))
        val folders = listOf(FolderEntity(id = 7L, title = "Tools"))
        val items = listOf(
            HomeItemEntity(
                container = HomeItemEntity.CONTAINER_HOME,
                pageId = 10L,
                folderId = 7L,
                itemType = HomeItemEntity.TYPE_FOLDER,
                componentName = "folder:7",
                packageName = "",
                label = "Tools",
                cellX = 1,
                cellY = 2,
                uniqueSlotKey = "folder:7"
            )
        )
        val overrides = listOf(
            AppOverrideEntity(componentName = "com.test/.Main", customLabel = "MyTest", isHidden = true)
        )

        val json = backupManager.serializeToJson(settings, pages, folders, items, overrides)
        val validation = backupManager.parseAndValidate(json)
        assertTrue(validation is BackupValidationResult.Valid)
        val valid = validation as BackupValidationResult.Valid
        assertEquals(1, valid.preview.pageCount)
        assertEquals(1, valid.preview.folderCount)
        assertEquals(ThemeMode.DARK, valid.payload.settings.themeMode)
        assertEquals(5, valid.payload.settings.gridColumns)
        assertEquals("MyTest", valid.payload.overrides.first().customLabel)
    }

    @Test
    fun `rejects corrupt JSON and unsupported schema version cleanly`() {
        assertTrue(backupManager.parseAndValidate("{not valid") is BackupValidationResult.Invalid)
        assertTrue(
            backupManager.parseAndValidate("""{"app":"OTHER","schemaVersion":1}""") is BackupValidationResult.Invalid
        )
        assertTrue(
            backupManager.parseAndValidate(
                """{"app":"ALIUM","schemaVersion":99,"settings":{},"pages":[],"items":[]}"""
            ) is BackupValidationResult.Invalid
        )
    }
}
