package com.avinabadalal.textstories.data.local

import androidx.room.Database
import androidx.room.RoomDatabase

/** The local database; the source of truth for the UI. */
@Database(entities = [ScriptEntity::class], version = 1)
abstract class AppDatabase : RoomDatabase() {
    abstract fun scriptDao(): ScriptDao
}
