package com.alium.launcher.data.db

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Explicit Room migration registry.
 *
 * ALIUM never uses destructive fallback migrations so user home layouts, folders,
 * widget bindings, and per-app customizations are preserved across app upgrades.
 */
object DatabaseMigrations {

    val MIGRATION_1_2 = object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE home_items ADD COLUMN customOrder INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE home_items ADD COLUMN swipeAction TEXT")
            db.execSQL("ALTER TABLE folders ADD COLUMN backgroundArgb INTEGER NOT NULL DEFAULT 3424066596")
            db.execSQL("ALTER TABLE app_overrides ADD COLUMN customIconPackPkg TEXT")
            db.execSQL("ALTER TABLE app_overrides ADD COLUMN customIconDrawable TEXT")
            db.execSQL("ALTER TABLE app_overrides ADD COLUMN badgesEnabled INTEGER NOT NULL DEFAULT 1")
        }
    }

    val ALL_MIGRATIONS: Array<Migration> = arrayOf(MIGRATION_1_2)
}
