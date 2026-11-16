package com.avinabadalal.textstories.di

import com.avinabadalal.textstories.data.ai.DefaultAiScriptAssistant
import com.avinabadalal.textstories.data.ai.FirebaseAiStatusProvider
import com.avinabadalal.textstories.data.ai.RoomAiConversationRepository
import com.avinabadalal.textstories.data.ai.FirebaseContentModerator
import com.avinabadalal.textstories.domain.ai.AiConversationRepository
import com.avinabadalal.textstories.domain.ai.AiScriptAssistant
import com.avinabadalal.textstories.domain.ai.AiStatusProvider
import com.avinabadalal.textstories.domain.ai.ContentModerator
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/** Binds the AI implementations. */
@Module
@InstallIn(SingletonComponent::class)
abstract class AiModule {

    @Binds
    abstract fun bindContentModerator(impl: FirebaseContentModerator): ContentModerator

    @Binds
    abstract fun bindAiConversationRepository(impl: RoomAiConversationRepository): AiConversationRepository

    @Binds
    abstract fun bindAiStatusProvider(impl: FirebaseAiStatusProvider): AiStatusProvider

    @Binds
    abstract fun bindAiScriptAssistant(impl: DefaultAiScriptAssistant): AiScriptAssistant
}
