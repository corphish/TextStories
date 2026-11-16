package com.avinabadalal.textstories.data.ai

import android.os.SystemClock
import android.util.Log
import com.avinabadalal.textstories.domain.ai.AiQuestion
import com.avinabadalal.textstories.domain.ai.AiRequestContext
import com.avinabadalal.textstories.domain.ai.AiRunInfo
import com.avinabadalal.textstories.domain.ai.AiRuntime
import com.avinabadalal.textstories.domain.ai.ScriptAiBackend
import com.avinabadalal.textstories.domain.ai.ScriptToolbox
import com.avinabadalal.textstories.domain.ai.ToolCall
import com.avinabadalal.textstories.domain.ai.ToolNames
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.FunctionCallPart
import com.google.firebase.ai.type.FunctionResponsePart
import com.google.firebase.ai.type.GenerateContentResponse
import com.google.firebase.ai.type.PromptBlockedException
import com.google.firebase.ai.type.PublicPreviewAPI
import com.google.firebase.ai.type.ResponseStoppedException
import com.google.firebase.ai.type.content
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive

/**
 * Cloud model that edits the script through function calling. The result of every tool call, or its error, is handed
 * back to the model, which can then correct a call or continue with further ones, for a few rounds. The turn ends
 * when the model stops calling tools.
 *
 * The model may also ask the user a question through the `ask_user` tool; that ends the turn and the answer comes
 * as the next user message. The conversation so far is replayed as chat history on every turn, together with the
 * current script, so a manual edit or an undo between turns is never out of date.
 *
 * Optionally the model, system instruction and tool names live in a server prompt template (see the README). If
 * the template cannot be used, the same prompt is sent from the app instead.
 */
@OptIn(PublicPreviewAPI::class)
@Singleton
class CloudToolBackend @Inject constructor(
    private val aiModels: AiModels,
    private val onDeviceModelManager: OnDeviceModelManager,
    private val aiSettings: AiSettings,
) : ScriptAiBackend {

    private val inlineModels = ConcurrentHashMap<Boolean, GenerativeModel>()
    private val templateModel by lazy { aiModels.templateWithTools() }

    private fun inlineModel(allowQuestions: Boolean): GenerativeModel = inlineModels.getOrPut(allowQuestions) {
        aiModels.cloudWithTools(AiPrompts.systemInstruction(allowQuestions), ToolSpecs.tools(allowQuestions))
    }

    override val plannedRun: AiRunInfo
        get() = aiSettings.current().let { AiRunInfo(AiRuntime.CLOUD, it.cloudModel, viaServerTemplate = it.useServerTemplate) }

    override suspend fun isAvailable(): Boolean = true

    /** Elapsed-realtime millis until which the server prompt template is skipped after it failed. */
    @Volatile
    private var templateSkippedUntil = 0L

    override suspend fun run(prompt: String, toolbox: ScriptToolbox, context: AiRequestContext): AiRunInfo {
        val settings = aiSettings.current()
        if (!settings.useServerTemplate || SystemClock.elapsedRealtime() < templateSkippedUntil) {
            return converseInline(prompt, toolbox, context)
        }
        return try {
            withTimeout(TEMPLATE_TIMEOUT_MS) {
                val chat = templateModel.startChat(settings.cloudTemplateId, emptyMap(), context.history.toHistory())
                converse(prompt, toolbox, context, viaServerTemplate = true, chat::sendMessage)
            }
        } catch (cancellation: CancellationException) {
            // A timeout is a cancellation of the inner block only; real cancellation of the caller is rethrown.
            if (cancellation !is TimeoutCancellationException) throw cancellation
            fallBack(prompt, toolbox, context, cancellation)
        } catch (blocked: PromptBlockedException) {
            throw blocked
        } catch (stopped: ResponseStoppedException) {
            throw stopped
        } catch (failure: Exception) {
            fallBack(prompt, toolbox, context, failure)
        }
    }

    /**
     * Uses the in-app prompt after the server prompt template failed or timed out, and skips the template for a
     * while so that following requests do not wait for it again.
     */
    private suspend fun fallBack(prompt: String, toolbox: ScriptToolbox, context: AiRequestContext, failure: Exception): AiRunInfo {
        if (toolbox.appliedCalls > 0) throw failure
        Log.w(TAG, "Server prompt template unavailable, using the in-app prompt", failure)
        templateSkippedUntil = SystemClock.elapsedRealtime() + TEMPLATE_RETRY_DELAY_MS
        return converseInline(prompt, toolbox, context)
    }

    private suspend fun converseInline(prompt: String, toolbox: ScriptToolbox, context: AiRequestContext): AiRunInfo {
        val chat = inlineModel(context.allowQuestions).startChat(context.history.toHistory())
        return converse(prompt, toolbox, context, viaServerTemplate = false, chat::sendMessage)
    }

    private suspend fun converse(
        prompt: String,
        toolbox: ScriptToolbox,
        context: AiRequestContext,
        viaServerTemplate: Boolean,
        rawSend: suspend (Content) -> GenerateContentResponse,
    ): AiRunInfo {
        val send: suspend (Content) -> GenerateContentResponse = { message -> retryOnOverload { rawSend(message) } }
        var response = send(content("user") { text(AiPrompts.userTurn(prompt, toolbox.script)) })
        val runInfo = response.toRunInfo(onDeviceModelManager, aiSettings.current().cloudModel, viaServerTemplate)
        repeat(MAX_ROUNDS) {
            val calls = response.functionCalls
            if (calls.isEmpty()) {
                // A model that answers in prose instead of calling a tool is talking to the user.
                val text = response.text?.trim().orEmpty()
                if (context.allowQuestions && toolbox.appliedCalls == 0 && text.isNotEmpty()) {
                    toolbox.recordQuestion(AiQuestion(text))
                }
                return runInfo
            }
            val (askCalls, editCalls) = calls.partition { it.name == ToolNames.ASK_USER }
            val results = editCalls.map { call ->
                val result = toolbox.execute(ToolCall(call.name, JsonObject(call.args)))
                result.exceptionOrNull()?.let { Log.w(TAG, "Tool call ${call.name} ${call.args} failed: ${it.message}") }
                call.name to result
            }
            if (context.allowQuestions) {
                askCalls.firstNotNullOfOrNull { it.toQuestion() }?.let { question ->
                    // Asking ends the turn: no function response is sent, the answer is the next user message.
                    toolbox.recordQuestion(question)
                    return runInfo
                }
            }
            // Nothing to answer when only unsupported calls came in; otherwise every result goes back to the model, which
            // may continue with more calls (for example, add the messages after it set the participants).
            if (results.isEmpty()) return runInfo
            response = send(
                content(role = "user") {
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

    private fun FunctionCallPart.toQuestion(): AiQuestion? {
        val text = args["question"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
        if (text.isEmpty()) return null
        val options = (args["options"] as? JsonArray).orEmpty().mapNotNull { it.jsonPrimitive.contentOrNull?.trim() }
            .filter { it.isNotEmpty() }.take(MAX_OPTIONS)
        return AiQuestion(text, options)
    }

    private fun JsonArray?.orEmpty(): JsonArray = this ?: JsonArray(emptyList())

    private companion object {
        const val TAG = "CloudToolBackend"
        const val MAX_ROUNDS = 6
        const val MAX_OPTIONS = 4
        const val TEMPLATE_TIMEOUT_MS = 45_000L
        const val TEMPLATE_RETRY_DELAY_MS = 10 * 60 * 1000L
    }
}
