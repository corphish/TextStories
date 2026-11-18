package com.avinabadalal.textstories.domain.ai

import com.avinabadalal.textstories.domain.script.ChatTheme
import com.avinabadalal.textstories.domain.script.InvalidScriptEditException
import com.avinabadalal.textstories.domain.script.Scene
import com.avinabadalal.textstories.domain.script.Script
import com.avinabadalal.textstories.domain.script.ScriptCodec
import com.avinabadalal.textstories.domain.script.ScriptEditor
import com.avinabadalal.textstories.domain.script.ScriptPropertyChanges
import java.util.UUID
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive

/** A request from a model to run one of the [ScriptToolbox] tools. [args] are the tool's named arguments. */
data class ToolCall(val name: String, val args: JsonObject)

/** Names of the tools a model can call. */
object ToolNames {
    const val UPDATE_PROPERTIES = "update_properties"
    const val ADD_SCENE = "add_scene"
    const val UPDATE_SCENE = "update_scene"
    const val REMOVE_SCENE = "remove_scene"
    const val MOVE_SCENE = "move_scene"
    const val RENAME_PARTICIPANT = "rename_participant"

    /** Not a script edit: ends the turn with a question for the user. Handled by the cloud backend, so it is not in [all]. */
    const val ASK_USER = "ask_user"

    val all = listOf(UPDATE_PROPERTIES, ADD_SCENE, UPDATE_SCENE, REMOVE_SCENE, MOVE_SCENE, RENAME_PARTICIPANT)
}

/**
 * Runs model-requested tool calls against a script. Each tool is one of the [ScriptEditor] operations, with
 * arguments given as JSON so that a model can produce them. Scenes are addressed by id; new scenes may carry an id
 * chosen by the model so that later calls in the same batch can refer to them.
 *
 * @param initial the script the tools start from; [script] is the result of the calls so far.
 */
class ScriptToolbox(initial: Script) {

    var script: Script = initial
        private set

    /** Number of calls that changed the script. */
    var appliedCalls: Int = 0
        private set

    /** A question the model asked the user instead of (or after) editing, or null. */
    var question: AiQuestion? = null
        private set

    /** Records that the model asks the user [question]; the request then ends and the answer comes as the next message. */
    fun recordQuestion(question: AiQuestion) {
        this.question = question
    }

    /** One plain-words line per call that changed the script, such as `Added message from Sam: "Hi"`, oldest first. */
    val appliedSummaries: List<String> get() = summaries

    private val summaries = mutableListOf<String>()

    /**
     * Runs [call]. On success returns a short description of what changed; on failure returns the reason, which
     * is written so that a model can correct itself, and the script stays unchanged.
     */
    fun execute(call: ToolCall): Result<String> = runCatching {
        val before = script
        val edited = when (call.name) {
            ToolNames.UPDATE_PROPERTIES -> ScriptEditor.updateProperties(script, call.args.toPropertyChanges()).withParticipantHint()
            ToolNames.RENAME_PARTICIPANT -> ScriptEditor.renameParticipant(
                script,
                call.args.requireString("from"),
                call.args.requireString("to"),
            )
            ToolNames.ADD_SCENE -> ScriptEditor.addScene(script, newScene(call.args), call.args.string("afterSceneId"))
            ToolNames.UPDATE_SCENE -> ScriptEditor.updateScene(script, updatedScene(call.args))
            ToolNames.REMOVE_SCENE -> ScriptEditor.removeScene(script, call.args.sceneId())
            ToolNames.MOVE_SCENE -> ScriptEditor.moveScene(script, call.args.sceneId(), call.args.string("afterSceneId"))
            else -> error("Unknown tool '${call.name}'. Available tools: ${ToolNames.all.joinToString()}")
        }.getOrThrow()
        check(edited != script) { "${call.name} changed nothing; call it with values that differ from the current script" }
        script = edited
        appliedCalls++
        val summary = describeToolCall(call, before, edited)
        summaries += summary
        summary
    }

    /**
     * Scenes keep the sender names they have, so replacing the participants list can leave scenes with an unknown
     * sender. Tells the model what to do instead.
     */
    private fun Result<Script>.withParticipantHint(): Result<Script> = recoverCatching { failure ->
        if (failure is InvalidScriptEditException && failure.issues.any { it.message.startsWith("Unknown sender") }) {
            throw IllegalStateException(
                "${failure.message}. Scenes keep their sender names: use rename_participant to rename a participant, " +
                    "and remove or edit the scenes of a participant before dropping them from the list",
                failure,
            )
        }
        throw failure
    }

    private fun newScene(args: JsonObject): Scene {
        val type = args.requireString("type")
        val fields = args.sceneFields().toMutableMap()
        fields["type"] = JsonPrimitive(type)
        fields.putIfAbsent("id", JsonPrimitive(UUID.randomUUID().toString()))
        if (type == "message") fields.putIfAbsent("timeSent", JsonPrimitive(DEFAULT_TIME))
        if (type in TIMED_SCENE_TYPES) fields.putIfAbsent("durationMs", JsonPrimitive(DEFAULT_DURATION_MS))
        return decodeScene(fields)
    }

    private fun updatedScene(args: JsonObject): Scene {
        val sceneId = args.sceneId()
        val existing = script.scenes.firstOrNull { it.id == sceneId } ?: error("No scene with id '$sceneId'")
        val fields = ScriptCodec.sceneToJson(existing).toMutableMap()
        args.sceneFields().forEach { (key, value) -> if (key != "id" && key != "type") fields[key] = value }
        return decodeScene(fields)
    }

    private fun decodeScene(fields: Map<String, JsonElement>): Scene = try {
        ScriptCodec.sceneFromJson(JsonObject(fields))
    } catch (failure: Exception) {
        error("Invalid scene: ${failure.message?.lineSequence()?.firstOrNull() ?: failure}")
    }

    private fun JsonObject.toPropertyChanges() = ScriptPropertyChanges(
        name = string("name"),
        isGroupChat = this["isGroupChat"]?.takeIf { it !is JsonNull }?.jsonPrimitive?.booleanOrNull,
        theme = string("theme")?.let { value ->
            ChatTheme.entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: error("theme must be 'light' or 'dark'")
        },
        ourChatBubbleForegroundColor = string("ourChatBubbleForegroundColor"),
        ourChatBubbleBackgroundColor = string("ourChatBubbleBackgroundColor"),
        theirChatBubbleForegroundColor = string("theirChatBubbleForegroundColor"),
        theirChatBubbleBackgroundColor = string("theirChatBubbleBackgroundColor"),
        participants = participantNames(),
        storyName = string("storyName"),
        fontSize = this["fontSize"]?.takeIf { it !is JsonNull }?.jsonPrimitive?.let { it.intOrNull ?: it.doubleOrNull?.toInt() },
    )

    /**
     * The participants argument as a list of names. A model may send a list, or one string such as "Sam, Alex";
     * blank entries are dropped.
     */
    private fun JsonObject.participantNames(): List<String>? {
        val names = when (val value = this["participants"]) {
            is JsonArray -> value.mapNotNull { (it as? JsonPrimitive)?.contentOrNull }
            is JsonPrimitive -> if (value is JsonNull) return null else value.content.split(',')
            else -> return null
        }
        return names.map { it.trim() }.filter { it.isNotEmpty() }
    }

    /** The scene field arguments, with null values dropped and numbers written by a model as `1000.0` made whole. */
    private fun JsonObject.sceneFields(): Map<String, JsonElement> = entries
        .filter { (key, value) -> key in SCENE_FIELDS && value !is JsonNull }
        .associate { (key, value) ->
            key to if (key == "durationMs") value.jsonPrimitive.doubleOrNull?.let { JsonPrimitive(it.toLong()) } ?: value else value
        }

    private fun JsonObject.string(key: String): String? = this[key]?.takeIf { it !is JsonNull }?.jsonPrimitive?.contentOrNull

    /** The id of the scene a call acts on. Small models often send it as "id" instead of "sceneId", which is accepted too. */
    private fun JsonObject.sceneId(): String = string("sceneId") ?: string("id") ?: error("Missing required argument 'sceneId'")

    private fun JsonObject.requireString(key: String): String = string(key) ?: error("Missing required argument '$key'")

    private companion object {
        val SCENE_FIELDS = setOf("id", "sender", "text", "timeSent", "durationMs", "targetMessageId", "emoji", "label")
        val TIMED_SCENE_TYPES = setOf("delay", "typing", "zoom", "shake")
        const val DEFAULT_TIME = "12:00"
        const val DEFAULT_DURATION_MS = 1000L
    }
}
