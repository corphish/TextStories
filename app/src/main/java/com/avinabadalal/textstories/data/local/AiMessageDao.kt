package com.avinabadalal.textstories.data.local

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert

/** Database access for [AiMessageEntity]. */
@Dao
interface AiMessageDao {

    /** Returns the stored conversation of a script, oldest message first. */
    @Query("SELECT * FROM ai_messages WHERE scriptId = :scriptId ORDER BY messageId")
    suspend fun load(scriptId: String): List<AiMessageEntity>

    /** Inserts or replaces [message]. */
    @Upsert
    suspend fun upsert(message: AiMessageEntity)

    @Upsert
    suspend fun upsertAll(messages: List<AiMessageEntity>)

    /** Deletes the conversation of a script. */
    @Query("DELETE FROM ai_messages WHERE scriptId = :scriptId")
    suspend fun deleteAll(scriptId: String)

    /** Replaces the whole conversation of a script. */
    @Transaction
    suspend fun replaceAll(scriptId: String, messages: List<AiMessageEntity>) {
        deleteAll(scriptId)
        upsertAll(messages)
    }
}
