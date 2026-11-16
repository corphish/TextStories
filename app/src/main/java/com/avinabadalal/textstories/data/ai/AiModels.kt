package com.avinabadalal.textstories.data.ai

import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.InferenceMode
import com.google.firebase.ai.OnDeviceConfig
import com.google.firebase.ai.OnDeviceModelOption
import com.google.firebase.ai.TemplateGenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.PublicPreviewAPI
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.Tool
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import javax.inject.Inject
import javax.inject.Singleton

/** Creates the Firebase AI Logic models: cloud models with tools, and hybrid models with structured JSON output. */
@OptIn(PublicPreviewAPI::class)
@Singleton
class AiModels @Inject constructor(
    private val aiSettings: AiSettings,
) {

    private val ai get() = Firebase.ai(backend = GenerativeBackend.googleAI())

    /** A cloud-only model that can call [tools]; on-device models cannot use tools. */
    fun cloudWithTools(systemInstruction: String, tools: List<Tool>): GenerativeModel = ai.generativeModel(
        modelName = aiSettings.current().cloudModel,
        generationConfig = generationConfig {
            temperature = CREATIVE_TEMPERATURE
            // Scripts do not need deep reasoning; a low level keeps the request well inside the server deadline.
            thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.LOW }
        },
        tools = tools,
        systemInstruction = content { text(systemInstruction) },
        onDeviceConfig = OnDeviceConfig(mode = InferenceMode.ONLY_IN_CLOUD),
    )

    /** A cloud-only model that runs server prompt templates, with the script tools declared in the app. */
    fun templateWithTools(): TemplateGenerativeModel = ai.templateGenerativeModel(tools = ToolSpecs.templateTools)

    /**
     * A model that answers with JSON matching [schema], running in the given inference [mode].
     * With [InferenceMode.PREFER_ON_DEVICE] or [InferenceMode.PREFER_IN_CLOUD] the other side is the fallback.
     * [onDeviceModel] picks the on-device model variant; null keeps the SDK default.
     */
    fun structured(
        systemInstruction: String,
        schema: Schema,
        mode: InferenceMode,
        onDeviceModel: OnDeviceModelOption? = null,
    ): GenerativeModel = ai.generativeModel(
        modelName = aiSettings.current().cloudLiteModel,
        generationConfig = generationConfig {
            responseMimeType = "application/json"
            responseSchema = schema
            temperature = PRECISE_TEMPERATURE
        },
        systemInstruction = content { text(systemInstruction) },
        onDeviceConfig = if (onDeviceModel == null) OnDeviceConfig(mode = mode) else OnDeviceConfig(mode = mode, modelOption = onDeviceModel),
    )

    /**
     * A model that answers with free text in the given inference [mode]. Used for the small on-device model, which
     * does not reliably honour a response schema and answers more reliably when it is only told the format.
     */
    fun plain(systemInstruction: String, mode: InferenceMode, onDeviceModel: OnDeviceModelOption? = null): GenerativeModel = ai.generativeModel(
        modelName = aiSettings.current().cloudLiteModel,
        generationConfig = generationConfig { temperature = PRECISE_TEMPERATURE },
        systemInstruction = content { text(systemInstruction) },
        onDeviceConfig = if (onDeviceModel == null) OnDeviceConfig(mode = mode) else OnDeviceConfig(mode = mode, modelOption = onDeviceModel),
    )

    private companion object {
        const val CREATIVE_TEMPERATURE = 0.9f
        const val PRECISE_TEMPERATURE = 0.2f
    }
}
