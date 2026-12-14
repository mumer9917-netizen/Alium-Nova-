package com.alium.launcher.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "app_overrides")
data class AppOverrideEntity(
    @PrimaryKey
    val componentName: String,
    val customLabel: String? = null,
    val customIconUri: String? = null,
    val customIconPackPkg: String? = null,
    val customIconDrawable: String? = null,
    val isHidden: Boolean = false,
    val categoryTag: String? = null,
    val usageCount: Int = 0,
    val lastLaunchedAt: Long = 0L,
    val badgesEnabled: Boolean = true
)
