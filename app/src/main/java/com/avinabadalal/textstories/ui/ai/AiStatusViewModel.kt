package com.avinabadalal.textstories.ui.ai

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.avinabadalal.textstories.domain.ai.AiStatus
import com.avinabadalal.textstories.domain.ai.AiStatusProvider
import com.avinabadalal.textstories.domain.ai.OnDeviceStatus
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Drives the AI status screen. */
@HiltViewModel
class AiStatusViewModel @Inject constructor(
    private val aiStatusProvider: AiStatusProvider,
) : ViewModel() {

    private val mutableStatus = MutableStateFlow<AiStatus?>(null)

    /** The current AI status, or null until it is loaded. */
    val status: StateFlow<AiStatus?> = mutableStatus.asStateFlow()

    init {
        refresh()
    }

    /** Reloads the status. */
    fun refresh() {
        viewModelScope.launch { mutableStatus.value = aiStatusProvider.status() }
    }

    /** Downloads the on-device model and keeps the status up to date while it downloads. */
    fun download() {
        viewModelScope.launch {
            launch { aiStatusProvider.downloadOnDeviceModel() }
            repeat(POLL_LIMIT) {
                delay(POLL_INTERVAL_MS)
                val latest = aiStatusProvider.status()
                mutableStatus.value = latest
                if (latest.onDevice != OnDeviceStatus.DOWNLOADING && latest.onDevice != OnDeviceStatus.DOWNLOADABLE) return@launch
            }
        }
    }

    private companion object {
        const val POLL_INTERVAL_MS = 2_000L
        const val POLL_LIMIT = 150
    }
}
