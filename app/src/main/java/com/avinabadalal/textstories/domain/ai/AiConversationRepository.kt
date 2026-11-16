package com.avinabadalal.textstories.domain.ai

/**
 * Stores each script's conversation with the AI on the device, both the user's messages and the AI's replies, so it
 * is still there when the script is opened again. Conversations are not synced to the server.
 */
interface AiConversationRepository {

    /** Returns the conversation of the script [scriptId], oldest message first. */
    suspend fun load(scriptId: String): List<AiChatMessage>

    /** Stores [message], replacing the stored message with the same id. */
    suspend fun save(scriptId: String, message: AiChatMessage)

    /** Replaces the whole conversation of [scriptId] with [messages]. */
    suspend fun replace(scriptId: String, messages: List<AiChatMessage>)

    /** Deletes the conversation of [scriptId]. */
    suspend fun clear(scriptId: String)
}
