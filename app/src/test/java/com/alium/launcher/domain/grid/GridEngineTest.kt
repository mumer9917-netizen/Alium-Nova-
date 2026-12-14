package com.alium.launcher.domain.grid

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GridEngineTest {

    private val engine = GridEngine()

    @Test
    fun canPlace_rejectsOutOfBoundsAndOverlaps() {
        val existing = listOf(
            GridCellItem(id = 1L, pageId = 10L, cellX = 1, cellY = 1, spanX = 2, spanY = 2)
        )

        assertTrue(engine.canPlace(4, 5, existing, cellX = 0, cellY = 0))
        assertFalse(engine.canPlace(4, 5, existing, cellX = 1, cellY = 1))
        assertFalse(engine.canPlace(4, 5, existing, cellX = 2, cellY = 2))
        assertFalse(engine.canPlace(4, 5, existing, cellX = 0, cellY = 0, spanX = 2, spanY = 2))
        assertFalse(engine.canPlace(4, 5, existing, cellX = 3, cellY = 0, spanX = 2, spanY = 1))
        assertFalse(engine.canPlace(4, 5, existing, cellX = -1, cellY = 0))
        assertTrue(
            engine.canPlace(
                columns = 4,
                rows = 5,
                pageItems = existing,
                cellX = 1,
                cellY = 1,
                spanX = 2,
                spanY = 2,
                ignoreItemId = 1L
            )
        )
    }

    @Test
    fun findFreeSpot_prefersCurrentPage_thenFollowingPages_thenRequestsNewPage() {
        val pages = listOf(1L, 2L, 3L)
        val fullPage1 = buildList {
            var id = 1L
            for (y in 0 until 2) {
                for (x in 0 until 2) {
                    add(GridCellItem(id++, pageId = 1L, cellX = x, cellY = y))
                }
            }
        }
        val partialPage2 = listOf(
            GridCellItem(id = 10L, pageId = 2L, cellX = 0, cellY = 0)
        )

        val spotOnPage2 = engine.findFreeSpot(
            columns = 2,
            rows = 2,
            pagesInOrder = pages,
            itemsByPage = mapOf(1L to fullPage1, 2L to partialPage2),
            preferredPageId = 1L
        )
        assertFalse(spotOnPage2.requiresNewPage)
        assertEquals(2L, spotOnPage2.pageId)
        assertEquals(1, spotOnPage2.cellX)
        assertEquals(0, spotOnPage2.cellY)

        val fullPage2 = buildList {
            var id = 20L
            for (y in 0 until 2) {
                for (x in 0 until 2) {
                    add(GridCellItem(id++, pageId = 2L, cellX = x, cellY = y))
                }
            }
        }
        val fullPage3 = buildList {
            var id = 30L
            for (y in 0 until 2) {
                for (x in 0 until 2) {
                    add(GridCellItem(id++, pageId = 3L, cellX = x, cellY = y))
                }
            }
        }
        val newPageSpot = engine.findFreeSpot(
            columns = 2,
            rows = 2,
            pagesInOrder = pages,
            itemsByPage = mapOf(1L to fullPage1, 2L to fullPage2, 3L to fullPage3),
            preferredPageId = 1L
        )
        assertTrue(newPageSpot.requiresNewPage)
        assertEquals(3, newPageSpot.newPageOrderIndex)
    }

    @Test
    fun move_isAtomicOnCollision_andSucceedsWhenFree() {
        val items = listOf(
            GridCellItem(id = 1L, pageId = 1L, cellX = 0, cellY = 0),
            GridCellItem(id = 2L, pageId = 1L, cellX = 1, cellY = 0)
        )

        val failed = engine.move(
            columns = 4,
            rows = 5,
            allItems = items,
            itemId = 1L,
            targetPageId = 1L,
            targetX = 1,
            targetY = 0
        )
        assertTrue(failed is GridOperationResult.Failure)

        val moved = engine.move(
            columns = 4,
            rows = 5,
            allItems = items,
            itemId = 1L,
            targetPageId = 2L,
            targetX = 3,
            targetY = 4
        )
        assertTrue(moved is GridOperationResult.Success)
        val updatedItem = (moved as GridOperationResult.Success).updatedItems.first { it.id == 1L }
        assertEquals(2L, updatedItem.pageId)
        assertEquals(3, updatedItem.cellX)
        assertEquals(4, updatedItem.cellY)
    }

    @Test
    fun resize_preventsOverlapAndUpdatesSpanWhenClear() {
        val items = listOf(
            GridCellItem(id = 1L, pageId = 1L, cellX = 0, cellY = 0, spanX = 1, spanY = 1),
            GridCellItem(id = 2L, pageId = 1L, cellX = 2, cellY = 0, spanX = 1, spanY = 1)
        )

        val blocked = engine.resize(
            columns = 4,
            rows = 5,
            allItems = items,
            itemId = 1L,
            newSpanX = 3,
            newSpanY = 1
        )
        assertTrue(blocked is GridOperationResult.Failure)

        val resized = engine.resize(
            columns = 4,
            rows = 5,
            allItems = items,
            itemId = 1L,
            newSpanX = 2,
            newSpanY = 2
        )
        assertTrue(resized is GridOperationResult.Success)
        val updated = (resized as GridOperationResult.Success).updatedItems.first { it.id == 1L }
        assertEquals(2, updated.spanX)
        assertEquals(2, updated.spanY)
    }
}
