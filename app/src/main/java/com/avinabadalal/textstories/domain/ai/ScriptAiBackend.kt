package com.avinabadalal.textstories.domain.ai

/** A model that can change a script by calling the [ScriptToolbox] tools. */
interface ScriptAiBackend {

    /** Returns true if this backend can be used right now. */
    suspend fun isAvailable(): Boolean

    /**
     * Carries out [prompt] by running tool calls on [toolbox].
     *
     * @throws Exception if the model fails or its tool calls cannot be applied.
     */
    suspend fun run(prompt: String, toolbox: ScriptToolbox)
}
