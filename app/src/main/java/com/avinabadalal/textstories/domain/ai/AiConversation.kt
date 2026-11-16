package com.avinabadalal.textstories.domain.ai

/** One earlier message of the conversation with the AI, replayed to the model so a request has context. */
data class ConversationTurn(
    val isUser: Boolean,
    val text: String,
    /** True for an assistant message that asked the user something; the next user message answers it. */
    val isQuestion: Boolean = false,
)

/** A question the model asks the user, optionally with suggested answers. */
data class AiQuestion(val text: String, val options: List<String> = emptyList())

/**
 * What the assistant is given besides the prompt and the script.
 *
 * @property history earlier turns of the conversation, oldest first.
 * @property allowQuestions whether the model may ask the user a question instead of acting.
 */
data class AiRequestContext(
    val history: List<ConversationTurn> = emptyList(),
    val allowQuestions: Boolean = false,
)
