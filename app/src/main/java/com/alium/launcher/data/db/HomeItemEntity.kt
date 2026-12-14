package com.alium.launcher.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Represents an item placed on the Home grid, Dock, or inside a Folder.
 *
 * Correctness Rule #17: Unique indices on cell anchor and slot key prevent overlapping cells
 * and accidental duplicate entries within the same container/page/folder.
 * [folderId] uses [NO_FOLDER] (-1L) when not inside a folder so SQLite unique indices enforce
 * strict uniqueness without NULL bypasses.
 */
@Entity(
    tableName = "home_items",
    indices = [
        Index(value = ["container", "pageId", "folderId", "cellX", "cellY"], unique = true),
        Index(value = ["container", "pageId", "folderId", "uniqueSlotKey"], unique = true)
    ]
)
data class HomeItemEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val container: String,
    val pageId: Long,
    val folderId: Long = NO_FOLDER,
    val itemType: String,
    val componentName: String,
    val packageName: String,
    val label: String,
    val cellX: Int,
    val cellY: Int,
    val spanX: Int = 1,
    val spanY: Int = 1,
    val appWidgetId: Int = NO_WIDGET_ID,
    val uniqueSlotKey: String
) {
    companion object {
        const val CONTAINER_HOME = "HOME"
        const val CONTAINER_DOCK = "DOCK"
        const val CONTAINER_FOLDER = "FOLDER"

        const val TYPE_APP = "APP"
        const val TYPE_FOLDER = "FOLDER"
        const val TYPE_WIDGET = "WIDGET"
        const val TYPE_SHORTCUT = "SHORTCUT"

        const val NO_FOLDER = -1L
        const val NO_WIDGET_ID = -1
    }
}
