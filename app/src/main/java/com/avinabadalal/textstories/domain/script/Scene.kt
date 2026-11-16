package com.avinabadalal.textstories.domain.script

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * One step of a [Script]. Scenes play strictly in list order.
 *
 * Every scene has a unique [id]. Scenes that act on an older message refer to it by `targetMessageId`,
 * which is the [id] of an earlier [Message] scene.
 */
@Serializable
sealed interface Scene {
    /** Unique identifier of this scene within its script. */
    val id: String

    /** A message arrives. [sender] is [Script.ME] or a participant name; [timeSent] is `"HH:mm"`. */
    @Serializable
    @SerialName("message")
    data class Message(
        override val id: String,
        val sender: String,
        val text: String,
        val timeSent: String,
    ) : Scene

    /** A pause in the conversation; nothing is shown. */
    @Serializable
    @SerialName("delay")
    data class Delay(
        override val id: String,
        val durationMs: Long,
    ) : Scene

    /** A typing indicator for [sender] shown for [durationMs]. */
    @Serializable
    @SerialName("typing")
    data class Typing(
        override val id: String,
        val sender: String,
        val durationMs: Long,
    ) : Scene

    /** [sender] reacts with [emoji] to the message [targetMessageId]. */
    @Serializable
    @SerialName("reaction")
    data class Reaction(
        override val id: String,
        val targetMessageId: String,
        val sender: String,
        val emoji: String,
    ) : Scene

    /** Zooms in and out on the message [targetMessageId] for [durationMs]. */
    @Serializable
    @SerialName("zoom")
    data class Zoom(
        override val id: String,
        val targetMessageId: String,
        val durationMs: Long,
    ) : Scene

    /** Shakes the message [targetMessageId] for emphasis for [durationMs]. */
    @Serializable
    @SerialName("shake")
    data class Shake(
        override val id: String,
        val targetMessageId: String,
        val durationMs: Long,
    ) : Scene

    /** Marks the message [targetMessageId] as read. */
    @Serializable
    @SerialName("readReceipt")
    data class ReadReceipt(
        override val id: String,
        val targetMessageId: String,
    ) : Scene

    /** A date separator such as "Today" or "12 March". */
    @Serializable
    @SerialName("dateDivider")
    data class DateDivider(
        override val id: String,
        val label: String,
    ) : Scene

    /** A system line such as "Alex joined the group". */
    @Serializable
    @SerialName("systemNotice")
    data class SystemNotice(
        override val id: String,
        val text: String,
    ) : Scene

    /** The message [targetMessageId] is deleted and replaced by a "message deleted" placeholder. */
    @Serializable
    @SerialName("deleteMessage")
    data class DeleteMessage(
        override val id: String,
        val targetMessageId: String,
    ) : Scene
}
