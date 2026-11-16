package com.avinabadalal.textstories.domain.player

import com.avinabadalal.textstories.domain.script.Scene
import com.avinabadalal.textstories.domain.script.Script

/**
 * The result of playing one scene.
 *
 * @property state the chat after the scene.
 * @property waitMs how long to wait before the next scene starts.
 */
data class PlaybackStep(val state: PlaybackState, val waitMs: Long)

/** Pure rules of how each scene type changes the chat. */
object SceneReducer {

    /** Applies [scene] to [state]. Any typing indicator from before is cleared. */
    fun reduce(state: PlaybackState, scene: Scene): PlaybackStep {
        val base = state.copy(typingSender = null, position = state.position + 1)
        return when (scene) {
            is Scene.Message -> PlaybackStep(
                base.copy(
                    entries = base.entries + ChatEntry.MessageEntry(
                        ChatMessage(
                            id = scene.id,
                            sender = scene.sender,
                            text = scene.text,
                            timeSent = scene.timeSent,
                            isMine = scene.sender == Script.ME,
                        ),
                    ),
                ),
                waitMs = readingTimeMs(scene.text),
            )
            is Scene.Delay -> PlaybackStep(base, scene.durationMs)
            is Scene.Typing -> PlaybackStep(base.copy(typingSender = scene.sender), scene.durationMs)
            is Scene.Reaction -> PlaybackStep(
                base.updateMessage(scene.targetMessageId) {
                    it.copy(reactions = it.reactions + ReactionState(scene.sender, scene.emoji))
                },
                REACTION_WAIT_MS,
            )
            is Scene.Zoom -> PlaybackStep(base.withEffect(scene.targetMessageId, EffectKind.ZOOM, scene.durationMs), scene.durationMs)
            is Scene.Shake -> PlaybackStep(base.withEffect(scene.targetMessageId, EffectKind.SHAKE, scene.durationMs), scene.durationMs)
            is Scene.ReadReceipt -> PlaybackStep(
                base.updateMessage(scene.targetMessageId) { it.copy(isRead = true) },
                READ_RECEIPT_WAIT_MS,
            )
            is Scene.DateDivider -> PlaybackStep(
                base.copy(entries = base.entries + ChatEntry.DateDividerEntry(scene.id, scene.label)),
                DIVIDER_WAIT_MS,
            )
            is Scene.SystemNotice -> PlaybackStep(
                base.copy(entries = base.entries + ChatEntry.SystemNoticeEntry(scene.id, scene.text)),
                NOTICE_WAIT_MS,
            )
            is Scene.DeleteMessage -> PlaybackStep(
                base.updateMessage(scene.targetMessageId) { it.copy(isDeleted = true, reactions = emptyList()) },
                NOTICE_WAIT_MS,
            )
        }
    }

    /** Time to let the viewer read a message of [text] before the next scene. */
    fun readingTimeMs(text: String): Long = (MESSAGE_MIN_WAIT_MS + text.length * MESSAGE_WAIT_PER_CHAR_MS).coerceAtMost(MESSAGE_MAX_WAIT_MS)

    private fun PlaybackState.updateMessage(id: String, change: (ChatMessage) -> ChatMessage) = copy(
        entries = entries.map { entry ->
            if (entry is ChatEntry.MessageEntry && entry.message.id == id) ChatEntry.MessageEntry(change(entry.message)) else entry
        },
    )

    private fun PlaybackState.withEffect(targetMessageId: String, kind: EffectKind, durationMs: Long) = copy(
        effect = MessageEffect(targetMessageId, kind, durationMs, token = (effect?.token ?: 0) + 1),
    )

    private const val MESSAGE_MIN_WAIT_MS = 600L
    private const val MESSAGE_WAIT_PER_CHAR_MS = 25L
    private const val MESSAGE_MAX_WAIT_MS = 2_500L
    private const val REACTION_WAIT_MS = 700L
    private const val READ_RECEIPT_WAIT_MS = 400L
    private const val DIVIDER_WAIT_MS = 600L
    private const val NOTICE_WAIT_MS = 900L
}
