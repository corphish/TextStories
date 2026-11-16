package com.avinabadalal.textstories.ui.scripts

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.avinabadalal.textstories.domain.ai.AiOutcome
import com.avinabadalal.textstories.domain.ai.AiConversationRepository
import com.avinabadalal.textstories.domain.ai.AiScriptAssistant
import com.avinabadalal.textstories.domain.script.Script
import com.avinabadalal.textstories.domain.script.ScriptRepository
import com.avinabadalal.textstories.ui.ai.AiChatController
import com.avinabadalal.textstories.ui.ai.AiChatState
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Drives the list of the user's scripts. */
@HiltViewModel
class ScriptListViewModel @Inject constructor(
    private val scriptRepository: ScriptRepository,
    private val aiScriptAssistant: AiScriptAssistant,
    private val conversations: AiConversationRepository,
) : ViewModel() {

    /** The user's scripts, most recently modified first. */
    val scripts: StateFlow<List<Script>> = scriptRepository.observeScripts()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** The new script the generate chat is working on; it is stored only once the AI has written something. */
    private var draft: Script? = null

    private val generateChat = AiChatController(aiScriptAssistant, viewModelScope)

    /** The conversation of "Generate with AI". It is kept in memory until a script was generated from it. */
    val generateChatState: StateFlow<AiChatState> = generateChat.state

    /**
     * Sends [prompt] as the next message of the "Generate with AI" conversation. The AI works on a new empty script;
     * it may ask questions first, and the answers continue the same draft. Once it has written the script, the
     * script is stored, the conversation is cleared and [onGenerated] is called with the script's id.
     */
    fun sendGeneratePrompt(prompt: String, onGenerated: (String) -> Unit) {
        viewModelScope.launch {
            val current = draft ?: scriptRepository.newScript(NEW_STORY_NAME).also { draft = it }
            generateChat.send(
                prompt,
                currentScript = { draft ?: current },
                applyScript = { draft = it },
                onOutcome = { outcome ->
                    if (outcome is AiOutcome.Edited) {
                        viewModelScope.launch {
                            val stored = scriptRepository.saveScript(outcome.script)
                            // The conversation that created the script becomes the start of the script's own conversation.
                            conversations.replace(stored.id, generateChat.state.value.messages)
                            draft = null
                            generateChat.reset()
                            onGenerated(stored.id)
                        }
                    }
                },
            )
        }
    }

    /** Throws away the "Generate with AI" conversation and its draft, to start a new story from scratch. */
    fun clearGenerateChat() {
        draft = null
        generateChat.reset()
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
