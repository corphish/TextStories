package com.avinabadalal.textstories.ui.editor

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.avinabadalal.textstories.domain.script.Scene
import com.avinabadalal.textstories.domain.script.Script
import com.avinabadalal.textstories.domain.script.ScriptEditor
import com.avinabadalal.textstories.domain.script.ScriptHistory
import com.avinabadalal.textstories.domain.script.ScriptPropertyChanges
import com.avinabadalal.textstories.domain.script.ScriptRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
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
 */
data class EditorUiState(
    val history: ScriptHistory? = null,
    val notFound: Boolean = false,
)

/** Edits one script. Every change is saved immediately and recorded for undo/redo. */
@HiltViewModel
class EditorViewModel @Inject constructor(
    private val scriptRepository: ScriptRepository,
) : ViewModel() {

    private val mutableState = MutableStateFlow(EditorUiState())
    val uiState: StateFlow<EditorUiState> = mutableState.asStateFlow()

    private var loadedScriptId: String? = null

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
        viewModelScope.launch { scriptRepository.saveScript(history.present) }
    }
}
