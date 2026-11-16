package com.avinabadalal.textstories.ui.editor

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.avinabadalal.textstories.domain.ai.AiOutcome
import com.avinabadalal.textstories.domain.ai.AiRequestContext
import com.avinabadalal.textstories.domain.ai.AiScriptAssistant
import com.avinabadalal.textstories.domain.ai.AiStep
import com.avinabadalal.textstories.domain.ai.summarizeChanges
import com.avinabadalal.textstories.domain.ai.withStep
import com.avinabadalal.textstories.domain.script.Scene
import com.avinabadalal.textstories.domain.script.Script
import com.avinabadalal.textstories.domain.script.ScriptEditor
import com.avinabadalal.textstories.domain.script.ScriptHistory
import com.avinabadalal.textstories.domain.script.ScriptPropertyChanges
import com.avinabadalal.textstories.domain.script.ScriptRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * What the editor shows.
 *
 * @property history the script with its undo/redo history; null until the script is loaded.
 * @property notFound true if the script does not exist.
 * @property isAiWorking true while an AI request runs.
 * @property aiMessage a message to show once, such as a failed save, or null.
 * @property aiSteps the stages of the AI request that is running or ran last.
 * @property chat the conversation with the AI for this editing session, oldest first. It is kept in memory only.
 */
data class EditorUiState(
    val history: ScriptHistory? = null,
    val notFound: Boolean = false,
    val isAiWorking: Boolean = false,
    val aiMessage: String? = null,
    val aiSteps: List<AiStep> = emptyList(),
    val chat: List<AiChatMessage> = emptyList(),
)

/** Edits one script. Every change is saved immediately and recorded for undo/redo. */
@HiltViewModel
class EditorViewModel @Inject constructor(
    private val scriptRepository: ScriptRepository,
    private val aiScriptAssistant: AiScriptAssistant,
) : ViewModel() {

    private val mutableState = MutableStateFlow(EditorUiState())
    val uiState: StateFlow<EditorUiState> = mutableState.asStateFlow()

    private var loadedScriptId: String? = null

    private var nextMessageId = 0L

    private companion object {
        const val TAG = "EditorViewModel"

        /** Most earlier chat messages replayed to the model, so the prompt stays small. */
        const val MAX_CONTEXT_MESSAGES = 12
    }

    /** Loads the script with [scriptId] once; later calls with the same id do nothing. */
    fun load(scriptId: String) {
        if (loadedScriptId == scriptId) return
        loadedScriptId = scriptId
        viewModelScope.launch {
            val script = scriptRepository.observeScript(scriptId).first()
            mutableState.value = if (script == null) EditorUiState(notFound = true) else EditorUiState(ScriptHistory(script))
        }
    }

    /** Applies [changes] to the script properties; returns an error message, or null on success. */
    fun updateProperties(changes: ScriptPropertyChanges): String? = edit { ScriptEditor.updateProperties(it, changes) }

    /** Appends [scene] to the end of the script; returns an error message, or null on success. */
    fun addScene(scene: Scene): String? = edit { ScriptEditor.addScene(it, scene) }

    /** Replaces the scene with the same id as [scene]; returns an error message, or null on success. */
    fun updateScene(scene: Scene): String? = edit { ScriptEditor.updateScene(it, scene) }

    /** Removes a scene and the scenes that target it; returns an error message, or null on success. */
    fun removeScene(sceneId: String): String? = edit { ScriptEditor.removeScene(it, sceneId) }

    /** Moves a scene to just after [afterSceneId], or to the start if null; returns an error message, or null. */
    fun moveScene(sceneId: String, afterSceneId: String?): String? = edit { ScriptEditor.moveScene(it, sceneId, afterSceneId) }

    /**
     * Replaces the script with the result of [change], as one undoable step.
     * Used by every editing path, including AI edits. Returns an error message, or null on success.
     */
    fun edit(change: (Script) -> Result<Script>): String? {
        val history = mutableState.value.history ?: return "Script is not loaded"
        val result = change(history.present)
        val edited = result.getOrElse { return it.message ?: it.toString() }
        commit(history.push(edited))
        return null
    }

    /**
     * Sends [prompt] to the AI as the next message of the conversation. The earlier messages that are in context
     * are replayed to the model together with the current script. A change is applied immediately as one undoable
     * step; a question from the model is shown with its suggested answers, and the answer is sent as the next prompt.
     */
    fun sendPrompt(prompt: String) {
        val history = mutableState.value.history ?: return
        val request = prompt.trim()
        if (request.isEmpty() || mutableState.value.isAiWorking) return
        val userMessage = AiChatMessage(nextMessageId++, isUser = true, text = request)
        val turns = mutableState.value.chat.filter { it.inContext }.takeLast(MAX_CONTEXT_MESSAGES).map { it.toTurn() }
        mutableState.update { it.copy(isAiWorking = true, aiSteps = emptyList(), chat = it.chat + userMessage) }
        viewModelScope.launch {
            val outcome = aiScriptAssistant.applyPrompt(request, history.present, AiRequestContext(turns, allowQuestions = true)) { step ->
                mutableState.update { it.copy(aiSteps = it.aiSteps.withStep(step)) }
            }
            // The user may have edited while the AI worked; its result is only applied if the script is unchanged.
            val isStale = mutableState.value.history?.present != history.present
            val reply = when {
                outcome is AiOutcome.Rejected -> AiChatMessage(nextMessageId++, false, "Not allowed: ${outcome.reason}", AiChatKind.ERROR, run = outcome.run, inContext = false)
                outcome is AiOutcome.Failed -> AiChatMessage(nextMessageId++, false, outcome.message, AiChatKind.ERROR, run = outcome.run, inContext = false)
                isStale -> AiChatMessage(
                    nextMessageId++, false, "The script changed while the AI was working, so its result was dropped.",
                    AiChatKind.ERROR, inContext = false,
                )
                outcome is AiOutcome.Edited -> {
                    edit { Result.success(outcome.script) }
                    AiChatMessage(
                        nextMessageId++, false, summarizeChanges(history.present, outcome.script),
                        AiChatKind.CHANGES, details = outcome.summaries, run = outcome.run,
                    )
                }
                outcome is AiOutcome.Question -> {
                    outcome.script?.let { changed -> edit { Result.success(changed) } }
                    AiChatMessage(
                        nextMessageId++, false, outcome.question.text, AiChatKind.QUESTION,
                        options = outcome.question.options, details = outcome.summaries,
                        note = outcome.script?.let { summarizeChanges(history.present, it) }, run = outcome.run,
                    )
                }
                else -> error("Unhandled outcome $outcome")
            }
            mutableState.update { state ->
                // A rejected or failed request is not replayed to the model either.
                val chat = if (reply.inContext) state.chat else state.chat.map { if (it.id == userMessage.id) it.copy(inContext = false) else it }
                state.copy(isAiWorking = false, chat = chat + reply)
            }
        }
    }

    /** Marks the current [EditorUiState.aiMessage] as shown. */
    fun aiMessageShown() {
        mutableState.update { it.copy(aiMessage = null) }
    }

    /** Steps back to the previous version of the script. */
    fun undo() {
        mutableState.value.history?.takeIf { it.canUndo }?.let { commit(it.undo()) }
    }

    /** Re-applies the change that was last undone. */
    fun redo() {
        mutableState.value.history?.takeIf { it.canRedo }?.let { commit(it.redo()) }
    }

    private fun commit(history: ScriptHistory) {
        mutableState.update { it.copy(history = history) }
        viewModelScope.launch {
            try {
                scriptRepository.saveScript(history.present)
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (failure: Exception) {
                Log.e(TAG, "Could not save the script", failure)
                mutableState.update { it.copy(aiMessage = "Could not save your changes") }
            }
        }
    }
}
