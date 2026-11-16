package com.avinabadalal.textstories.domain.script

/**
 * A problem found in a script.
 *
 * @property sceneId the offending scene, or null when the problem is in the script properties.
 * @property message human- and LLM-readable description of the problem.
 */
data class ValidationIssue(val sceneId: String?, val message: String)

/** Checks that a [Script] follows the schema rules. */
object ScriptValidator {

    private val hexColor = Regex("^#[0-9A-Fa-f]{6}$")
    private val timeOfDay = Regex("^([01]\\d|2[0-3]):[0-5]\\d$")

    /** Supported range of [Script.fontSize] in sp. */
    val fontSizeRange = 8..48

    /** Returns every issue found in [script]; an empty list means the script is valid. */
    fun validate(script: Script): List<ValidationIssue> = buildList {
        validateProperties(script)
        validateScenes(script)
    }

    private fun MutableList<ValidationIssue>.validateProperties(script: Script) {
        if (script.id.isBlank()) add(ValidationIssue(null, "Script id must not be blank"))
        if (script.name.isBlank()) add(ValidationIssue(null, "Chat name must not be blank"))
        if (script.schemaVersion !in 1..Script.CURRENT_SCHEMA_VERSION) {
            add(ValidationIssue(null, "Unsupported schemaVersion ${script.schemaVersion}"))
        }
        if (script.fontSize !in fontSizeRange) {
            add(ValidationIssue(null, "fontSize must be within $fontSizeRange"))
        }
        mapOf(
            "ourChatBubbleForegroundColor" to script.ourChatBubbleForegroundColor,
            "ourChatBubbleBackgroundColor" to script.ourChatBubbleBackgroundColor,
            "theirChatBubbleForegroundColor" to script.theirChatBubbleForegroundColor,
            "theirChatBubbleBackgroundColor" to script.theirChatBubbleBackgroundColor,
        ).forEach { (property, value) ->
            if (!hexColor.matches(value)) add(ValidationIssue(null, "$property must be #RRGGBB, got '$value'"))
        }
        if (script.participants.any { it.isBlank() || it == Script.ME }) {
            add(ValidationIssue(null, "Participant names must not be blank or '${Script.ME}'"))
        }
        if (script.participants.size != script.participants.toSet().size) {
            add(ValidationIssue(null, "Participant names must be unique"))
        }
    }

    private fun MutableList<ValidationIssue>.validateScenes(script: Script) {
        val knownSenders = script.participants.toSet() + Script.ME
        val seenSceneIds = mutableSetOf<String>()
        val earlierMessageIds = mutableSetOf<String>()

        script.scenes.forEach { scene ->
            if (scene.id.isBlank() || !seenSceneIds.add(scene.id)) {
                add(ValidationIssue(scene.id, "Scene id must be unique and not blank"))
            }
            when (scene) {
                is Scene.Message -> {
                    checkSender(scene, scene.sender, knownSenders)
                    if (scene.text.isBlank()) add(ValidationIssue(scene.id, "Message text must not be blank"))
                    if (!timeOfDay.matches(scene.timeSent)) {
                        add(ValidationIssue(scene.id, "timeSent must be HH:mm, got '${scene.timeSent}'"))
                    }
                    earlierMessageIds += scene.id
                }
                is Scene.Delay -> checkDuration(scene, scene.durationMs)
                is Scene.Typing -> {
                    checkSender(scene, scene.sender, knownSenders)
                    checkDuration(scene, scene.durationMs)
                }
                is Scene.Reaction -> {
                    checkSender(scene, scene.sender, knownSenders)
                    checkTarget(scene, scene.targetMessageId, earlierMessageIds)
                    if (scene.emoji.isBlank()) add(ValidationIssue(scene.id, "Reaction emoji must not be blank"))
                }
                is Scene.Zoom -> {
                    checkTarget(scene, scene.targetMessageId, earlierMessageIds)
                    checkDuration(scene, scene.durationMs)
                }
                is Scene.Shake -> {
                    checkTarget(scene, scene.targetMessageId, earlierMessageIds)
                    checkDuration(scene, scene.durationMs)
                }
                is Scene.ReadReceipt -> checkTarget(scene, scene.targetMessageId, earlierMessageIds)
                is Scene.DeleteMessage -> checkTarget(scene, scene.targetMessageId, earlierMessageIds)
                is Scene.DateDivider ->
                    if (scene.label.isBlank()) add(ValidationIssue(scene.id, "Date divider label must not be blank"))
                is Scene.SystemNotice ->
                    if (scene.text.isBlank()) add(ValidationIssue(scene.id, "System notice text must not be blank"))
            }
        }
    }

    private fun MutableList<ValidationIssue>.checkSender(scene: Scene, sender: String, known: Set<String>) {
        if (sender !in known) add(ValidationIssue(scene.id, "Unknown sender '$sender'"))
    }

    private fun MutableList<ValidationIssue>.checkTarget(scene: Scene, target: String, earlier: Set<String>) {
        if (target !in earlier) {
            add(ValidationIssue(scene.id, "targetMessageId '$target' is not an earlier message"))
        }
    }

    private fun MutableList<ValidationIssue>.checkDuration(scene: Scene, durationMs: Long) {
        if (durationMs < 0) add(ValidationIssue(scene.id, "durationMs must not be negative"))
    }
}
