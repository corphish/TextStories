package com.avinabadalal.textstories.data.ai

/** Which Gemini models the app talks to through Firebase AI Logic. */
internal object AiConfig {

    /** Cloud model that generates and edits full scripts with function calling. */
    const val CLOUD_MODEL = "gemini-3.8-flash"

    /** Light cloud model used as the cloud fallback for moderation and short on-device-style edits. */
    const val CLOUD_LITE_MODEL = "gemini-3.5-flash-lite"
}
