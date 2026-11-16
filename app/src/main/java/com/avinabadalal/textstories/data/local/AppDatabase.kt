package com.avinabadalal.textstories.data.local

import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.RoomDatabase

/** The local database; the source of truth for the UI. */
@Database(
    entities = [ScriptEntity::class, AiMessageEntity::class],
    version = 2,
    autoMigrations = [AutoMigration(from = 1, to = 2)],
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun scriptDao(): ScriptDao

    abstract fun aiMessageDao(): AiMessageDao
}
