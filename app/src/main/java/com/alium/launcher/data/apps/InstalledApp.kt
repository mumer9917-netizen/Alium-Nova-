package com.alium.launcher.data.apps

import androidx.compose.runtime.Immutable

@Immutable
data class InstalledApp(
    val componentName: String,
    val packageName: String,
    val activityName: String,
    val label: String,
    val firstInstallTime: Long = 0L
)
