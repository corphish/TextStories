package com.avinabadalal.textstories.data.ai

/** Which Gemini models the app talks to through Firebase AI Logic. */
internal object AiConfig {

    /** Cloud model that generates and edits full scripts with function calling. */
    const val CLOUD_MODEL = "gemini-3.8-flash"

    /**
     * Id of the server prompt template that holds the cloud model, its system instruction and its tool names
     * (see the README). While the template does not exist, the app falls back to the same prompt in the app.
     */
    const val CLOUD_TEMPLATE_ID = "textstories-script-edit"

    /** Light cloud model used as the cloud fallback for moderation and short on-device-style edits. */
    const val CLOUD_LITE_MODEL = "gemini-3.5-flash-lite"
}
