package com.avinabadalal.textstories.ui.scripts

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.avinabadalal.textstories.domain.ai.AiOutcome
import com.avinabadalal.textstories.domain.ai.AiScriptAssistant
import com.avinabadalal.textstories.domain.ai.AiStep
import com.avinabadalal.textstories.domain.ai.withStep
import com.avinabadalal.textstories.domain.script.Script
import com.avinabadalal.textstories.domain.script.ScriptRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** State of generating a new script with AI. [message] is the reason the last attempt did not produce a script; [steps] are its stages. */
data class GenerationUiState(
    val isWorking: Boolean = false,
    val message: String? = null,
    val steps: List<AiStep> = emptyList(),
)

/** Drives the list of the user's scripts. */
@HiltViewModel
class ScriptListViewModel @Inject constructor(
    private val scriptRepository: ScriptRepository,
    private val aiScriptAssistant: AiScriptAssistant,
) : ViewModel() {

    /** The user's scripts, most recently modified first. */
    val scripts: StateFlow<List<Script>> = scriptRepository.observeScripts()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val mutableGeneration = MutableStateFlow(GenerationUiState())
    val generation: StateFlow<GenerationUiState> = mutableGeneration.asStateFlow()

    /**
     * Generates a new script from [prompt] with AI, stores it and calls [onGenerated] with its id. If the prompt
     * or the result is not allowed, or generation fails, nothing is stored and the reason is in [generation].
     */
    fun generate(prompt: String, onGenerated: (String) -> Unit) {
        if (mutableGeneration.value.isWorking) return
        mutableGeneration.value = GenerationUiState(isWorking = true)
        viewModelScope.launch {
            val blank = scriptRepository.newScript(NEW_STORY_NAME)
            when (val outcome = aiScriptAssistant.applyPrompt(prompt, blank) { step ->
                mutableGeneration.update { it.copy(steps = it.steps.withStep(step)) }
            }) {
                is AiOutcome.Edited -> {
                    val stored = scriptRepository.saveScript(outcome.script)
                    mutableGeneration.value = GenerationUiState()
                    onGenerated(stored.id)
                }
                is AiOutcome.Question -> mutableGeneration.update {
                    it.copy(isWorking = false, message = "Add more detail to your idea: ${outcome.question.text}")
                }
                is AiOutcome.Rejected -> mutableGeneration.update { it.copy(isWorking = false, message = "Not allowed: ${outcome.reason}") }
                is AiOutcome.Failed -> mutableGeneration.update { it.copy(isWorking = false, message = outcome.message) }
            }
        }
    }

    /** Clears the message of the last generation attempt. */
    fun generationMessageShown() {
        mutableGeneration.update { it.copy(message = null) }
    }

    /** Creates a new script named [name]. */
    fun createScript(name: String) {
        viewModelScope.launch { scriptRepository.createScript(name) }
    }

    /** Deletes the script with [scriptId]. */
    fun deleteScript(scriptId: String) {
        viewModelScope.launch { scriptRepository.deleteScript(scriptId) }
    }

    private companion object {
        const val NEW_STORY_NAME = "New story"
    }
}
