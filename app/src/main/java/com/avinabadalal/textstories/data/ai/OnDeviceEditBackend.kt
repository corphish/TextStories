package com.avinabadalal.textstories.data.ai

import com.avinabadalal.textstories.domain.ai.AiRunInfo
import com.avinabadalal.textstories.domain.ai.AiRuntime
import com.avinabadalal.textstories.domain.ai.ScriptAiBackend
import com.avinabadalal.textstories.domain.ai.ScriptToolbox
import com.google.firebase.ai.InferenceMode
import com.google.firebase.ai.type.PublicPreviewAPI
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.serialization.json.Json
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
        val response = model.generateContent(AiPrompts.userTurn(prompt, toolbox.script))
        val calls = ToolSpecs.parseCalls(Json.parseToJsonElement(checkNotNull(response.text) { "Empty response" }).jsonObject)
        calls.forEach { call -> toolbox.execute(call).getOrThrow() }
        return response.toRunInfo(onDeviceModelManager, aiSettings.current().cloudLiteModel)
    }

    private companion object {
        const val CALLS_INSTRUCTION = """Answer with JSON: {"calls":[{"tool":"add_scene","type":"message","id":"m1","sender":"me","text":"Hi","timeSent":"10:00"}]}. Each entry in "calls" is one tool call: "tool" is the tool name and the other fields are its arguments."""
    }
}
