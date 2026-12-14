package com.alium.launcher.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "home_pages",
    indices = [
        Index(value = ["orderIndex"], unique = true)
    ]
)
data class HomePageEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val orderIndex: Int,
    val isDefault: Boolean = false
)
