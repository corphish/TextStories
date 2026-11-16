package com.avinabadalal.textstories.di

import com.avinabadalal.textstories.data.script.DefaultScriptRepository
import com.avinabadalal.textstories.domain.script.ScriptRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/** Binds repository implementations. */
@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {

    @Binds
    abstract fun bindScriptRepository(impl: DefaultScriptRepository): ScriptRepository
}
