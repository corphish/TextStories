package com.avinabadalal.textstories.data.ai

import com.avinabadalal.textstories.domain.ai.AiStatus
import com.avinabadalal.textstories.domain.ai.AiStatusProvider
import com.avinabadalal.textstories.domain.ai.OnDeviceStatus
import com.google.firebase.ai.OnDeviceModelStatus
import com.google.firebase.ai.type.PublicPreviewAPI
import javax.inject.Inject
import javax.inject.Singleton

/** [AiStatusProvider] backed by the on-device model manager and Remote Config. */
@OptIn(PublicPreviewAPI::class)
@Singleton
class FirebaseAiStatusProvider @Inject constructor(
    private val onDeviceModelManager: OnDeviceModelManager,
    private val aiSettings: AiSettings,
) : AiStatusProvider {

    override suspend fun status(): AiStatus {
        val settings = aiSettings.current()
        return AiStatus(
            onDevice = when (onDeviceModelManager.status()) {
                OnDeviceModelStatus.AVAILABLE -> OnDeviceStatus.AVAILABLE
                OnDeviceModelStatus.DOWNLOADING -> OnDeviceStatus.DOWNLOADING
                OnDeviceModelStatus.DOWNLOADABLE -> OnDeviceStatus.DOWNLOADABLE
                else -> OnDeviceStatus.UNAVAILABLE
            },
            onDeviceModel = onDeviceModelManager.modelName(),
            cloudModel = settings.cloudModel,
            cloudLiteModel = settings.cloudLiteModel,
            templateId = settings.cloudTemplateId,
            useServerTemplate = settings.useServerTemplate,
            shortEditMaxLength = settings.shortEditMaxLength,
            isEnabled = settings.isEnabled,
        )
    }

    override suspend fun downloadOnDeviceModel() = onDeviceModelManager.downloadIfNeeded()
}
