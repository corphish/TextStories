package com.avinabadalal.textstories.domain.script

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Light or dark appearance of the chat. */
@Serializable
enum class ChatTheme {
    @SerialName("light") LIGHT,
    @SerialName("dark") DARK,
}

/**
 * A chat script: the chat appearance plus the ordered [scenes] that are played.
 *
 * Colors are `#RRGGBB` hex strings. [sender][Scene.Message.sender] names are [ME] or an entry of [participants].
 *
 * @property id unique id; also the Room key, Firestore document id and share-link id.
 * @property name chat name, usually the contact or group name.
 * @property isGroupChat group chats show sender names, personal chats do not.
 * @property participants names of the people in the chat, excluding the owner.
 * @property schemaVersion version of the script schema this script follows.
 * @property createdByName name of the author.
 * @property createdByEmail email of the author; blank when the author opted out of sharing it.
 * @property storyName name of the story the script follows.
 * @property fontSize message font size in sp.
 * @property lastModified epoch millis of the last edit; used to resolve local/server conflicts.
 */
@Serializable
data class Script(
    val id: String,
    val name: String,
    val isGroupChat: Boolean = false,
    val theme: ChatTheme = ChatTheme.LIGHT,
    val ourChatBubbleForegroundColor: String = "#FFFFFF",
    val ourChatBubbleBackgroundColor: String = "#0B93F6",
    val theirChatBubbleForegroundColor: String = "#000000",
    val theirChatBubbleBackgroundColor: String = "#E5E5EA",
    val participants: List<String> = emptyList(),
    val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    val createdByName: String = "",
    val createdByEmail: String = "",
    val storyName: String = "",
    val scenes: List<Scene> = emptyList(),
    val fontSize: Int = 16,
    val lastModified: Long = 0L,
) {
    companion object {
        /** Sender name of the chat owner. */
        const val ME = "me"

        /** Newest schema version this app can write. */
        const val CURRENT_SCHEMA_VERSION = 1
    }
}
