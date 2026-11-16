package com.avinabadalal.textstories.ui.export

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.avinabadalal.textstories.domain.script.Script
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** State of exporting a script as a video. */
sealed interface ExportState {
    data object Idle : ExportState

    /** The video is being rendered; [progress] goes from 0 to 1 and [videoSeconds] is the length of the video. */
    data class Running(val progress: Float, val videoSeconds: Int) : ExportState

    /** The video was saved and can be opened or shared through [uri]. */
    data class Done(val uri: Uri) : ExportState

    data class Failed(val message: String) : ExportState
}

/** Drives exporting a script as a video. */
@HiltViewModel
class ExportViewModel @Inject constructor(
    private val exporter: ChatVideoExporter,
) : ViewModel() {

    private val mutableState = MutableStateFlow<ExportState>(ExportState.Idle)
    val state: StateFlow<ExportState> = mutableState.asStateFlow()

    private var job: Job? = null

    /** Starts rendering [script]; does nothing if an export is already running. */
    fun start(script: Script) {
        if (job?.isActive == true) return
        val seconds = ((exporter.durationMs(script) + 999) / 1000).toInt()
        mutableState.value = ExportState.Running(0f, seconds)
        job = viewModelScope.launch {
            try {
                val uri = exporter.export(script) { progress -> mutableState.value = ExportState.Running(progress, seconds) }
                mutableState.value = ExportState.Done(uri)
            } catch (cancellation: CancellationException) {
                mutableState.value = ExportState.Idle
                throw cancellation
            } catch (failure: Exception) {
                mutableState.value = ExportState.Failed(failure.message ?: failure.toString())
            }
        }
    }

    /** Stops a running export; the partial file is deleted. */
    fun cancel() {
        job?.cancel()
    }

    /** Back to idle, after the result was shown. */
    fun reset() {
        mutableState.value = ExportState.Idle
    }
}
