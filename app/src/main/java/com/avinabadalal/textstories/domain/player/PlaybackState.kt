package com.avinabadalal.textstories.domain.player

import com.avinabadalal.textstories.domain.script.Script

/** A reaction shown on a message. */
data class ReactionState(val sender: String, val emoji: String)

/** A message as shown in the chat. [isMine] is true for messages sent by [Script.ME]. */
data class ChatMessage(
    val id: String,
    val sender: String,
    val text: String,
    val timeSent: String,
    val isMine: Boolean,
    val reactions: List<ReactionState> = emptyList(),
    val isRead: Boolean = false,
    val isDeleted: Boolean = false,
)

/** One row of the chat. */
sealed interface ChatEntry {
    val id: String

    data class MessageEntry(val message: ChatMessage) : ChatEntry {
        override val id: String get() = message.id
    }

    data class DateDividerEntry(override val id: String, val label: String) : ChatEntry

    data class SystemNoticeEntry(override val id: String, val text: String) : ChatEntry
}

/** Kind of emphasis animation played on a message. */
enum class EffectKind { ZOOM, SHAKE }

/**
 * An emphasis animation to play on a message. [token] changes with every new effect so that the same
 * effect on the same message can be triggered again.
 */
data class MessageEffect(
    val targetMessageId: String,
    val kind: EffectKind,
    val durationMs: Long,
    val token: Int,
)

/**
 * Everything the chat UI needs to draw the current moment of a playback.
 *
 * @property entries rows shown so far, oldest first.
 * @property typingSender who is typing, or null.
 * @property effect the latest emphasis animation, or null.
 * @property position number of scenes played so far.
 * @property total total number of scenes.
 */
data class PlaybackState(
    val entries: List<ChatEntry> = emptyList(),
    val typingSender: String? = null,
    val effect: MessageEffect? = null,
    val position: Int = 0,
    val total: Int = 0,
) {
    val isFinished: Boolean get() = position >= total
}
