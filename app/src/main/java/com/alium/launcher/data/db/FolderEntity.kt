package com.alium.launcher.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "folders")
data class FolderEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val title: String,
    val layoutStyle: String = LAYOUT_GRID,
    val backgroundArgb: Long = 0xCC171C24L,
    val createdAt: Long = System.currentTimeMillis()
) {
    companion object {
        const val LAYOUT_GRID = "GRID"
        const val LAYOUT_LIST = "LIST"
    }
}
