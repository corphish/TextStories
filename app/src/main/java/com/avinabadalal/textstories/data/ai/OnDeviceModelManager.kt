package com.avinabadalal.textstories.data.ai

import android.util.Log
import com.google.firebase.ai.DownloadStatus
import com.google.firebase.ai.InferenceMode
import com.google.firebase.ai.OnDeviceExtension
import com.google.firebase.ai.OnDeviceModelStatus
import com.google.firebase.ai.type.PublicPreviewAPI
import com.google.firebase.ai.type.Schema
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.cancellation.CancellationException

/** Checks for, and downloads, the on-device Gemini Nano model so it is ready before the user needs it. */
@OptIn(PublicPreviewAPI::class)
@Singleton
class OnDeviceModelManager @Inject constructor(
    aiModels: AiModels,
) {
    private val extension: OnDeviceExtension? by lazy {
        aiModels.structured("Status check", Schema.string(), InferenceMode.PREFER_ON_DEVICE).onDeviceExtension
    }

    /** Returns true if the on-device model can be used right now. */
    suspend fun isAvailable(): Boolean = try {
        extension?.checkStatus() == OnDeviceModelStatus.AVAILABLE
    } catch (cancellation: CancellationException) {
        throw cancellation
    } catch (failure: Exception) {
        Log.w(TAG, "Could not check the on-device model", failure)
        false
    }

    /** Returns the current state of the on-device model, or [OnDeviceModelStatus.UNAVAILABLE] if it cannot be determined. */
    suspend fun status(): OnDeviceModelStatus = try {
        extension?.checkStatus() ?: OnDeviceModelStatus.UNAVAILABLE
    } catch (cancellation: CancellationException) {
        throw cancellation
    } catch (failure: Exception) {
        Log.w(TAG, "Could not check the on-device model", failure)
        OnDeviceModelStatus.UNAVAILABLE
    }

    /** Returns the name of the on-device model, or [DEFAULT_MODEL_NAME] if it is unknown. */
    suspend fun modelName(): String = try {
        extension?.getModelName()?.takeIf { it.isNotBlank() } ?: DEFAULT_MODEL_NAME
    } catch (cancellation: CancellationException) {
        throw cancellation
    } catch (failure: Exception) {
        DEFAULT_MODEL_NAME
    }

    /** Starts downloading the on-device model if the device supports it and it is not downloaded yet. */
    suspend fun downloadIfNeeded() {
        try {
            val extension = extension ?: return
            if (extension.checkStatus() == OnDeviceModelStatus.DOWNLOADABLE) {
                extension.download().collect { status ->
                    if (status is DownloadStatus.DownloadFailed) Log.w(TAG, "On-device model download failed: $status")
                }
            }
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (failure: Exception) {
            Log.w(TAG, "Could not download the on-device model", failure)
        }
    }

    companion object {
        private const val TAG = "OnDeviceModelManager"

        /** Name shown when the device does not report its on-device model's name. */
        const val DEFAULT_MODEL_NAME = "Gemini Nano"
    }
}
