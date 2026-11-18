package com.avinabadalal.textstories.domain.ai

import com.avinabadalal.textstories.domain.script.Scene
import com.avinabadalal.textstories.domain.script.Script
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive

/**
 * Describes in plain words what a tool call changed, for example `Added message from Alex: "On my way!"`,
 * by comparing the script [before] and [after] the call.
 */
internal fun describeToolCall(call: ToolCall, before: Script, after: Script): String = when (call.name) {
    ToolNames.UPDATE_PROPERTIES -> "Changed " + changedPropertyNames(call).joinToString(", ").ifEmpty { "chat settings" }
    ToolNames.ADD_SCENE -> after.scenes.firstOrNull { added -> before.scenes.none { it.id == added.id } }
        ?.let { "Added ${it.describe()}" } ?: "Added a scene"
    ToolNames.UPDATE_SCENE -> after.scenes.firstOrNull { it.id == call.args["sceneId"]?.plainText() }
        ?.let { "Edited ${it.describe()}" } ?: "Edited a scene"
    ToolNames.REMOVE_SCENE -> {
        val removed = before.scenes.filter { old -> after.scenes.none { it.id == old.id } }
        val first = removed.firstOrNull()?.describe() ?: "a scene"
        "Removed $first" + if (removed.size > 1) " and ${removed.size - 1} related" else ""
    }
    ToolNames.RENAME_PARTICIPANT -> "Renamed ${call.args["from"]?.plainText()} to ${call.args["to"]?.plainText()}"
    ToolNames.MOVE_SCENE -> after.scenes.firstOrNull { it.id == call.args["sceneId"]?.plainText() }
        ?.let { "Moved ${it.describe()}" } ?: "Moved a scene"
    else -> call.name
}

private fun changedPropertyNames(call: ToolCall): List<String> {
    val names = mapOf(
        "name" to "chat name",
        "isGroupChat" to "group chat setting",
        "theme" to "theme",
        "participants" to "participants",
        "storyName" to "story name",
        "fontSize" to "font size",
    )
    val colorKeys = call.args.keys.filter { it.endsWith("BubbleForegroundColor") || it.endsWith("BubbleBackgroundColor") }
    return names.filterKeys { it in call.args }.values.toList() + if (colorKeys.isNotEmpty()) listOf("bubble colors") else emptyList()
}

private fun JsonElement.plainText(): String? =
    (this as? JsonPrimitive)?.content

/** A short description of this scene, such as `message from Alex: "On my way!"` or `typing indicator for Sam`. */
fun Scene.describe(): String = when (this) {
    is Scene.Message -> "message from ${sender.displayName()}: \"${text.shorten()}\""
    is Scene.Delay -> "a ${"%.1f".format(durationMs / MS_PER_SECOND)} second pause"
    is Scene.Typing -> "typing indicator for ${sender.displayName()}"
    is Scene.Reaction -> "$emoji reaction from ${sender.displayName()}"
    is Scene.Zoom -> "zoom effect"
    is Scene.Shake -> "shake effect"
    is Scene.ReadReceipt -> "read receipt"
    is Scene.DateDivider -> "date divider \"${label.shorten()}\""
    is Scene.SystemNotice -> "system notice \"${text.shorten()}\""
    is Scene.DeleteMessage -> "deleted message"
}



private fun String.displayName() = if (this == Script.ME) "you" else this

private fun String.shorten(max: Int = MAX_QUOTE_LENGTH) = if (length <= max) this else take(max - 1) + "…"

private const val MS_PER_SECOND = 1000.0
private const val MAX_QUOTE_LENGTH = 40
