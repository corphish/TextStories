package com.avinabadalal.textstories.ui.editor

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.avinabadalal.textstories.domain.ai.AiOutcome
import com.avinabadalal.textstories.domain.ai.AiScriptAssistant
import com.avinabadalal.textstories.domain.ai.AiStep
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
 * @property aiMessage the outcome of the last AI request to show once, or null.
 * @property aiSteps the stages of the latest AI request, empty if none or hidden.
 */
data class EditorUiState(
    val history: ScriptHistory? = null,
    val notFound: Boolean = false,
    val isAiWorking: Boolean = false,
    val aiMessage: String? = null,
    val aiSteps: List<AiStep> = emptyList(),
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

    private companion object {
        const val TAG = "EditorViewModel"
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
     * Asks the AI to change the script according to [prompt]. A successful change is applied immediately as one
     * undoable step and [onEdited] is called; rejections and failures are reported through [EditorUiState.aiMessage].
     */
    fun sendPrompt(prompt: String, onEdited: () -> Unit) {
        val history = mutableState.value.history ?: return
        if (mutableState.value.isAiWorking) return
        mutableState.update { it.copy(isAiWorking = true, aiMessage = null, aiSteps = emptyList()) }
        viewModelScope.launch {
            val message = when (val outcome = aiScriptAssistant.applyPrompt(prompt, history.present) { step ->
                mutableState.update { it.copy(aiSteps = it.aiSteps.withStep(step)) }
            }) {
                is AiOutcome.Edited -> {
                    // The user may have edited while the AI worked; the AI result then replaces those edits only
                    // if the script did not change meanwhile.
                    if (mutableState.value.history?.present != history.present) {
                        "The script changed while the AI was working, so its result was dropped."
                    } else {
                        edit { Result.success(outcome.script) }
                        onEdited()
                        if (outcome.usedOnDevice) "Done on this device" else "Done"
                    }
                }
                is AiOutcome.Rejected -> "Not allowed: ${outcome.reason}"
                is AiOutcome.Failed -> outcome.message
            }
            mutableState.update { it.copy(isAiWorking = false, aiMessage = message) }
        }
    }

    /** Hides the AI activity of the latest request. */
    fun hideAiSteps() {
        mutableState.update { it.copy(aiSteps = emptyList()) }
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
