package com.avinabadalal.textstories.data.ai

/**
 * True if the on-device model refused the request because it did not pass its safety policy
 * ("Request doesn't pass certain policy check", error code 4). The cloud model may still handle such a request.
 */
internal fun Throwable.isOnDevicePolicyBlock(): Boolean = generateSequence(this) { it.cause }.any { error ->
    error.javaClass.name.contains("FirebaseAIOnDevice") && error.message?.contains("policy", ignoreCase = true) == true
}

/** A short message for the user instead of the raw SDK exception text. */
internal fun Throwable.toUserMessage(): String =
    if (isOnDevicePolicyBlock()) "The on-device model's safety policy blocked this request" else message ?: toString()
