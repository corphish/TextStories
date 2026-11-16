package com.avinabadalal.textstories.domain.ai

import com.avinabadalal.textstories.domain.script.Script

/** The result of asking the assistant to change a script. */
sealed interface AiOutcome {
    /**
     * The request was carried out.
     *
     * @property script the changed script.
     * @property usedOnDevice true if the on-device model did the work, false if the cloud model did.
     * @property summaries one plain-words line per tool call that changed the script.
     * @property run the model that answered.
     */
    data class Edited(
        val script: Script,
        val usedOnDevice: Boolean,
        val summaries: List<String> = emptyList(),
        val run: AiRunInfo? = null,
    ) : AiOutcome

    /**
     * The model needs an answer from the user before it can go on.
     *
     * @property question what to ask the user.
     * @property script changes the model already made before asking, or null if it made none.
     * @property summaries plain-words list of those changes.
     * @property run the model that answered.
     */
    data class Question(
        val question: AiQuestion,
        val script: Script?,
        val usedOnDevice: Boolean,
        val summaries: List<String> = emptyList(),
        val run: AiRunInfo? = null,
    ) : AiOutcome

    /** The request or the generated content is not allowed, so nothing was changed. */
    data class Rejected(val reason: String, val run: AiRunInfo? = null) : AiOutcome

    /** The request could not be carried out; [message] says why. */
    data class Failed(val message: String, val run: AiRunInfo? = null) : AiOutcome
}

/**
 * Generates and edits scripts from user prompts: prompt -> moderation -> model -> script changes ->
 * moderation of the result. Changes are returned, not stored, so that the caller can apply them as one undoable step.
 */
interface AiScriptAssistant {

    /**
     * Changes [script] according to the user's [prompt], reporting each stage through [onProgress] as it happens.
     * [context] carries the earlier conversation and whether the model may ask a question back.
     */
    suspend fun applyPrompt(
        prompt: String,
        script: Script,
        context: AiRequestContext = AiRequestContext(),
        onProgress: (AiStep) -> Unit = {},
    ): AiOutcome
}
