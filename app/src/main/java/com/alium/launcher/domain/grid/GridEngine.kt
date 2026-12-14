package com.alium.launcher.domain.grid

/**
 * Pure Kotlin grid collision and placement engine for ALIUM home pages, dock, and folders.
 *
 * Correctness Rule #15: All occupancy checks, free-spot lookups, moves, and resizes go through
 * this single engine so items and widgets can never overlap.
 */
data class GridCellItem(
    val id: Long,
    val pageId: Long,
    val cellX: Int,
    val cellY: Int,
    val spanX: Int = 1,
    val spanY: Int = 1
)

data class GridPlacement(
    val pageId: Long?,
    val cellX: Int,
    val cellY: Int,
    val requiresNewPage: Boolean,
    val newPageOrderIndex: Int?
)

sealed interface GridOperationResult {
    data class Success(val updatedItems: List<GridCellItem>) : GridOperationResult
    data class Failure(val reason: String) : GridOperationResult
}

class GridEngine {

    fun buildOccupancyMap(
        columns: Int,
        rows: Int,
        pageItems: List<GridCellItem>,
        ignoreItemId: Long? = null
    ): Array<LongArray> {
        require(columns > 0) { "columns must be > 0" }
        require(rows > 0) { "rows must be > 0" }

        val map = Array(columns) { LongArray(rows) { EMPTY_CELL } }
        for (item in pageItems) {
            if (ignoreItemId != null && item.id == ignoreItemId) continue
            if (item.spanX <= 0 || item.spanY <= 0) continue
            for (dx in 0 until item.spanX) {
                for (dy in 0 until item.spanY) {
                    val x = item.cellX + dx
                    val y = item.cellY + dy
                    if (x in 0 until columns && y in 0 until rows) {
                        map[x][y] = item.id
                    }
                }
            }
        }
        return map
    }

    fun canPlace(
        columns: Int,
        rows: Int,
        pageItems: List<GridCellItem>,
        cellX: Int,
        cellY: Int,
        spanX: Int = 1,
        spanY: Int = 1,
        ignoreItemId: Long? = null
    ): Boolean {
        if (columns <= 0 || rows <= 0) return false
        if (spanX <= 0 || spanY <= 0) return false
        if (cellX < 0 || cellY < 0) return false
        if (cellX + spanX > columns || cellY + spanY > rows) return false

        val occupancy = buildOccupancyMap(columns, rows, pageItems, ignoreItemId)
        for (dx in 0 until spanX) {
            for (dy in 0 until spanY) {
                if (occupancy[cellX + dx][cellY + dy] != EMPTY_CELL) {
                    return false
                }
            }
        }
        return true
    }

    /**
     * Searches [preferredPageId] first, then the following pages in [pagesInOrder],
     * and finally signals creation of a new page if no spot fits [spanX] x [spanY].
     */
    fun findFreeSpot(
        columns: Int,
        rows: Int,
        pagesInOrder: List<Long>,
        itemsByPage: Map<Long, List<GridCellItem>>,
        preferredPageId: Long,
        spanX: Int = 1,
        spanY: Int = 1
    ): GridPlacement {
        require(columns > 0 && rows > 0) { "Grid dimensions must be positive" }
        require(spanX in 1..columns && spanY in 1..rows) {
            "Item span ($spanX x $spanY) exceeds grid ($columns x $rows)"
        }

        val startIndex = pagesInOrder.indexOf(preferredPageId)
        val searchOrder = if (startIndex >= 0) {
            pagesInOrder.subList(startIndex, pagesInOrder.size)
        } else {
            listOf(preferredPageId) + pagesInOrder
        }

        for (pageId in searchOrder) {
            val pageItems = itemsByPage[pageId].orEmpty()
            val occupancy = buildOccupancyMap(columns, rows, pageItems)
            for (y in 0..(rows - spanY)) {
                for (x in 0..(columns - spanX)) {
                    if (isAreaFree(occupancy, x, y, spanX, spanY)) {
                        return GridPlacement(
                            pageId = pageId,
                            cellX = x,
                            cellY = y,
                            requiresNewPage = false,
                            newPageOrderIndex = null
                        )
                    }
                }
            }
        }

        return GridPlacement(
            pageId = null,
            cellX = 0,
            cellY = 0,
            requiresNewPage = true,
            newPageOrderIndex = pagesInOrder.size
        )
    }

    fun move(
        columns: Int,
        rows: Int,
        allItems: List<GridCellItem>,
        itemId: Long,
        targetPageId: Long,
        targetX: Int,
        targetY: Int
    ): GridOperationResult {
        val targetItem = allItems.firstOrNull { it.id == itemId }
            ?: return GridOperationResult.Failure("Item $itemId does not exist")

        val destinationItems = allItems.filter { it.pageId == targetPageId }
        val fits = canPlace(
            columns = columns,
            rows = rows,
            pageItems = destinationItems,
            cellX = targetX,
            cellY = targetY,
            spanX = targetItem.spanX,
            spanY = targetItem.spanY,
            ignoreItemId = itemId
        )
        if (!fits) {
            return GridOperationResult.Failure(
                "Collision or out of bounds at page=$targetPageId ($targetX,$targetY)"
            )
        }

        val updated = allItems.map { item ->
            if (item.id == itemId) {
                item.copy(pageId = targetPageId, cellX = targetX, cellY = targetY)
            } else {
                item
            }
        }
        return GridOperationResult.Success(updated)
    }

    fun resize(
        columns: Int,
        rows: Int,
        allItems: List<GridCellItem>,
        itemId: Long,
        newSpanX: Int,
        newSpanY: Int
    ): GridOperationResult {
        val targetItem = allItems.firstOrNull { it.id == itemId }
            ?: return GridOperationResult.Failure("Item $itemId does not exist")

        if (newSpanX <= 0 || newSpanY <= 0) {
            return GridOperationResult.Failure("Span must be positive")
        }

        val pageItems = allItems.filter { it.pageId == targetItem.pageId }
        val fits = canPlace(
            columns = columns,
            rows = rows,
            pageItems = pageItems,
            cellX = targetItem.cellX,
            cellY = targetItem.cellY,
            spanX = newSpanX,
            spanY = newSpanY,
            ignoreItemId = itemId
        )
        if (!fits) {
            return GridOperationResult.Failure(
                "Cannot resize item $itemId to ${newSpanX}x$newSpanY at (${targetItem.cellX},${targetItem.cellY})"
            )
        }

        val updated = allItems.map { item ->
            if (item.id == itemId) {
                item.copy(spanX = newSpanX, spanY = newSpanY)
            } else {
                item
            }
        }
        return GridOperationResult.Success(updated)
    }

    private fun isAreaFree(
        occupancy: Array<LongArray>,
        startX: Int,
        startY: Int,
        spanX: Int,
        spanY: Int
    ): Boolean {
        for (dx in 0 until spanX) {
            for (dy in 0 until spanY) {
                if (occupancy[startX + dx][startY + dy] != EMPTY_CELL) {
                    return false
                }
            }
        }
        return true
    }

    companion object {
        const val EMPTY_CELL: Long = -1L
    }
}
