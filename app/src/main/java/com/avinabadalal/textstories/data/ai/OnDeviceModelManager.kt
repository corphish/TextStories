package com.avinabadalal.textstories.data.ai

import android.util.Log
import com.google.firebase.ai.DownloadStatus
import com.google.firebase.ai.InferenceMode
import com.google.firebase.ai.OnDeviceExtension
import com.google.firebase.ai.OnDeviceModelOption
import com.google.firebase.ai.OnDeviceModelStatus
import com.google.firebase.ai.type.PublicPreviewAPI
import com.google.firebase.ai.type.Schema
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.cancellation.CancellationException

/**
 * Checks for, and downloads, the on-device Gemini Nano models so they are ready before the user needs them.
 * Every function takes the model variant to work on; null means the SDK's default variant.
 */
@OptIn(PublicPreviewAPI::class)
@Singleton
class OnDeviceModelManager @Inject constructor(
    private val aiModels: AiModels,
) {
    private val extensions = ConcurrentHashMap<String, OnDeviceExtension>()

    private fun extension(option: OnDeviceModelOption?): OnDeviceExtension? {
        val key = option?.toString() ?: "default"
        extensions[key]?.let { return it }
        val created = aiModels.structured("Status check", Schema.string(), InferenceMode.PREFER_ON_DEVICE, option).onDeviceExtension
        return created?.also { extensions[key] = it }
    }

    /** Returns true if the on-device model [option] can be used right now. */
    suspend fun isAvailable(option: OnDeviceModelOption? = null): Boolean = status(option) == OnDeviceModelStatus.AVAILABLE

    /** Returns the current state of the on-device model [option], or [OnDeviceModelStatus.UNAVAILABLE] if it cannot be determined. */
    suspend fun status(option: OnDeviceModelOption? = null): OnDeviceModelStatus = try {
        extension(option)?.checkStatus() ?: OnDeviceModelStatus.UNAVAILABLE
    } catch (cancellation: CancellationException) {
        throw cancellation
    } catch (failure: Exception) {
        Log.w(TAG, "Could not check the on-device model", failure)
        OnDeviceModelStatus.UNAVAILABLE
    }

    /** Returns the name of the on-device model [option], or [DEFAULT_MODEL_NAME] if it is unknown. */
    suspend fun modelName(option: OnDeviceModelOption? = null): String = try {
        extension(option)?.getModelName()?.takeIf { it.isNotBlank() } ?: DEFAULT_MODEL_NAME
    } catch (cancellation: CancellationException) {
        throw cancellation
    } catch (failure: Exception) {
        DEFAULT_MODEL_NAME
    }

    /** Starts downloading the on-device model [option] if the device supports it and it is not downloaded yet. */
    suspend fun downloadIfNeeded(option: OnDeviceModelOption? = null) {
        try {
            val extension = extension(option) ?: return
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
