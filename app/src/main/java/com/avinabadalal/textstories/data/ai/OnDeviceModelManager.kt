package com.avinabadalal.textstories.data.ai

import android.util.Log
import com.google.firebase.ai.ondevice.DownloadStatus
import com.google.firebase.ai.ondevice.FirebaseAIOnDevice
import com.google.firebase.ai.ondevice.OnDeviceModelStatus
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.flow.collect

/** Checks for, and downloads, the on-device Gemini Nano model so it is ready before the user needs it. */
@Singleton
class OnDeviceModelManager @Inject constructor() {

    /** Returns true if the on-device model can be used right now. */
    suspend fun isAvailable(): Boolean = try {
        FirebaseAIOnDevice.checkStatus() == OnDeviceModelStatus.AVAILABLE
    } catch (cancellation: CancellationException) {
        throw cancellation
    } catch (failure: Exception) {
        Log.w(TAG, "Could not check the on-device model", failure)
        false
    }

    /** Starts downloading the on-device model if the device supports it and it is not downloaded yet. */
    suspend fun downloadIfNeeded() {
        try {
            if (FirebaseAIOnDevice.checkStatus() == OnDeviceModelStatus.DOWNLOADABLE) {
                FirebaseAIOnDevice.download().collect { status ->
                    if (status is DownloadStatus.DownloadFailed) Log.w(TAG, "On-device model download failed: $status")
                }
            }
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (failure: Exception) {
            Log.w(TAG, "Could not download the on-device model", failure)
        }
    }

    private companion object {
        const val TAG = "OnDeviceModelManager"
    }
}
