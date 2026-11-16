package com.avinabadalal.textstories.domain.ai

/** The outcome of checking a piece of text. */
sealed interface ModerationVerdict {
    /** The text is acceptable for the app. */
    data object Safe : ModerationVerdict

    /** The text must be rejected; [reason] says why. */
    data class Unsafe(val reason: String) : ModerationVerdict
}

/** Decides whether text is safe for the app. Only safe content is allowed. */
interface ContentModerator {

    /**
     * Checks [text], such as a user prompt or generated story text.
     *
     * @throws Exception if the check could not be made; callers must then treat the text as not allowed.
     */
    suspend fun moderate(text: String): ModerationVerdict
}
