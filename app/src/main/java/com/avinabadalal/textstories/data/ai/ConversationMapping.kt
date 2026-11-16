package com.avinabadalal.textstories.data.ai

import com.avinabadalal.textstories.domain.ai.ConversationTurn
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.content

/**
 * Turns the conversation into chat history for a cloud model. The history must start with a user turn and alternate
 * between user and model, so leading assistant turns are dropped and consecutive turns of one side are merged.
 */
internal fun List<ConversationTurn>.toHistory(): List<Content> {
    val merged = mutableListOf<Pair<Boolean, String>>()
    for (turn in dropWhile { !it.isUser }) {
        val last = merged.lastOrNull()
        if (last != null && last.first == turn.isUser) {
            merged[merged.lastIndex] = last.first to (last.second + "\n" + turn.text)
        } else {
            merged += turn.isUser to turn.text
        }
    }
    return merged.map { (isUser, text) -> content(role = if (isUser) "user" else "model") { text(text) } }
}
