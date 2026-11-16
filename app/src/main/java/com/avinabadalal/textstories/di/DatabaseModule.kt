package com.avinabadalal.textstories.di

import android.content.Context
import androidx.room.Room
import com.avinabadalal.textstories.data.local.AiMessageDao
import com.avinabadalal.textstories.data.local.AppDatabase
import com.avinabadalal.textstories.data.local.ScriptDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/** Provides the local database. */
@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): AppDatabase =
        Room.databaseBuilder(context, AppDatabase::class.java, "textstories.db").build()

    @Provides
    fun provideScriptDao(database: AppDatabase): ScriptDao = database.scriptDao()

    @Provides
    fun provideAiMessageDao(database: AppDatabase): AiMessageDao = database.aiMessageDao()
}
