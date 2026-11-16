package com.avinabadalal.textstories.data.ai

import android.util.Log
import com.avinabadalal.textstories.domain.ai.AiRequestContext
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
import kotlinx.serialization.json.JsonElement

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
            onDeviceModel = aiSettings.onDeviceEditOption(),
        )
    }

    override val plannedRun = AiRunInfo(AiRuntime.ON_DEVICE, OnDeviceModelManager.DEFAULT_MODEL_NAME)

    override suspend fun isAvailable(): Boolean = onDeviceModelManager.isAvailable(aiSettings.onDeviceEditOption())

    override suspend fun run(prompt: String, toolbox: ScriptToolbox, context: AiRequestContext): AiRunInfo {
        val response = model.generateContent(AiPrompts.compactUserTurn(prompt, toolbox.script, context.history))
        val answer = checkNotNull(response.text) { "Empty response" }
        val calls = try {
            ToolSpecs.parseCalls(parseJson(answer))
        } catch (failure: Exception) {
            Log.w(TAG, "Unusable on-device answer (${answer.length} chars): ${answer.take(MAX_LOGGED_CHARS)}", failure)
            throw failure
        }
        calls.forEach { call -> toolbox.execute(call).getOrThrow() }
        return AiRunInfo(AiRuntime.ON_DEVICE, onDeviceModelManager.modelName(aiSettings.onDeviceEditOption()))
    }

    /**
     * Parses the model's answer. A small on-device model may wrap the JSON in a code fence or add text around it, so
     * only the part from the first `{` or `[` to the last `}` or `]` is parsed.
     */
    private fun parseJson(text: String): JsonElement {
        val start = text.indexOfFirst { it == '{' || it == '[' }
        val end = text.indexOfLast { it == '}' || it == ']' }
        check(start in 0 until end) { "The on-device model did not answer with JSON" }
        return try {
            lenientJson.parseToJsonElement(text.substring(start, end + 1))
        } catch (failure: SerializationException) {
            throw IllegalStateException("The on-device model's answer was not valid JSON", failure)
        }
    }

    private companion object {
        const val TAG = "OnDeviceEditBackend"
        const val MAX_LOGGED_CHARS = 1_500
        val lenientJson = Json { isLenient = true }
        const val CALLS_INSTRUCTION = """Answer with JSON only and no code fence: an object with a "calls" array, in the order the calls must run.
Each call has a "tool" field with one of update_properties, add_scene, update_scene, remove_scene or move_scene, and the arguments of that tool as further fields.
Never copy the existing scenes into the answer; only list the changes the request asks for."""
    }
}
