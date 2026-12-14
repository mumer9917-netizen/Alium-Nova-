package com.alium.launcher.data.home

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.alium.launcher.data.apps.InstalledApp
import com.alium.launcher.data.db.AliumDatabase
import com.alium.launcher.data.db.HomeItemEntity
import com.alium.launcher.domain.grid.GridEngine
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class HomeLayoutRepositoryTest {

    private lateinit var database: AliumDatabase
    private lateinit var repository: HomeLayoutRepository

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        database = Room.inMemoryDatabaseBuilder(context, AliumDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = HomeLayoutRepository(
            homeDao = database.homeDao(),
            gridEngine = GridEngine()
        )
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `dropping an app onto another creates folder and undo restores both apps`() = runTest {
        val appA = InstalledApp("com.a/.Main", "com.a", ".Main", "Alpha")
        val appB = InstalledApp("com.b/.Main", "com.b", ".Main", "Beta")
        val pageId = repository.addPage()

        repository.pinAppToHome(appA, pageId, columns = 4, rows = 5)
        repository.pinAppToHome(appB, pageId, columns = 4, rows = 5)

        val beforeItems = database.homeDao().getAllItemsOnce()
            .filter { it.container == HomeItemEntity.CONTAINER_HOME }
        assertEquals(2, beforeItems.size)
        val first = beforeItems[0]
        val second = beforeItems[1]

        val outcome = repository.moveItemToHomeCell(
            itemId = second.id,
            targetPageId = pageId,
            targetX = first.cellX,
            targetY = first.cellY,
            columns = 4,
            rows = 5
        )
        assertTrue(outcome is LayoutActionOutcome.Success)

        val folders = database.homeDao().getFoldersOnce()
        assertEquals(1, folders.size)
        val afterItems = database.homeDao().getAllItemsOnce()
        assertEquals(1, afterItems.count { it.itemType == HomeItemEntity.TYPE_FOLDER })
        assertEquals(2, afterItems.count { it.container == HomeItemEntity.CONTAINER_FOLDER })

        assertTrue(repository.undoRedoState.value.canUndo)
        assertTrue(repository.undo())
        val afterUndo = database.homeDao().getAllItemsOnce()
        assertEquals(0, afterUndo.count { it.itemType == HomeItemEntity.TYPE_FOLDER })
        assertEquals(2, afterUndo.count { it.container == HomeItemEntity.CONTAINER_HOME })
        assertTrue(repository.undoRedoState.value.canRedo)
    }

    @Test
    fun `removing widget returns WidgetRemoved with appWidgetId for host cleanup`() = runTest {
        val pageId = repository.addPage()
        repository.placeWidget(
            appWidgetId = 42,
            providerFlatten = "com.test/.ClockWidget",
            packageName = "com.test",
            label = "Clock",
            spanX = 2,
            spanY = 2,
            preferredPageId = pageId,
            columns = 4,
            rows = 5
        )
        val widgetItem = database.homeDao().getAllItemsOnce()
            .first { it.itemType == HomeItemEntity.TYPE_WIDGET }
        val outcome = repository.removeItem(widgetItem.id)
        assertTrue(outcome is LayoutActionOutcome.WidgetRemoved)
        assertEquals(42, (outcome as LayoutActionOutcome.WidgetRemoved).appWidgetId)
        assertFalse(database.homeDao().getAllItemsOnce().any { it.id == widgetItem.id })
    }
}
