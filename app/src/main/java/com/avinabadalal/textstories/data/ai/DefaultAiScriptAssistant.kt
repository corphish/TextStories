package com.avinabadalal.textstories.data.ai

import com.avinabadalal.textstories.domain.ai.AiOutcome
import com.avinabadalal.textstories.domain.ai.AiScriptAssistant
import com.avinabadalal.textstories.domain.ai.ContentModerator
import com.avinabadalal.textstories.domain.ai.ModerationVerdict
import com.avinabadalal.textstories.domain.ai.ScriptAiBackend
import com.avinabadalal.textstories.domain.ai.ScriptToolbox
import com.avinabadalal.textstories.domain.script.Scene
import com.avinabadalal.textstories.domain.script.Script
import com.google.firebase.ai.type.PromptBlockedException
import com.google.firebase.ai.type.PublicPreviewAPI
import com.google.firebase.ai.type.ResponseStoppedException
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.cancellation.CancellationException

/**
 * The AI editing pipeline.
 *
 * 1. The prompt is moderated; unsafe prompts are rejected outright.
 * 2. A backend changes the script. Short edits to an existing script go to the on-device model first, anything
 *    else (like a whole new story) to the cloud model first; each is the fallback of the other.
 * 3. The text the model produced is moderated before the result is returned.
 *
 * Moderation fails closed: if text cannot be checked, nothing is returned.
 */
@OptIn(PublicPreviewAPI::class)
@Singleton
class DefaultAiScriptAssistant @Inject constructor(
    private val moderator: ContentModerator,
    private val cloudBackend: CloudToolBackend,
    private val onDeviceBackend: OnDeviceEditBackend,
) : AiScriptAssistant {

    override suspend fun applyPrompt(prompt: String, script: Script): AiOutcome {
        val request = prompt.trim()
        if (request.isEmpty()) return AiOutcome.Failed("Describe what you want first")
        if (request.length > MAX_PROMPT_LENGTH) return AiOutcome.Failed("The request is too long")

        when (val verdict = checkOrFail(request) { return it }) {
            is ModerationVerdict.Unsafe -> return AiOutcome.Rejected(verdict.reason)
            ModerationVerdict.Safe -> Unit
        }

        var lastFailure: String? = null
        for ((backend, isOnDevice) in backendOrder(request, script)) {
            if (!backend.isAvailable()) continue
            val toolbox = ScriptToolbox(script)
            try {
                backend.run(request, toolbox)
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (_: PromptBlockedException) {
                return AiOutcome.Rejected("The request was blocked by the safety filter")
            } catch (_: ResponseStoppedException) {
                return AiOutcome.Rejected("The response was blocked by the safety filter")
            } catch (failure: Exception) {
                lastFailure = failure.message ?: failure.toString()
                continue
            }
            if (toolbox.appliedCalls == 0) {
                lastFailure = "The model made no changes"
                continue
            }
            val generatedText = generatedText(script, toolbox.script)
            when (val verdict = checkOrFail(generatedText) { return it }) {
                is ModerationVerdict.Unsafe -> return AiOutcome.Rejected("The generated story was not allowed: ${verdict.reason}")
                ModerationVerdict.Safe -> return AiOutcome.Edited(toolbox.script, usedOnDevice = isOnDevice)
            }
        }
        return AiOutcome.Failed(lastFailure ?: "No AI model is available right now")
    }

    /** Backends to try, in order, paired with whether each is the on-device one. */
    private fun backendOrder(prompt: String, script: Script): List<Pair<ScriptAiBackend, Boolean>> {
        val isShortEdit = script.scenes.isNotEmpty() && prompt.length <= SHORT_EDIT_MAX_LENGTH
        val cloud = cloudBackend to false
        val onDevice = onDeviceBackend to true
        return if (isShortEdit) listOf(onDevice, cloud) else listOf(cloud, onDevice)
    }

    /** Moderates [text]; if that is impossible, returns the failure through [onFailure]'s non-local return. */
    private suspend inline fun checkOrFail(text: String, onFailure: (AiOutcome) -> Nothing): ModerationVerdict = try {
        moderator.moderate(text)
    } catch (cancellation: CancellationException) {
        throw cancellation
    } catch (_: Exception) {
        onFailure(AiOutcome.Failed("Could not check the content for safety. Try again."))
    }

    /** All text of [after] that is new or changed compared to [before]. */
    private fun generatedText(before: Script, after: Script): String {
        val oldScenes = before.scenes.toSet()
        val sceneTexts = after.scenes.filter { it !in oldScenes }.flatMap { scene ->
            when (scene) {
                is Scene.Message -> listOf(scene.text, scene.sender)
                is Scene.Typing -> listOf(scene.sender)
                is Scene.Reaction -> listOf(scene.emoji, scene.sender)
                is Scene.DateDivider -> listOf(scene.label)
                is Scene.SystemNotice -> listOf(scene.text)
                else -> emptyList()
            }
        }
        val propertyTexts = buildList {
            if (after.name != before.name) add(after.name)
            if (after.storyName != before.storyName) add(after.storyName)
            addAll(after.participants - before.participants.toSet())
        }
        return (propertyTexts + sceneTexts).joinToString("\n")
    }

    private companion object {
        const val MAX_PROMPT_LENGTH = 1_000
        const val SHORT_EDIT_MAX_LENGTH = 200
    }
}
