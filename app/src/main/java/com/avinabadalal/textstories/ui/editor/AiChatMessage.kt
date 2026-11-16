package com.avinabadalal.textstories.ui.editor

import com.avinabadalal.textstories.domain.ai.AiRunInfo
import com.avinabadalal.textstories.domain.ai.ConversationTurn

/** What an assistant message in the AI chat is. */
enum class AiChatKind {
    /** A plain message. */
    TEXT,

    /** The assistant asks the user something; [AiChatMessage.options] are suggested answers. */
    QUESTION,

    /** The assistant applied changes; [AiChatMessage.details] lists them. */
    CHANGES,

    /** The request was rejected or failed. */
    ERROR,
}

/**
 * One message of the AI chat shown in the editor's bottom sheet.
 *
 * @property inContext whether the message is replayed to the model as context. Rejected and failed exchanges are
 *   shown to the user but never replayed.
 * @property details plain-words list of the individual changes behind a summary, shown on demand.
 * @property note a short summary of changes that came with a question.
 * @property run the model that wrote an assistant message; null for the user's messages.
 */
data class AiChatMessage(
    val id: Long,
    val isUser: Boolean,
    val text: String,
    val kind: AiChatKind = AiChatKind.TEXT,
    val options: List<String> = emptyList(),
    val details: List<String> = emptyList(),
    val note: String? = null,
    val run: AiRunInfo? = null,
    val inContext: Boolean = true,
) {
    /** The message as the model sees it in the conversation history. */
    fun toTurn() = ConversationTurn(
        isUser = isUser,
        text = if (note == null) text else "$text ($note)",
        isQuestion = kind == AiChatKind.QUESTION,
    )
}
