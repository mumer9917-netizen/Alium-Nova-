package com.alium.launcher.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        HomePageEntity::class,
        HomeItemEntity::class,
        FolderEntity::class,
        AppOverrideEntity::class
    ],
    version = 2,
    exportSchema = true
)
abstract class AliumDatabase : RoomDatabase() {

    abstract fun homeDao(): HomeDao

    companion object {
        private const val DATABASE_NAME = "alium_launcher.db"

        fun build(context: Context): AliumDatabase {
            return Room.databaseBuilder(
                context.applicationContext,
                AliumDatabase::class.java,
                DATABASE_NAME
            )
                .addMigrations(*DatabaseMigrations.ALL_MIGRATIONS)
                .build()
        }
    }
}
