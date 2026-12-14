package com.alium.launcher.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "folders")
data class FolderEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val title: String,
    val layoutStyle: String = "GRID",
    val createdAt: Long = System.currentTimeMillis()
)
