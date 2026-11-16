package com.avinabadalal.textstories.domain.ai

/** State of the on-device model. */
enum class OnDeviceStatus { UNAVAILABLE, DOWNLOADABLE, DOWNLOADING, AVAILABLE }

/**
 * What the app currently uses for AI.
 *
 * @property onDevice state of the on-device model.
 * @property onDeviceModel name of the on-device model used for safety checks.
 * @property onDeviceEdit state of the on-device model used for edits.
 * @property onDeviceEditModel name of the on-device model used for edits.
 * @property cloudModel cloud model that writes and edits scripts.
 * @property cloudLiteModel cloud model used for moderation and as the cloud side of hybrid calls.
 * @property templateId server prompt template of [cloudModel], used only when [useServerTemplate].
 * @property useServerTemplate whether the cloud model runs from the server prompt template instead of the in-app prompt.
 * @property shortEditMaxLength longest prompt, in characters, that counts as a short edit and tries on-device first.
 * @property isEnabled false if AI features are switched off remotely.
 */
data class AiStatus(
    val onDevice: OnDeviceStatus,
    val onDeviceModel: String,
    val onDeviceEdit: OnDeviceStatus,
    val onDeviceEditModel: String,
    val cloudModel: String,
    val cloudLiteModel: String,
    val templateId: String,
    val useServerTemplate: Boolean,
    val shortEditMaxLength: Int,
    val isEnabled: Boolean,
)

/** Reports the AI setup and manages the on-device model. */
interface AiStatusProvider {

    /** Returns the current [AiStatus]. */
    suspend fun status(): AiStatus

    /** Downloads the on-device model if the device supports it and it is not downloaded yet. */
    suspend fun downloadOnDeviceModel()
}
