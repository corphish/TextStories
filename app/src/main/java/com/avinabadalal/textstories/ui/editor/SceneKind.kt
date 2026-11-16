package com.avinabadalal.textstories.ui.editor

import androidx.annotation.StringRes
import com.avinabadalal.textstories.R
import com.avinabadalal.textstories.domain.script.Scene

/** The scene types the editor can create, with their display names. */
enum class SceneKind(@StringRes val label: Int) {
    MESSAGE(R.string.scene_message),
    DELAY(R.string.scene_delay),
    TYPING(R.string.scene_typing),
    REACTION(R.string.scene_reaction),
    ZOOM(R.string.scene_zoom),
    SHAKE(R.string.scene_shake),
    READ_RECEIPT(R.string.scene_read_receipt),
    DATE_DIVIDER(R.string.scene_date_divider),
    SYSTEM_NOTICE(R.string.scene_system_notice),
    DELETE_MESSAGE(R.string.scene_delete_message),
}

/** The [SceneKind] of this scene. */
val Scene.kind: SceneKind
    get() = when (this) {
        is Scene.Message -> SceneKind.MESSAGE
        is Scene.Delay -> SceneKind.DELAY
        is Scene.Typing -> SceneKind.TYPING
        is Scene.Reaction -> SceneKind.REACTION
        is Scene.Zoom -> SceneKind.ZOOM
        is Scene.Shake -> SceneKind.SHAKE
        is Scene.ReadReceipt -> SceneKind.READ_RECEIPT
        is Scene.DateDivider -> SceneKind.DATE_DIVIDER
        is Scene.SystemNotice -> SceneKind.SYSTEM_NOTICE
        is Scene.DeleteMessage -> SceneKind.DELETE_MESSAGE
    }

/** A short one-line description of the scene's content, resolving message targets through [messages]. */
fun Scene.summary(messages: Map<String, Scene.Message>): String {
    fun target(id: String) = messages[id]?.text?.take(30) ?: "?"
    return when (this) {
        is Scene.Message -> "$sender: $text"
        is Scene.Delay -> "${durationMs} ms"
        is Scene.Typing -> "$sender, ${durationMs} ms"
        is Scene.Reaction -> "$sender $emoji → ${target(targetMessageId)}"
        is Scene.Zoom -> "${target(targetMessageId)}, ${durationMs} ms"
        is Scene.Shake -> "${target(targetMessageId)}, ${durationMs} ms"
        is Scene.ReadReceipt -> target(targetMessageId)
        is Scene.DateDivider -> label
        is Scene.SystemNotice -> text
        is Scene.DeleteMessage -> target(targetMessageId)
    }
}
