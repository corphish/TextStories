package com.avinabadalal.textstories.data.ai

import com.avinabadalal.textstories.domain.ai.AiRunInfo
import com.avinabadalal.textstories.domain.ai.AiRuntime
import com.google.firebase.ai.InferenceSource
import com.google.firebase.ai.type.GenerateContentResponse
import com.google.firebase.ai.type.PublicPreviewAPI

/**
 * Describes which model produced this response, using what the SDK reports: where the inference ran and
 * the model's name. [fallbackCloudModel] is used when a cloud response does not name its model.
 */
@OptIn(PublicPreviewAPI::class)
internal suspend fun GenerateContentResponse.toRunInfo(
    onDeviceModelManager: OnDeviceModelManager,
    fallbackCloudModel: String,
    viaServerTemplate: Boolean = false,
): AiRunInfo = if (inferenceSource == InferenceSource.ON_DEVICE) {
    AiRunInfo(AiRuntime.ON_DEVICE, onDeviceModelManager.modelName())
} else {
    AiRunInfo(AiRuntime.CLOUD, modelVersion?.takeIf { it.isNotBlank() } ?: fallbackCloudModel, viaServerTemplate)
}
