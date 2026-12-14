package com.alium.launcher.data.db

import androidx.room.migration.Migration

/**
 * Explicit Room migration registry.
 *
 * ALIUM never uses destructive fallback migrations so user home layouts, folders,
 * widget bindings, and per-app customizations are preserved across app upgrades.
 */
object DatabaseMigrations {
    val ALL_MIGRATIONS: Array<Migration> = emptyArray()
}
