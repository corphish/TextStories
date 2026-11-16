package com.avinabadalal.textstories.data.ai

import com.avinabadalal.textstories.domain.ai.AiRunInfo
import com.avinabadalal.textstories.domain.ai.AiRuntime
import com.avinabadalal.textstories.domain.ai.ScriptAiBackend
import com.avinabadalal.textstories.domain.ai.ScriptToolbox
import com.google.firebase.ai.InferenceMode
import com.google.firebase.ai.type.PublicPreviewAPI
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject

/**
 * On-device model that edits the script. The on-device model cannot call functions, so it answers with JSON
 * listing the tool calls (see [ToolSpecs.callsSchema]), which are then run like function calls. Every call must
 * succeed; otherwise the attempt fails so that another backend can redo it cleanly.
 */
@OptIn(PublicPreviewAPI::class)
@Singleton
class OnDeviceEditBackend @Inject constructor(
    aiModels: AiModels,
    private val aiSettings: AiSettings,
    private val onDeviceModelManager: OnDeviceModelManager,
) : ScriptAiBackend {

    private val model by lazy {
        aiModels.structured(
        systemInstruction = AiPrompts.SYSTEM_INSTRUCTION + "\n" + CALLS_INSTRUCTION,
        schema = ToolSpecs.callsSchema,
        mode = InferenceMode.ONLY_ON_DEVICE,
        )
    }

    override val plannedRun = AiRunInfo(AiRuntime.ON_DEVICE, OnDeviceModelManager.DEFAULT_MODEL_NAME)

    override suspend fun isAvailable(): Boolean = onDeviceModelManager.isAvailable()

    override suspend fun run(prompt: String, toolbox: ScriptToolbox): AiRunInfo {
        val response = model.generateContent(AiPrompts.compactUserTurn(prompt, toolbox.script))
        val calls = ToolSpecs.parseCalls(parseJsonObject(checkNotNull(response.text) { "Empty response" }))
        calls.forEach { call -> toolbox.execute(call).getOrThrow() }
        return response.toRunInfo(onDeviceModelManager, aiSettings.current().cloudLiteModel)
    }

    /**
     * Parses the model's answer. A small on-device model may wrap the JSON in a code fence or add text around it, so
     * only the part from the first `{` to the last `}` is parsed.
     */
    private fun parseJsonObject(text: String): JsonObject {
        val start = text.indexOf('{')
        val end = text.lastIndexOf('}')
        check(start in 0 until end) { "The on-device model did not answer with JSON" }
        return try {
            lenientJson.parseToJsonElement(text.substring(start, end + 1)).jsonObject
        } catch (failure: SerializationException) {
            throw IllegalStateException("The on-device model's answer was not valid JSON", failure)
        }
    }

    private companion object {
        val lenientJson = Json { isLenient = true }
        const val CALLS_INSTRUCTION = """Answer with JSON: {"calls":[{"tool":"add_scene","type":"message","id":"m1","sender":"me","text":"Hi","timeSent":"10:00"}]}. Each entry in "calls" is one tool call: "tool" is the tool name and the other fields are its arguments."""
    }
}
