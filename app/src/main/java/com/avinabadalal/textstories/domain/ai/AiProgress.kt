package com.avinabadalal.textstories.domain.ai

/** Where a model ran. */
enum class AiRuntime { ON_DEVICE, CLOUD }

/**
 * Which model did a piece of work.
 *
 * @property runtime where it ran.
 * @property model the model's name.
 * @property viaServerTemplate true if the cloud model ran from a server prompt template.
 */
data class AiRunInfo(
    val runtime: AiRuntime,
    val model: String,
    val viaServerTemplate: Boolean = false,
)

/** The stages of handling an AI request. */
enum class AiStepKind {
    /** The user's prompt is moderated. */
    CHECK_REQUEST,

    /** A model writes or edits the script; there is one such step per model tried. */
    GENERATE,

    /** The tool calls of the model are applied to the script. */
    APPLY_TOOLS,

    /** The generated text is moderated. */
    CHECK_RESULT,
}

/** How far a step is. */
enum class AiStepStatus { RUNNING, DONE, FAILED, SKIPPED }

/**
 * One stage of an AI request, reported while it runs. A later step with the same [id] replaces the earlier one.
 *
 * @property run the model involved, when known.
 * @property detail extra information: the reason for a failure or skip, or what was done.
 */
data class AiStep(
    val id: String,
    val kind: AiStepKind,
    val status: AiStepStatus,
    val run: AiRunInfo? = null,
    val detail: String? = null,
)

/** Returns the steps with [step] added, replacing an earlier step that has the same id in place. */
fun List<AiStep>.withStep(step: AiStep): List<AiStep> =
    if (any { it.id == step.id }) map { if (it.id == step.id) step else it } else this + step
