package com.avinabadalal.textstories.ui.scripts

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.avinabadalal.textstories.domain.script.Script
import com.avinabadalal.textstories.domain.script.ScriptRepository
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
) : ViewModel() {

    /** The user's scripts, most recently modified first. */
    val scripts: StateFlow<List<Script>> = scriptRepository.observeScripts()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Creates a new script named [name]. */
    fun createScript(name: String) {
        viewModelScope.launch { scriptRepository.createScript(name) }
    }

    /** Deletes the script with [scriptId]. */
    fun deleteScript(scriptId: String) {
        viewModelScope.launch { scriptRepository.deleteScript(scriptId) }
    }
}
