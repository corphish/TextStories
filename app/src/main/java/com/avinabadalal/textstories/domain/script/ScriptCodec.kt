package com.avinabadalal.textstories.domain.script

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** Thrown when a script's `schemaVersion` is newer than this app understands. */
class UnsupportedSchemaVersionException(val version: Int) :
    Exception("Script schema version $version is newer than the supported version ${Script.CURRENT_SCHEMA_VERSION}")

/** Converts a [Script] to and from its JSON form, which is also the shareable file format. */
object ScriptCodec {

    private val json = Json {
        classDiscriminator = "type"
        encodeDefaults = true
        ignoreUnknownKeys = true
        prettyPrint = true
    }

    private val compactJson = Json(from = json) { prettyPrint = false }

    /** Encodes [script] as compact JSON text without indentation, e.g. to put it into a model prompt. */
    fun encodeCompact(script: Script): String = compactJson.encodeToString(Script.serializer(), script)

    /** Encodes a single [scene] as a JSON object whose `type` field names the scene type. */
    fun sceneToJson(scene: Scene): JsonObject = json.encodeToJsonElement(Scene.serializer(), scene).jsonObject

    /**
     * Decodes a scene from a JSON object with a `type` field.
     *
     * @throws kotlinx.serialization.SerializationException if the type is unknown or a required field is missing.
     */
    fun sceneFromJson(scene: JsonObject): Scene = json.decodeFromJsonElement(Scene.serializer(), scene)

    /** Encodes [script] as JSON text. */
    fun encode(script: Script): String = json.encodeToString(Script.serializer(), script)

    /**
     * Decodes JSON text produced by this or any older version of the app.
     *
     * @throws UnsupportedSchemaVersionException if the script is from a newer app version.
     * @throws kotlinx.serialization.SerializationException if the text is not a valid script.
     */
    fun decode(text: String): Script {
        val root: JsonObject = json.parseToJsonElement(text).jsonObject
        val version = root["schemaVersion"]?.jsonPrimitive?.int ?: 1
        if (version > Script.CURRENT_SCHEMA_VERSION) throw UnsupportedSchemaVersionException(version)
        return json.decodeFromJsonElement(Script.serializer(), root)
    }
}
