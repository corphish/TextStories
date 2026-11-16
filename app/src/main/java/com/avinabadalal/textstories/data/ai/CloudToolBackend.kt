package com.avinabadalal.textstories.data.ai

import com.avinabadalal.textstories.domain.ai.ScriptAiBackend
import com.avinabadalal.textstories.domain.ai.ScriptToolbox
import com.avinabadalal.textstories.domain.ai.ToolCall
import com.google.firebase.ai.type.FunctionResponsePart
import com.google.firebase.ai.type.PublicPreviewAPI
import com.google.firebase.ai.type.content
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * Cloud model that edits the script through function calling. When a tool call fails, the error is handed back
 * to the model so that it can correct the call, for a few rounds.
 */
@OptIn(PublicPreviewAPI::class)
@Singleton
class CloudToolBackend @Inject constructor(
    aiModels: AiModels,
) : ScriptAiBackend {

    private val model = aiModels.cloudWithTools(AiPrompts.SYSTEM_INSTRUCTION, ToolSpecs.tools)

    override suspend fun isAvailable(): Boolean = true

    override suspend fun run(prompt: String, toolbox: ScriptToolbox) {
        val chat = model.startChat()
        var response = chat.sendMessage(AiPrompts.userTurn(prompt, toolbox.script))
        repeat(MAX_ROUNDS) {
            val calls = response.functionCalls
            if (calls.isEmpty()) return
            val results = calls.map { call ->
                val result = toolbox.execute(ToolCall(call.name, JsonObject(call.args)))
                call.name to result
            }
            if (results.all { it.second.isSuccess }) return
            response = chat.sendMessage(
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
    }

    private companion object {
        const val MAX_ROUNDS = 3
    }
}
