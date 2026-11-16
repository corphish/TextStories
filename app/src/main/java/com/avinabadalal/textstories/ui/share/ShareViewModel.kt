package com.avinabadalal.textstories.ui.share

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.avinabadalal.textstories.domain.script.Script
import com.avinabadalal.textstories.domain.script.SharedScriptRepository
import com.avinabadalal.textstories.domain.script.shareLink
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** State of publishing a script. */
data class ShareUiState(val isPublishing: Boolean = false, val error: String? = null)

/** Publishes scripts so they can be shared by link. */
@HiltViewModel
class ShareViewModel @Inject constructor(
    private val sharedScriptRepository: SharedScriptRepository,
) : ViewModel() {

    private val mutableState = MutableStateFlow(ShareUiState())
    val uiState: StateFlow<ShareUiState> = mutableState.asStateFlow()

    /** Publishes [script] and calls [onPublished] with its deep link. */
    fun publish(script: Script, includeEmail: Boolean, onPublished: (String) -> Unit) {
        if (mutableState.value.isPublishing) return
        mutableState.value = ShareUiState(isPublishing = true)
        viewModelScope.launch {
            sharedScriptRepository.runCatching { publish(script, includeEmail) }
                .onSuccess {
                    mutableState.value = ShareUiState()
                    onPublished(shareLink(it))
                }
                .onFailure { mutableState.value = ShareUiState(error = it.message ?: it.toString()) }
        }
    }
}
