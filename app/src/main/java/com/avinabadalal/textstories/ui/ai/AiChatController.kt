package com.avinabadalal.textstories.ui.ai

import android.util.Log
import com.avinabadalal.textstories.domain.ai.AiChatKind
import com.avinabadalal.textstories.domain.ai.AiChatMessage
import com.avinabadalal.textstories.domain.ai.AiOutcome
import com.avinabadalal.textstories.domain.ai.AiRequestContext
import com.avinabadalal.textstories.domain.ai.AiScriptAssistant
import com.avinabadalal.textstories.domain.ai.AiStep
import com.avinabadalal.textstories.domain.ai.summarizeChanges
import com.avinabadalal.textstories.domain.ai.withStep
import com.avinabadalal.textstories.domain.script.Script
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * What an AI chat shows.
 *
 * @property messages the conversation so far, oldest first.
 * @property steps the stages of the request that is running or ran last.
 * @property isWorking true while a request runs.
 */
data class AiChatState(
    val messages: List<AiChatMessage> = emptyList(),
    val steps: List<AiStep> = emptyList(),
    val isWorking: Boolean = false,
)

/**
 * The conversation with the AI, shared by the editor and the script list's "Generate with AI".
 *
 * The earlier messages that are in context are replayed to the model on every turn together with the current
 * script, so the controller never keeps a live model chat that could go stale. Rejected and failed exchanges are
 * shown to the user but not replayed.
 *
 * @param scope the scope requests run in, usually the owning view model's.
 * @param saver stores a message once it is shown, so the conversation survives the screen; null to keep it in memory.
 */
class AiChatController(
    private val assistant: AiScriptAssistant,
    private val scope: CoroutineScope,
    private val saver: (suspend (AiChatMessage) -> Unit)? = null,
) {
    private val mutableState = MutableStateFlow(AiChatState())
    val state: StateFlow<AiChatState> = mutableState.asStateFlow()

    private var nextMessageId = 0L

    /**
     * Sends [prompt] as the next message.
     *
     * @param currentScript returns the script the AI works on; called at the start and again at the end to detect
     *   that the script was changed in the meantime, in which case the result is dropped.
     * @param applyScript applies a script the AI produced, immediately.
     * @param onOutcome called after the reply is shown and the result is applied, with the outcome.
     */
    fun send(
        prompt: String,
        currentScript: () -> Script,
        applyScript: (Script) -> Unit,
        onOutcome: (AiOutcome) -> Unit = {},
    ) {
        val request = prompt.trim()
        if (request.isEmpty() || mutableState.value.isWorking) return
        val before = currentScript()
        val userMessage = AiChatMessage(nextMessageId++, isUser = true, text = request)
        val turns = mutableState.value.messages.filter { it.inContext }.takeLast(MAX_CONTEXT_MESSAGES).map { it.toTurn() }
        mutableState.update { it.copy(isWorking = true, steps = emptyList(), messages = it.messages + userMessage) }
        scope.launch {
            save(userMessage)
            val outcome = assistant.applyPrompt(request, before, AiRequestContext(turns, allowQuestions = true)) { step ->
                mutableState.update { it.copy(steps = it.steps.withStep(step)) }
            }
            val isStale = currentScript() != before
            val reply = when {
                outcome is AiOutcome.Rejected ->
                    AiChatMessage(nextMessageId++, false, "Not allowed: ${outcome.reason}", AiChatKind.ERROR, run = outcome.run, inContext = false)
                outcome is AiOutcome.Failed ->
                    AiChatMessage(nextMessageId++, false, outcome.message, AiChatKind.ERROR, run = outcome.run, inContext = false)
                isStale -> AiChatMessage(
                    nextMessageId++, false, "The script changed while the AI was working, so its result was dropped.",
                    AiChatKind.ERROR, inContext = false,
                )
                outcome is AiOutcome.Edited -> {
                    applyScript(outcome.script)
                    AiChatMessage(
                        nextMessageId++, false, summarizeChanges(before, outcome.script),
                        AiChatKind.CHANGES, details = outcome.summaries, run = outcome.run,
                    )
                }
                outcome is AiOutcome.Question -> {
                    outcome.script?.let(applyScript)
                    AiChatMessage(
                        nextMessageId++, false, outcome.question.text, AiChatKind.QUESTION,
                        options = outcome.question.options, details = outcome.summaries,
                        note = outcome.script?.let { summarizeChanges(before, it) }, run = outcome.run,
                    )
                }
                else -> error("Unhandled outcome $outcome")
            }
            mutableState.update { state ->
                // A rejected, failed or dropped request is not replayed to the model either.
                val messages = if (reply.inContext) state.messages else state.messages.map { if (it.id == userMessage.id) it.copy(inContext = false) else it }
                state.copy(isWorking = false, messages = messages + reply)
            }
            if (!reply.inContext) save(userMessage.copy(inContext = false))
            save(reply)
            if (!isStale) onOutcome(outcome)
        }
    }

    /** Shows a conversation that was stored earlier, and continues numbering after it. */
    fun restore(messages: List<AiChatMessage>) {
        nextMessageId = (messages.maxOfOrNull { it.id } ?: -1L) + 1
        mutableState.value = AiChatState(messages = messages)
    }

    /** Clears the conversation, for example after a script was generated from it. Stored copies are not touched. */
    fun reset() {
        nextMessageId = 0L
        mutableState.value = AiChatState()
    }

    /** Stores [message]; a storage failure is logged and never interrupts the conversation. */
    private suspend fun save(message: AiChatMessage) {
        val save = saver ?: return
        try {
            save(message)
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (failure: Exception) {
            Log.w(TAG, "Could not store an AI chat message", failure)
        }
    }

    private companion object {
        const val TAG = "AiChatController"

        /** Most earlier chat messages replayed to the model, so the prompt stays small. */
        const val MAX_CONTEXT_MESSAGES = 12
    }
}
