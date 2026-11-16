package com.avinabadalal.textstories.ui.player

import androidx.lifecycle.ViewModel
import com.avinabadalal.textstories.domain.script.Script
import com.avinabadalal.textstories.domain.script.ScriptRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow

/** Provides the script shown in the read-only player. */
@HiltViewModel
class PlayerViewModel @Inject constructor(
    private val scriptRepository: ScriptRepository,
) : ViewModel() {

    /** Emits the script with [scriptId], or null if it does not exist. */
    fun observeScript(scriptId: String): Flow<Script?> = scriptRepository.observeScript(scriptId)
}
