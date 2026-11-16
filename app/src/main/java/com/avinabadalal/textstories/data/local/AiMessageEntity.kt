package com.avinabadalal.textstories.data.local

import androidx.room.Entity
import androidx.room.Index

/**
 * One stored message of a script's conversation with the AI.
 *
 * @property optionsJson suggested answers, as a JSON array of strings.
 * @property detailsJson the individual changes behind a summary, as a JSON array of strings.
 * @property runRuntime `ON_DEVICE` or `CLOUD` for an AI reply, null for the user's messages.
 */
@Entity(tableName = "ai_messages", primaryKeys = ["scriptId", "messageId"], indices = [Index("scriptId")])
data class AiMessageEntity(
    val scriptId: String,
    val messageId: Long,
    val isUser: Boolean,
    val text: String,
    val kind: String,
    val optionsJson: String,
    val detailsJson: String,
    val note: String?,
    val runRuntime: String?,
    val runModel: String?,
    val runViaTemplate: Boolean,
    val inContext: Boolean,
)
