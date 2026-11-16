package com.avinabadalal.textstories.domain.ai

/** A model that can change a script by calling the [ScriptToolbox] tools. */
interface ScriptAiBackend {

    /** The model this backend is expected to use, shown while the request is still running. */
    val plannedRun: AiRunInfo

    /** Returns true if this backend can be used right now. */
    suspend fun isAvailable(): Boolean

    /**
     * Carries out [prompt] by running tool calls on [toolbox]. If the model asks the user something instead, the
     * question is recorded with [ScriptToolbox.recordQuestion].
     *
     * @return the model that actually did the work.
     * @throws Exception if the model fails or its tool calls cannot be applied.
     */
    suspend fun run(prompt: String, toolbox: ScriptToolbox, context: AiRequestContext): AiRunInfo
}
