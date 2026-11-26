package com.avinabadalal.textstories.data.ai

import android.util.Log
import com.avinabadalal.textstories.domain.ai.AiOutcome
import com.avinabadalal.textstories.domain.ai.AiRequestContext
import com.avinabadalal.textstories.domain.ai.AiRunInfo
import com.avinabadalal.textstories.domain.ai.AiScriptAssistant
import com.avinabadalal.textstories.domain.ai.AiStep
import com.avinabadalal.textstories.domain.ai.AiStepKind
import com.avinabadalal.textstories.domain.ai.AiStepStatus
import com.avinabadalal.textstories.domain.ai.ContentModerator
import com.avinabadalal.textstories.domain.ai.ModerationResult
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
 * 2. A backend changes the script. Short edits to an existing script that need no new wording go to the on-device model first, anything
 *    else (like a whole new story) to the cloud model first; each is the fallback of the other.
 * 3. The text the model produced is moderated before the result is returned.
 *
 * Moderation fails closed: if text cannot be checked, nothing is returned. Every stage is reported as an
 * [AiStep] so the UI can show how AI is used.
 */
@OptIn(PublicPreviewAPI::class)
@Singleton
class DefaultAiScriptAssistant @Inject constructor(
    private val moderator: ContentModerator,
    private val cloudBackend: CloudToolBackend,
    private val onDeviceBackend: OnDeviceEditBackend,
    private val aiSettings: AiSettings,
) : AiScriptAssistant {

    override suspend fun applyPrompt(
        prompt: String,
        script: Script,
        context: AiRequestContext,
        onProgress: (AiStep) -> Unit,
    ): AiOutcome {
        val request = prompt.trim()
        if (request.isEmpty()) return AiOutcome.Failed("Describe what you want first")
        if (request.length > MAX_PROMPT_LENGTH) return AiOutcome.Failed("The request is too long")
        aiSettings.awaitInitialFetch()
        if (!aiSettings.current().isEnabled) return AiOutcome.Failed("AI features are switched off right now")

        val promptCheck = moderate(AiStepKind.CHECK_REQUEST, "check_request", request, onProgress) { return it }
        (promptCheck.verdict as? ModerationVerdict.Unsafe)?.let { return AiOutcome.Rejected(it.reason, promptCheck.run) }

        var lastFailure: String? = null
        var lastRun: AiRunInfo? = null
        for ((index, backend) in backendOrder(request, script, context).withIndex()) {
            val stepId = "generate_$index"
            val planned = backend.plannedRun
            lastRun = planned
            if (!backend.isAvailable()) {
                onProgress(AiStep(stepId, AiStepKind.GENERATE, AiStepStatus.SKIPPED, planned, "Not available on this device"))
                continue
            }
            onProgress(AiStep(stepId, AiStepKind.GENERATE, AiStepStatus.RUNNING, planned))
            val toolbox = ScriptToolbox(script)
            val actual: AiRunInfo = try {
                backend.run(request, toolbox, context)
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (_: PromptBlockedException) {
                onProgress(AiStep(stepId, AiStepKind.GENERATE, AiStepStatus.FAILED, planned, "Blocked by the safety filter"))
                return AiOutcome.Rejected("The request was blocked by the safety filter", planned)
            } catch (_: ResponseStoppedException) {
                onProgress(AiStep(stepId, AiStepKind.GENERATE, AiStepStatus.FAILED, planned, "Blocked by the safety filter"))
                return AiOutcome.Rejected("The response was blocked by the safety filter", planned)
            } catch (failure: Exception) {
                lastFailure = failure.toUserMessage()
                onProgress(AiStep(stepId, AiStepKind.GENERATE, AiStepStatus.FAILED, planned, lastFailure))
                continue
            }
            val question = toolbox.question
            if (toolbox.appliedCalls == 0 && question == null) {
                lastFailure = "The model made no changes"
                onProgress(AiStep(stepId, AiStepKind.GENERATE, AiStepStatus.FAILED, actual, lastFailure))
                continue
            }
            lastRun = actual
            onProgress(AiStep(stepId, AiStepKind.GENERATE, AiStepStatus.DONE, actual))
            if (toolbox.appliedCalls > 0) {
                onProgress(
                    AiStep("apply_tools", AiStepKind.APPLY_TOOLS, AiStepStatus.DONE, detail = toolbox.appliedSummaries.joinToString("\n")),
                )
            }

            // The question is model output shown to the user, so it is checked like the generated story text.
            val toCheck = listOfNotNull(generatedText(script, toolbox.script), question?.text, question?.options?.joinToString("\n"))
            val resultCheck = moderate(AiStepKind.CHECK_RESULT, "check_result", toCheck.joinToString("\n"), onProgress) { return it }
            (resultCheck.verdict as? ModerationVerdict.Unsafe)?.let {
                return AiOutcome.Rejected("The generated story was not allowed: ${it.reason}", resultCheck.run ?: actual)
            }
            val usedOnDevice = backend === onDeviceBackend
            return if (question != null) {
                AiOutcome.Question(
                    question,
                    script = toolbox.script.takeIf { toolbox.appliedCalls > 0 },
                    usedOnDevice = usedOnDevice,
                    summaries = toolbox.appliedSummaries,
                    run = actual,
                )
            } else {
                AiOutcome.Edited(toolbox.script, usedOnDevice, toolbox.appliedSummaries, actual)
            }
        }
        return AiOutcome.Failed(lastFailure ?: "No AI model is available right now", lastRun)
    }

    /**
     * Backends to try, in order. The on-device model cannot ask or answer questions, so it goes second when the
     * user is answering one.
     */
    private fun backendOrder(prompt: String, script: Script, context: AiRequestContext): List<ScriptAiBackend> {
        val isAnswer = context.history.lastOrNull()?.isQuestion == true
        val isShortEdit = !isAnswer && script.scenes.isNotEmpty() && prompt.length <= aiSettings.current().shortEditMaxLength &&
            EditIntent.needsNoNewText(prompt)
        return if (isShortEdit) listOf(onDeviceBackend, cloudBackend) else listOf(cloudBackend, onDeviceBackend)
    }

    /**
     * Moderates [text], reporting the step. If the check cannot be made, returns the failure through
     * [onFailure]'s non-local return.
     */
    private suspend inline fun moderate(
        kind: AiStepKind,
        stepId: String,
        text: String,
        onProgress: (AiStep) -> Unit,
        onFailure: (AiOutcome) -> Nothing,
    ): ModerationResult {
        onProgress(AiStep(stepId, kind, AiStepStatus.RUNNING))
        val result: ModerationResult = try {
            moderator.moderate(text)
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (failure: Exception) {
            Log.w(TAG, "Moderation could not be completed", failure)
            onProgress(AiStep(stepId, kind, AiStepStatus.FAILED, detail = "Could not be checked"))
            onFailure(AiOutcome.Failed("Could not check the content for safety. Try again."))
        }
        val unsafe = result.verdict as? ModerationVerdict.Unsafe
        onProgress(
            AiStep(
                stepId,
                kind,
                if (unsafe == null) AiStepStatus.DONE else AiStepStatus.FAILED,
                result.run,
                unsafe?.reason ?: "Safe",
            ),
        )
        return result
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
        const val TAG = "AiAssistant"
        const val MAX_PROMPT_LENGTH = 1_000
    }
}
