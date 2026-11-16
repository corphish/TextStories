package com.avinabadalal.textstories.data.ai

import android.util.Log
import com.avinabadalal.textstories.domain.ai.AiRequestContext
import com.avinabadalal.textstories.domain.ai.AiRunInfo
import com.avinabadalal.textstories.domain.ai.AiRuntime
import com.avinabadalal.textstories.domain.ai.ScriptAiBackend
import com.avinabadalal.textstories.domain.ai.ScriptToolbox
import com.avinabadalal.textstories.domain.ai.ToolNames
import com.google.firebase.ai.InferenceMode
import com.google.firebase.ai.type.PublicPreviewAPI
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement

/**
 * On-device model that edits the script. The on-device model cannot call functions, so it is told to answer with
 * JSON that lists the tool calls (see [AiPrompts.ON_DEVICE_INSTRUCTION]), which are then run like function calls. It
 * can also ask the user a question with an `ask_user` call.
 *
 * A small model is not fully reliable, so an attempt is limited in time, a bad answer (empty, not JSON, or calls that
 * do not apply) gets one retry with a stricter reminder, and the calls are checked on a scratch copy of the script
 * first so that a failed attempt leaves nothing behind. If that still fails, the attempt fails so that another
 * backend can redo the request.
 */
@OptIn(PublicPreviewAPI::class)
@Singleton
class OnDeviceEditBackend @Inject constructor(
    aiModels: AiModels,
    private val aiSettings: AiSettings,
    private val onDeviceModelManager: OnDeviceModelManager,
) : ScriptAiBackend {

    private val model by lazy {
        aiModels.plain(AiPrompts.ON_DEVICE_INSTRUCTION, InferenceMode.ONLY_ON_DEVICE, aiSettings.onDeviceEditOption())
    }

    override val plannedRun = AiRunInfo(AiRuntime.ON_DEVICE, OnDeviceModelManager.DEFAULT_MODEL_NAME)

    override suspend fun isAvailable(): Boolean = onDeviceModelManager.isAvailable(aiSettings.onDeviceEditOption())

    override suspend fun run(prompt: String, toolbox: ScriptToolbox, context: AiRequestContext): AiRunInfo {
        val input = AiPrompts.compactUserTurn(prompt, toolbox.script, context.history)
        var lastFailure: Exception? = null
        repeat(MAX_ATTEMPTS) { attempt ->
            try {
                applyAnswer(ask(if (attempt == 0) input else input + RETRY_REMINDER, attempt), toolbox, context)
                return AiRunInfo(AiRuntime.ON_DEVICE, onDeviceModelManager.modelName(aiSettings.onDeviceEditOption()))
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (failure: Exception) {
                // A policy block will not change on a retry; anything else may.
                if (failure.isOnDevicePolicyBlock()) throw failure
                Log.w(TAG, "On-device attempt ${attempt + 1} failed: ${failure.message}")
                lastFailure = failure
            }
        }
        throw checkNotNull(lastFailure)
    }

    /** Asks the model, giving up after [ATTEMPT_TIMEOUT_MS]. */
    private suspend fun ask(input: String, attempt: Int): String {
        val response = try {
            withTimeout(ATTEMPT_TIMEOUT_MS) { model.generateContent(input) }
        } catch (timeout: TimeoutCancellationException) {
            throw IllegalStateException("The on-device model took too long", timeout)
        }
        val answer = response.text.orEmpty()
        Log.i(TAG, "On-device answer, attempt ${attempt + 1}, ${input.length} char input, ${answer.length} chars: ${answer.take(MAX_LOGGED_CHARS)}")
        check(answer.isNotBlank()) { "The on-device model returned no answer" }
        return answer
    }

    /** Runs the calls in [answer] on [toolbox], or records the question the model asked. */
    private fun applyAnswer(answer: String, toolbox: ScriptToolbox, context: AiRequestContext) {
        val calls = ToolSpecs.parseCalls(parseJson(answer))
        val (asks, edits) = calls.partition { it.name == ToolNames.ASK_USER }
        // Try the edits on a scratch copy first: a failure part-way must not leave half of them applied.
        val scratch = ScriptToolbox(toolbox.script)
        edits.forEach { scratch.execute(it).getOrThrow() }
        edits.forEach { toolbox.execute(it).getOrThrow() }
        if (context.allowQuestions) asks.firstNotNullOfOrNull { ToolSpecs.parseQuestion(it.args) }?.let(toolbox::recordQuestion)
        check(edits.isNotEmpty() || toolbox.question != null) { "The on-device model's answer held no usable change" }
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
        const val MAX_ATTEMPTS = 2
        const val ATTEMPT_TIMEOUT_MS = 30_000L
        const val MAX_LOGGED_CHARS = 1_500
        val lenientJson = Json { isLenient = true }
        const val RETRY_REMINDER = "\n\nYour last answer could not be used. Answer again with ONLY the JSON object {\"calls\": [...]} and nothing else."
    }
}
