package com.avinabadalal.textstories.domain.script

/** Raised when an edit would leave a script with problems it did not have before. */
class InvalidScriptEditException(val issues: List<ValidationIssue>) :
    Exception(issues.joinToString("; ") { issue -> issue.sceneId?.let { "[$it] " }.orEmpty() + issue.message })

/**
 * Optional replacements for the top-level properties of a script. Properties left null are unchanged.
 * Scenes, [Script.id], [Script.schemaVersion] and [Script.lastModified] cannot be changed this way.
 */
data class ScriptPropertyChanges(
    val name: String? = null,
    val isGroupChat: Boolean? = null,
    val theme: ChatTheme? = null,
    val ourChatBubbleForegroundColor: String? = null,
    val ourChatBubbleBackgroundColor: String? = null,
    val theirChatBubbleForegroundColor: String? = null,
    val theirChatBubbleBackgroundColor: String? = null,
    val participants: List<String>? = null,
    val storyName: String? = null,
    val fontSize: Int? = null,
)

/**
 * The create/update/delete operations on a [Script]. These are pure functions: each returns a new script and
 * never mutates its input, which makes them suitable both for the UI and as LLM-callable tools.
 *
 * Every operation returns a failure with an [InvalidScriptEditException] if the edit would introduce a problem
 * that [ScriptValidator] does not already report for the input script. Scenes are always addressed by id.
 */
object ScriptEditor {

    /** Applies the non-null [changes] to the script properties. */
    fun updateProperties(script: Script, changes: ScriptPropertyChanges): Result<Script> = script.edit {
        copy(
            name = changes.name ?: name,
            isGroupChat = changes.isGroupChat ?: isGroupChat,
            theme = changes.theme ?: theme,
            ourChatBubbleForegroundColor = changes.ourChatBubbleForegroundColor ?: ourChatBubbleForegroundColor,
            ourChatBubbleBackgroundColor = changes.ourChatBubbleBackgroundColor ?: ourChatBubbleBackgroundColor,
            theirChatBubbleForegroundColor = changes.theirChatBubbleForegroundColor ?: theirChatBubbleForegroundColor,
            theirChatBubbleBackgroundColor = changes.theirChatBubbleBackgroundColor ?: theirChatBubbleBackgroundColor,
            participants = changes.participants ?: participants,
            storyName = changes.storyName ?: storyName,
            fontSize = changes.fontSize ?: fontSize,
        )
    }

    /**
     * Renames the participant [from] to [to] everywhere: in the participants list and as the sender of every scene.
     * In a personal chat named after the participant, the chat name changes too. Fails if [from] is not a participant
     * or [to] is already one (or is blank or `me`).
     */
    fun renameParticipant(script: Script, from: String, to: String): Result<Script> = script.edit {
        val newName = to.trim()
        require(from in participants) { "'$from' is not a participant. Participants: ${participants.joinToString().ifEmpty { "none" }}" }
        require(newName.isNotEmpty() && newName != Script.ME) { "The new name must not be blank or '${Script.ME}'" }
        require(newName == from || newName !in participants) { "'$newName' is already a participant" }
        fun String.renamed() = if (this == from) newName else this
        copy(
            name = if (!isGroupChat && name == from) newName else name,
            participants = participants.map { it.renamed() },
            scenes = scenes.map { scene ->
                when (scene) {
                    is Scene.Message -> scene.copy(sender = scene.sender.renamed())
                    is Scene.Typing -> scene.copy(sender = scene.sender.renamed())
                    is Scene.Reaction -> scene.copy(sender = scene.sender.renamed())
                    else -> scene
                }
            },
        )
    }

    /**
     * Inserts [scene] after the scene with id [afterSceneId], or at the end when it is null.
     * Fails if [afterSceneId] does not exist.
     */
    fun addScene(script: Script, scene: Scene, afterSceneId: String? = null): Result<Script> = script.edit {
        val index = if (afterSceneId == null) scenes.size else indexOfScene(afterSceneId) + 1
        copy(scenes = scenes.toMutableList().apply { add(index, scene) })
    }

    /** Replaces the scene whose id equals [scene]'s id. Fails if there is no such scene. */
    fun updateScene(script: Script, scene: Scene): Result<Script> = script.edit {
        val index = indexOfScene(scene.id)
        copy(scenes = scenes.toMutableList().apply { set(index, scene) })
    }

    /**
     * Removes the scene with id [sceneId] together with every scene that targets it, so that no dangling
     * references remain. Fails if there is no such scene.
     */
    fun removeScene(script: Script, sceneId: String): Result<Script> = script.edit {
        indexOfScene(sceneId)
        copy(scenes = scenes.filter { it.id != sceneId && it.targetMessageIdOrNull() != sceneId })
    }

    /**
     * Moves the scene with id [sceneId] to just after the scene with id [afterSceneId], or to the start when
     * [afterSceneId] is null. Fails if either scene does not exist or the move puts a scene before its target.
     */
    fun moveScene(script: Script, sceneId: String, afterSceneId: String?): Result<Script> = script.edit {
        val moving = scenes[indexOfScene(sceneId)]
        val remaining = scenes.filter { it.id != sceneId }
        val index = if (afterSceneId == null) 0 else remaining.indexOfFirst { it.id == afterSceneId } + 1
        require(afterSceneId == null || index > 0) { "No scene with id '$afterSceneId'" }
        copy(scenes = remaining.toMutableList().apply { add(index, moving) })
    }

    private fun Script.indexOfScene(sceneId: String): Int =
        scenes.indexOfFirst { it.id == sceneId }.also { require(it >= 0) { "No scene with id '$sceneId'" } }

    private fun Scene.targetMessageIdOrNull(): String? = when (this) {
        is Scene.Reaction -> targetMessageId
        is Scene.Zoom -> targetMessageId
        is Scene.Shake -> targetMessageId
        is Scene.ReadReceipt -> targetMessageId
        is Scene.DeleteMessage -> targetMessageId
        else -> null
    }

    private fun Script.edit(transform: Script.() -> Script): Result<Script> = runCatching {
        val edited = transform()
        val newIssues = ScriptValidator.validate(edited) - ScriptValidator.validate(this).toSet()
        if (newIssues.isNotEmpty()) throw InvalidScriptEditException(newIssues)
        edited
    }
}
