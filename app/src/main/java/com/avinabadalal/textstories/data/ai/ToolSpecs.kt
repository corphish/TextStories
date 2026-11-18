package com.avinabadalal.textstories.data.ai

import com.avinabadalal.textstories.domain.ai.AiQuestion
import com.avinabadalal.textstories.domain.ai.ToolCall
import com.avinabadalal.textstories.domain.ai.ToolNames
import com.google.firebase.ai.type.FunctionDeclaration
import com.google.firebase.ai.type.JsonSchema
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.TemplateFunctionDeclaration
import com.google.firebase.ai.type.TemplateTool
import com.google.firebase.ai.type.Tool
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * How the script tools are described to models: as function declarations for inline cloud models, as template
 * function declarations for server prompt templates, and as a JSON schema for models without tool support.
 */
internal object ToolSpecs {

    /** The type of one tool argument. */
    private sealed interface Field {
        val description: String

        data class Text(override val description: String) : Field
        data class Whole(override val description: String) : Field
        data class Flag(override val description: String) : Field
        data class Choice(override val description: String, val values: List<String>) : Field
        data class TextList(override val description: String) : Field

        fun toSchema(): Schema = when (this) {
            is Text -> Schema.string(description)
            is Whole -> Schema.integer(description)
            is Flag -> Schema.boolean(description)
            is Choice -> Schema.enumeration(values, description)
            is TextList -> Schema.array(Schema.string(), description)
        }

        fun toJsonSchema(): JsonSchema<*> = when (this) {
            is Text -> JsonSchema.string(description)
            is Whole -> JsonSchema.integer(description)
            is Flag -> JsonSchema.boolean(description)
            is Choice -> JsonSchema.enumeration(values, description)
            is TextList -> JsonSchema.array(JsonSchema.string(), description)
        }
    }

    private class ToolSpec(
        val name: String,
        val description: String,
        val parameters: Map<String, Field>,
        val optional: List<String> = emptyList(),
    )

    private val sceneTypes = listOf(
        "message", "delay", "typing", "reaction", "zoom", "shake",
        "readReceipt", "dateDivider", "systemNotice", "deleteMessage",
    )

    private val sceneFields: Map<String, Field> = mapOf(
        "sender" to Field.Text("Who sends it: 'me' or a participant name (message, typing, reaction)"),
        "text" to Field.Text("The text (message, systemNotice)"),
        "timeSent" to Field.Text("Time shown on a message as HH:mm (message)"),
        "durationMs" to Field.Whole("Duration in milliseconds (delay, typing, zoom, shake)"),
        "targetMessageId" to Field.Text("Id of an earlier message scene (reaction, zoom, shake, readReceipt, deleteMessage)"),
        "emoji" to Field.Text("The reaction emoji (reaction)"),
        "label" to Field.Text("The divider text such as 'Today' (dateDivider)"),
    )

    private val propertyFields: Map<String, Field> = mapOf(
        "name" to Field.Text("Chat name, the contact or group name"),
        "isGroupChat" to Field.Flag("True for a group chat"),
        "theme" to Field.Choice("Chat appearance", listOf("light", "dark")),
        "ourChatBubbleForegroundColor" to Field.Text("Text color of our bubbles as #RRGGBB"),
        "ourChatBubbleBackgroundColor" to Field.Text("Color of our bubbles as #RRGGBB"),
        "theirChatBubbleForegroundColor" to Field.Text("Text color of their bubbles as #RRGGBB"),
        "theirChatBubbleBackgroundColor" to Field.Text("Color of their bubbles as #RRGGBB"),
        "participants" to Field.TextList("The complete list of people in the chat, excluding 'me'; it replaces the whole list, so include everyone who stays. To rename someone use rename_participant"),
        "storyName" to Field.Text("Name of the story"),
        "fontSize" to Field.Whole("Message font size in sp, 8 to 48"),
    )

    private val idField = Field.Text("Id of the scene")
    private val afterField = Field.Text("Id of the scene to insert or move after; omit to add at the end (or move to the start)")

    private val specs = listOf(
        ToolSpec(
            ToolNames.UPDATE_PROPERTIES,
            "Change chat properties. Only pass the properties that change.",
            propertyFields,
            propertyFields.keys.toList(),
        ),
        ToolSpec(
            ToolNames.ADD_SCENE,
            "Add a scene. Choose a short unique id (m1, m2, ...) for every scene so later scenes can target it.",
            mapOf("type" to Field.Choice("Scene type", sceneTypes), "id" to idField, "afterSceneId" to afterField) + sceneFields,
            listOf("id", "afterSceneId") + sceneFields.keys,
        ),
        ToolSpec(
            ToolNames.UPDATE_SCENE,
            "Change fields of an existing scene. Only pass the fields that change.",
            mapOf("sceneId" to idField) + sceneFields,
            sceneFields.keys.toList(),
        ),
        ToolSpec(ToolNames.REMOVE_SCENE, "Remove a scene together with the scenes that target it.", mapOf("sceneId" to idField)),
        ToolSpec(
            ToolNames.RENAME_PARTICIPANT,
            "Rename a participant everywhere: in the participants list and as the sender of all their scenes. Use this instead of update_properties to change a name.",
            mapOf("from" to Field.Text("The participant's current name"), "to" to Field.Text("The new name")),
        ),
        ToolSpec(
            ToolNames.MOVE_SCENE,
            "Move a scene to just after another scene.",
            mapOf("sceneId" to idField, "afterSceneId" to afterField),
            listOf("afterSceneId"),
        ),
    )

    private val askUserSpec = ToolSpec(
        ToolNames.ASK_USER,
        "Ask the user ONE short question when an essential detail of the request is missing and guessing would likely be wrong.",
        mapOf(
            "question" to Field.Text("The question, one short sentence"),
            "options" to Field.TextList("Up to 4 short suggested answers"),
        ),
        listOf("options"),
    )

    /** The tools as function declarations for inline cloud models; [allowQuestions] adds `ask_user`. */
    fun tools(allowQuestions: Boolean): List<Tool> = listOf(
        Tool.functionDeclarations(
            (if (allowQuestions) specs + askUserSpec else specs).map { spec ->
                FunctionDeclaration(
                    name = spec.name,
                    description = spec.description,
                    parameters = spec.parameters.mapValues { it.value.toSchema() },
                    optionalParameters = spec.optional,
                )
            },
        ),
    )

    /**
     * The tool schemas for server prompt templates. The template must list the same tool names; these
     * client-side schemas override any schema in the template.
     */
    val templateTools: List<TemplateTool> = listOf(
        TemplateTool.functionDeclarations(
            specs.map { spec ->
                TemplateFunctionDeclaration(
                    name = spec.name,
                    inputSchema = JsonSchema.obj(
                        spec.parameters.mapValues { it.value.toJsonSchema() },
                        spec.optional,
                        spec.description,
                    ),
                )
            },
        ),
    )

    /**
     * Reads the tool calls out of a model answer. A small on-device model does not always follow the requested
     * format, so these shapes are accepted: `{"calls": [...]}`, a bare array of calls, or a single call object. A call whose
     * "tool" is a scene type such as `delay` is read as `add_scene` of that type.
     *
     * @throws IllegalStateException if the answer holds no usable call.
     */
    fun parseCalls(answer: JsonElement): List<ToolCall> {
        val calls = when (answer) {
            is JsonArray -> answer
            is JsonObject -> answer["calls"] as? JsonArray ?: if ("tool" in answer) JsonArray(listOf(answer)) else null
            else -> null
        }
        check(calls != null && calls.isNotEmpty()) { "The on-device model's answer contained no tool calls" }
        return calls.map { element ->
            val call = element.jsonObject
            val tool = call["tool"]?.jsonPrimitive?.content ?: error("A tool call has no \"tool\"")
            val args = call.filterKeys { it != "tool" }
            when {
                tool in ToolNames.all || tool == ToolNames.ASK_USER -> ToolCall(tool, JsonObject(args))
                tool in sceneTypes -> ToolCall(ToolNames.ADD_SCENE, JsonObject(args + ("type" to JsonPrimitive(tool))))
                else -> error("Unknown tool \"$tool\"")
            }
        }
    }

    /** Reads the question out of the arguments of an `ask_user` call, or null if it has none. */
    fun parseQuestion(args: JsonObject): AiQuestion? {
        val text = args["question"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
        if (text.isEmpty()) return null
        val options = (args["options"] as? JsonArray)?.mapNotNull { it.jsonPrimitive.contentOrNull?.trim() }
            ?.filter { it.isNotEmpty() }?.take(MAX_OPTIONS).orEmpty()
        return AiQuestion(text, options)
    }

    private const val MAX_OPTIONS = 4
}
