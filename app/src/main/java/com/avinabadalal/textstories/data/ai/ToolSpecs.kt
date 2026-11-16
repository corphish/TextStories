package com.avinabadalal.textstories.data.ai

import com.avinabadalal.textstories.domain.ai.ToolCall
import com.avinabadalal.textstories.domain.ai.ToolNames
import com.google.firebase.ai.type.FunctionDeclaration
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.Tool
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** How the script tools are described to models: as function declarations, and as a JSON schema for models without tool support. */
internal object ToolSpecs {

    private val sceneTypes = listOf(
        "message", "delay", "typing", "reaction", "zoom", "shake",
        "readReceipt", "dateDivider", "systemNotice", "deleteMessage",
    )

    private val sceneFieldSchemas: Map<String, Schema> = mapOf(
        "sender" to Schema.string("Who sends it: 'me' or a participant name (message, typing, reaction)"),
        "text" to Schema.string("The text (message, systemNotice)"),
        "timeSent" to Schema.string("Time shown on a message as HH:mm (message)"),
        "durationMs" to Schema.integer("Duration in milliseconds (delay, typing, zoom, shake)"),
        "targetMessageId" to Schema.string("Id of an earlier message scene (reaction, zoom, shake, readReceipt, deleteMessage)"),
        "emoji" to Schema.string("The reaction emoji (reaction)"),
        "label" to Schema.string("The divider text such as 'Today' (dateDivider)"),
    )

    private val propertySchemas: Map<String, Schema> = mapOf(
        "name" to Schema.string("Chat name, the contact or group name"),
        "isGroupChat" to Schema.boolean("True for a group chat"),
        "theme" to Schema.enumeration(listOf("light", "dark"), "Chat appearance"),
        "ourChatBubbleForegroundColor" to Schema.string("Text color of our bubbles as #RRGGBB"),
        "ourChatBubbleBackgroundColor" to Schema.string("Color of our bubbles as #RRGGBB"),
        "theirChatBubbleForegroundColor" to Schema.string("Text color of their bubbles as #RRGGBB"),
        "theirChatBubbleBackgroundColor" to Schema.string("Color of their bubbles as #RRGGBB"),
        "participants" to Schema.array(Schema.string(), "Names of the people in the chat, excluding 'me'; replaces the whole list"),
        "storyName" to Schema.string("Name of the story"),
        "fontSize" to Schema.integer("Message font size in sp, 8 to 48"),
    )

    private val idSchema = Schema.string("Id of the scene")
    private val afterSchema = Schema.string("Id of the scene to insert or move after; omit to add at the end (or move to the start)")

    /** The tools as function declarations for cloud models. */
    val tools: List<Tool> = listOf(
        Tool.functionDeclarations(
            listOf(
                FunctionDeclaration(
                    name = ToolNames.UPDATE_PROPERTIES,
                    description = "Change chat properties. Only pass the properties that change.",
                    parameters = propertySchemas,
                    optionalParameters = propertySchemas.keys.toList(),
                ),
                FunctionDeclaration(
                    name = ToolNames.ADD_SCENE,
                    description = "Add a scene. Choose a short unique id (m1, m2, ...) for every scene so later scenes can target it.",
                    parameters = mapOf(
                        "type" to Schema.enumeration(sceneTypes, "Scene type"),
                        "id" to idSchema,
                        "afterSceneId" to afterSchema,
                    ) + sceneFieldSchemas,
                    optionalParameters = listOf("id", "afterSceneId") + sceneFieldSchemas.keys,
                ),
                FunctionDeclaration(
                    name = ToolNames.UPDATE_SCENE,
                    description = "Change fields of an existing scene. Only pass the fields that change.",
                    parameters = mapOf("sceneId" to idSchema) + sceneFieldSchemas,
                    optionalParameters = sceneFieldSchemas.keys.toList(),
                ),
                FunctionDeclaration(
                    name = ToolNames.REMOVE_SCENE,
                    description = "Remove a scene together with the scenes that target it.",
                    parameters = mapOf("sceneId" to idSchema),
                ),
                FunctionDeclaration(
                    name = ToolNames.MOVE_SCENE,
                    description = "Move a scene to just after another scene.",
                    parameters = mapOf("sceneId" to idSchema, "afterSceneId" to afterSchema),
                    optionalParameters = listOf("afterSceneId"),
                ),
            ),
        ),
    )

    private val callFields: Map<String, Schema> = buildMap {
        put("tool", Schema.enumeration(ToolNames.all, "The tool to run"))
        put("type", Schema.enumeration(sceneTypes, "Scene type (add_scene)"))
        put("id", idSchema)
        put("sceneId", idSchema)
        put("afterSceneId", afterSchema)
        putAll(sceneFieldSchemas)
        putAll(propertySchemas)
    }

    /** A schema for `{ "calls": [ { "tool": ..., ...arguments } ] }`, used by models that cannot call functions. */
    val callsSchema: Schema = Schema.obj(
        mapOf(
            "calls" to Schema.array(
                Schema.obj(callFields, optionalProperties = callFields.keys.filter { it != "tool" }),
                "The tool calls to run, in order",
            ),
        ),
    )

    /** Reads the tool calls out of a response that follows [callsSchema]. */
    fun parseCalls(responseJson: JsonObject): List<ToolCall> =
        (responseJson["calls"] as? JsonArray).orEmpty().map { element ->
            val call = element.jsonObject
            ToolCall(
                name = call.getValue("tool").jsonPrimitive.content,
                args = JsonObject(call.filterKeys { it != "tool" }),
            )
        }

    private fun JsonArray?.orEmpty(): JsonArray = this ?: JsonArray(emptyList())
}
