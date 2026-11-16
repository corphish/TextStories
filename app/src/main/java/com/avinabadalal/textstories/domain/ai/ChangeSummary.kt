package com.avinabadalal.textstories.domain.ai

import com.avinabadalal.textstories.domain.script.Scene
import com.avinabadalal.textstories.domain.script.Script

/**
 * Describes the net effect of an AI turn in one short sentence, such as
 * `Added 6 messages and 3 typing indicators; renamed the chat to "Mom".`, by comparing the script [before] and [after].
 */
fun summarizeChanges(before: Script, after: Script): String {
    val beforeById = before.scenes.associateBy { it.id }
    val afterById = after.scenes.associateBy { it.id }
    val added = after.scenes.filter { it.id !in beforeById }
    val removed = before.scenes.filter { it.id !in afterById }
    val edited = after.scenes.filter { scene -> beforeById[scene.id]?.let { it != scene } == true }
    val commonBefore = before.scenes.map { it.id }.filter { it in afterById }
    val commonAfter = after.scenes.map { it.id }.filter { it in beforeById }
    val reordered = commonBefore != commonAfter

    val parts = buildList {
        if (added.isNotEmpty()) add("added ${added.describeCounts()}")
        if (edited.isNotEmpty()) add("edited ${edited.describeCounts()}")
        if (removed.isNotEmpty()) add("removed ${removed.describeCounts()}")
        if (reordered) add("reordered scenes")
        addAll(propertyChanges(before, after))
    }
    if (parts.isEmpty()) return "Nothing changed."
    return parts.joinToString("; ").replaceFirstChar { it.uppercase() } + "."
}

private fun propertyChanges(before: Script, after: Script): List<String> = buildList {
    if (before.name != after.name) add("renamed the chat to \"${after.name}\"")
    if (before.participants != after.participants) add("set the participants to ${after.participants.joinToString().ifEmpty { "nobody" }}")
    if (before.storyName != after.storyName) add("named the story \"${after.storyName}\"")
    if (before.isGroupChat != after.isGroupChat) add(if (after.isGroupChat) "made it a group chat" else "made it a personal chat")
    if (before.theme != after.theme) add("switched to the ${after.theme.name.lowercase()} theme")
    val colorsChanged = before.ourChatBubbleForegroundColor != after.ourChatBubbleForegroundColor ||
        before.ourChatBubbleBackgroundColor != after.ourChatBubbleBackgroundColor ||
        before.theirChatBubbleForegroundColor != after.theirChatBubbleForegroundColor ||
        before.theirChatBubbleBackgroundColor != after.theirChatBubbleBackgroundColor
    if (colorsChanged) add("changed the bubble colors")
    if (before.fontSize != after.fontSize) add("set the font size to ${after.fontSize}")
}

/** `6 messages, 3 typing indicators and 2 pauses`, in the order the kinds first appear. */
private fun List<Scene>.describeCounts(): String {
    val counts = groupingBy { it.noun() }.eachCount()
    val phrases = counts.map { (noun, count) -> if (count == 1) "1 ${noun.first}" else "$count ${noun.second}" }
    return if (phrases.size <= 1) phrases.joinToString() else phrases.dropLast(1).joinToString(", ") + " and " + phrases.last()
}

/** The singular and plural name of this kind of scene. */
private fun Scene.noun(): Pair<String, String> = when (this) {
    is Scene.Message -> "message" to "messages"
    is Scene.Delay -> "pause" to "pauses"
    is Scene.Typing -> "typing indicator" to "typing indicators"
    is Scene.Reaction -> "reaction" to "reactions"
    is Scene.Zoom -> "zoom effect" to "zoom effects"
    is Scene.Shake -> "shake effect" to "shake effects"
    is Scene.ReadReceipt -> "read receipt" to "read receipts"
    is Scene.DateDivider -> "date divider" to "date dividers"
    is Scene.SystemNotice -> "system notice" to "system notices"
    is Scene.DeleteMessage -> "deleted-message marker" to "deleted-message markers"
}
