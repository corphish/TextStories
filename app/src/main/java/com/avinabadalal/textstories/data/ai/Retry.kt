package com.avinabadalal.textstories.data.ai

import android.util.Log
import com.google.firebase.ai.type.ServerException
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.delay

private const val TAG = "AiRetry"
private val retryDelaysMs = listOf(1_500L, 4_000L)
private val temporaryMarkers = listOf("high demand", "overloaded", "unavailable", "try again later", "deadline")

/** True if the server rejected the request only because it is busy right now. */
internal fun Throwable.isTemporaryServerError(): Boolean =
    this is ServerException && temporaryMarkers.any { marker -> message?.contains(marker, ignoreCase = true) == true }

/** Runs [block], and repeats it a couple of times after a short pause if the server says it is busy. */
internal suspend fun <T> retryOnOverload(block: suspend () -> T): T {
    for (delayMs in retryDelaysMs) {
        try {
            return block()
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (failure: Exception) {
            if (!failure.isTemporaryServerError()) throw failure
            Log.w(TAG, "The model is busy, retrying in $delayMs ms: ${failure.message}")
            delay(delayMs)
        }
    }
    return block()
}
