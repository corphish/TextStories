package com.avinabadalal.textstories.data.ai

import android.util.Log
import com.avinabadalal.textstories.domain.ai.AiRunInfo
import com.avinabadalal.textstories.domain.ai.AiRuntime
import com.avinabadalal.textstories.domain.ai.ScriptAiBackend
import com.avinabadalal.textstories.domain.ai.ScriptToolbox
import com.avinabadalal.textstories.domain.ai.ToolCall
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.FunctionResponsePart
import com.google.firebase.ai.type.GenerateContentResponse
import com.google.firebase.ai.type.PromptBlockedException
import com.google.firebase.ai.type.PublicPreviewAPI
import com.google.firebase.ai.type.ResponseStoppedException
import com.google.firebase.ai.type.content
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * Cloud model that edits the script through function calling. When a tool call fails, the error is handed back
 * to the model so that it can correct the call, for a few rounds.
 *
 * The model, system instruction and tool names live in a server prompt template ([aiSettings.current().cloudTemplateId]) so
 * they can be changed without releasing the app. If the template cannot be used, for example because it does
 * not exist yet, the same prompt is sent from the app instead.
 */
@OptIn(PublicPreviewAPI::class)
@Singleton
class CloudToolBackend @Inject constructor(
    private val aiModels: AiModels,
    private val onDeviceModelManager: OnDeviceModelManager,
    private val aiSettings: AiSettings,
) : ScriptAiBackend {

    private val inlineModel by lazy { aiModels.cloudWithTools(AiPrompts.SYSTEM_INSTRUCTION, ToolSpecs.tools) }
    private val templateModel by lazy { aiModels.templateWithTools() }

    override val plannedRun: AiRunInfo
        get() = AiRunInfo(AiRuntime.CLOUD, aiSettings.current().cloudModel, viaServerTemplate = true)

    override suspend fun isAvailable(): Boolean = true

    override suspend fun run(prompt: String, toolbox: ScriptToolbox): AiRunInfo {
        return try {
            val chat = templateModel.startChat(aiSettings.current().cloudTemplateId, emptyMap())
            converse(prompt, toolbox, viaServerTemplate = true, chat::sendMessage)
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (blocked: PromptBlockedException) {
            throw blocked
        } catch (stopped: ResponseStoppedException) {
            throw stopped
        } catch (failure: Exception) {
            if (toolbox.appliedCalls > 0) throw failure
            Log.w(TAG, "Server prompt template unavailable, using the in-app prompt", failure)
            converse(prompt, toolbox, viaServerTemplate = false, inlineModel.startChat()::sendMessage)
        }
    }

    private suspend fun converse(
        prompt: String,
        toolbox: ScriptToolbox,
        viaServerTemplate: Boolean,
        send: suspend (Content) -> GenerateContentResponse,
    ): AiRunInfo {
        var response = send(content("user") { text(AiPrompts.userTurn(prompt, toolbox.script)) })
        val runInfo = response.toRunInfo(onDeviceModelManager, aiSettings.current().cloudModel, viaServerTemplate)
        repeat(MAX_ROUNDS) {
            val calls = response.functionCalls
            if (calls.isEmpty()) return runInfo
            val results = calls.map { call ->
                call.name to toolbox.execute(ToolCall(call.name, JsonObject(call.args)))
            }
            if (results.all { it.second.isSuccess }) return runInfo
            response = send(
                content(role = "function") {
                    results.forEach { (name, result) ->
                        val body = result.fold(
                            onSuccess = { JsonObject(mapOf("result" to JsonPrimitive(it))) },
                            onFailure = { JsonObject(mapOf("error" to JsonPrimitive(it.message ?: it.toString()))) },
                        )
                        part(FunctionResponsePart(name, body))
                    }
                },
            )
        }
        return runInfo
    }

    private companion object {
        const val TAG = "CloudToolBackend"
        const val MAX_ROUNDS = 3
    }
}
