package com.avinabadalal.textstories.ui.shared

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.avinabadalal.textstories.di.IoDispatcher
import com.avinabadalal.textstories.domain.script.Script
import com.avinabadalal.textstories.domain.script.ScriptCodec
import com.avinabadalal.textstories.domain.script.ScriptRepository
import com.avinabadalal.textstories.domain.script.ScriptValidator
import com.avinabadalal.textstories.domain.script.SharedScriptRepository
import com.avinabadalal.textstories.domain.script.UnsupportedSchemaVersionException
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.UUID
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** What the shared-script screen shows. */
sealed interface SharedScriptUiState {
    data object Loading : SharedScriptUiState

    data class Loaded(val script: Script, val isSaved: Boolean = false) : SharedScriptUiState

    /** The script was made with a newer app version. */
    data object NeedsUpdate : SharedScriptUiState

    /** The script could not be loaded; [message] says why. */
    data class Failed(val message: String) : SharedScriptUiState
}

/** Loads a script received from someone else, either from a file or from the public node. */
@HiltViewModel
class SharedScriptViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val sharedScriptRepository: SharedScriptRepository,
    private val scriptRepository: ScriptRepository,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) : ViewModel() {

    private val mutableState = MutableStateFlow<SharedScriptUiState>(SharedScriptUiState.Loading)
    val uiState: StateFlow<SharedScriptUiState> = mutableState.asStateFlow()

    private var started = false

    /** Loads the script from [shareId] or [fileUri]; only the first call has an effect. */
    fun load(shareId: String?, fileUri: String?) {
        if (started) return
        started = true
        viewModelScope.launch {
            mutableState.value = try {
                val script = when {
                    shareId != null -> sharedScriptRepository.fetch(shareId)
                    fileUri != null -> readFile(fileUri)
                    else -> null
                }
                when {
                    script == null -> SharedScriptUiState.Failed("The script was not found")
                    ScriptValidator.validate(script).isNotEmpty() -> SharedScriptUiState.Failed("The script is not valid")
                    else -> SharedScriptUiState.Loaded(script)
                }
            } catch (_: UnsupportedSchemaVersionException) {
                SharedScriptUiState.NeedsUpdate
            } catch (failure: Exception) {
                SharedScriptUiState.Failed(failure.message ?: failure.toString())
            }
        }
    }

    /** Saves a copy of the loaded script to the user's own scripts. */
    fun saveCopy() {
        val loaded = mutableState.value as? SharedScriptUiState.Loaded ?: return
        viewModelScope.launch {
            scriptRepository.saveScript(loaded.script.copy(id = UUID.randomUUID().toString()))
            mutableState.value = loaded.copy(isSaved = true)
        }
    }

    private suspend fun readFile(uri: String): Script = withContext(ioDispatcher) {
        val bytes = context.contentResolver.openInputStream(Uri.parse(uri))?.use { it.readNBytes(MAX_FILE_BYTES + 1) }
            ?: error("The file could not be opened")
        check(bytes.size <= MAX_FILE_BYTES) { "The file is too large" }
        ScriptCodec.decode(bytes.decodeToString())
    }

    private companion object {
        const val MAX_FILE_BYTES = 2 * 1024 * 1024
    }
}
