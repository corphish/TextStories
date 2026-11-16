package com.avinabadalal.textstories.ui.editor

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.avinabadalal.textstories.domain.ai.AiScriptAssistant
import com.avinabadalal.textstories.domain.ai.AiConversationRepository
import com.avinabadalal.textstories.domain.script.Scene
import com.avinabadalal.textstories.domain.script.Script
import com.avinabadalal.textstories.domain.script.ScriptEditor
import com.avinabadalal.textstories.domain.script.ScriptHistory
import com.avinabadalal.textstories.domain.script.ScriptPropertyChanges
import com.avinabadalal.textstories.domain.script.ScriptRepository
import com.avinabadalal.textstories.ui.ai.AiChatController
import com.avinabadalal.textstories.ui.ai.AiChatState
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
 * @property aiMessage a message to show once, such as a failed save, or null.
 */
data class EditorUiState(
    val history: ScriptHistory? = null,
    val notFound: Boolean = false,
    val aiMessage: String? = null,
)

/** Edits one script. Every change is saved immediately and recorded for undo/redo. */
@HiltViewModel
class EditorViewModel @Inject constructor(
    private val scriptRepository: ScriptRepository,
    private val aiScriptAssistant: AiScriptAssistant,
    private val conversations: AiConversationRepository,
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
            if (script != null) aiChat.restore(conversations.load(scriptId))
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

    /** The conversation with the AI about this script; every message is stored on the device. */
    private val aiChat = AiChatController(aiScriptAssistant, viewModelScope) { message ->
        loadedScriptId?.let { conversations.save(it, message) }
    }
    val aiChatState: StateFlow<AiChatState> = aiChat.state

    /**
     * Sends [prompt] to the AI as the next message of the conversation. A change is applied immediately as one
     * undoable step; a question from the model is shown with its suggested answers, and the answer is sent as the
     * next prompt.
     */
    fun sendPrompt(prompt: String) {
        if (mutableState.value.history == null) return
        aiChat.send(
            prompt,
            currentScript = { checkNotNull(mutableState.value.history).present },
            applyScript = { script -> edit { Result.success(script) } },
        )
    }

    /** Deletes the stored conversation with the AI for this script, so the model starts without context. */
    fun clearAiChat() {
        val scriptId = loadedScriptId ?: return
        aiChat.reset()
        viewModelScope.launch { conversations.clear(scriptId) }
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
