package com.avinabadalal.textstories.ui.editor

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.avinabadalal.textstories.R
import com.avinabadalal.textstories.domain.script.Scene
import com.avinabadalal.textstories.domain.script.Script
import java.util.UUID

private const val DEFAULT_DURATION_MS = "1000"
private const val DEFAULT_TIME = "12:00"
private const val DEFAULT_EMOJI = "👍"

/**
 * Dialog to create or edit a scene.
 *
 * @param kind the scene type; for edits, the type of [initial].
 * @param initial the scene being edited, or null to create a new one.
 * @param senders choices for the sender: [Script.ME] and the participants.
 * @param earlierMessages messages the scene may target, oldest first.
 * @param onSave saves the scene; returns an error message to show in the dialog, or null to close it.
 */
@Composable
fun SceneDialog(
    kind: SceneKind,
    initial: Scene?,
    senders: List<String>,
    earlierMessages: List<Scene.Message>,
    onSave: (Scene) -> String?,
    onDismiss: () -> Unit,
) {
    var sender by rememberSaveable { mutableStateOf(initial.senderOrNull() ?: Script.ME) }
    var text by rememberSaveable { mutableStateOf(initial.textOrNull().orEmpty()) }
    var time by rememberSaveable { mutableStateOf((initial as? Scene.Message)?.timeSent ?: DEFAULT_TIME) }
    var duration by rememberSaveable { mutableStateOf(initial.durationOrNull()?.toString() ?: DEFAULT_DURATION_MS) }
    var target by rememberSaveable { mutableStateOf(initial.targetOrNull() ?: earlierMessages.lastOrNull()?.id.orEmpty()) }
    var emoji by rememberSaveable { mutableStateOf((initial as? Scene.Reaction)?.emoji ?: DEFAULT_EMOJI) }
    var label by rememberSaveable { mutableStateOf((initial as? Scene.DateDivider)?.label.orEmpty()) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }

    val needsSender = kind in setOf(SceneKind.MESSAGE, SceneKind.TYPING, SceneKind.REACTION)
    val needsTarget = kind in setOf(SceneKind.REACTION, SceneKind.ZOOM, SceneKind.SHAKE, SceneKind.READ_RECEIPT, SceneKind.DELETE_MESSAGE)
    val needsDuration = kind in setOf(SceneKind.DELAY, SceneKind.TYPING, SceneKind.ZOOM, SceneKind.SHAKE)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(kind.label)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (needsSender) ChoiceRow(stringResource(R.string.sender), senders.map { it to it }, sender) { sender = it }
                if (needsTarget) {
                    ChoiceRow(
                        stringResource(R.string.target_message),
                        earlierMessages.map { it.id to it.text.take(24) },
                        target,
                    ) { target = it }
                }
                if (kind == SceneKind.MESSAGE) {
                    OutlinedTextField(text, { text = it }, label = { Text(stringResource(R.string.message_text)) })
                    OutlinedTextField(time, { time = it }, label = { Text(stringResource(R.string.time_sent)) }, singleLine = true)
                }
                if (kind == SceneKind.SYSTEM_NOTICE) {
                    OutlinedTextField(text, { text = it }, label = { Text(stringResource(R.string.notice_text)) })
                }
                if (kind == SceneKind.DATE_DIVIDER) {
                    OutlinedTextField(label, { label = it }, label = { Text(stringResource(R.string.divider_label)) }, singleLine = true)
                }
                if (kind == SceneKind.REACTION) {
                    OutlinedTextField(emoji, { emoji = it }, label = { Text(stringResource(R.string.emoji)) }, singleLine = true)
                }
                if (needsDuration) {
                    OutlinedTextField(
                        duration,
                        { duration = it },
                        label = { Text(stringResource(R.string.duration_ms)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    )
                }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val durationMs = duration.toLongOrNull()
                if (needsDuration && durationMs == null) {
                    error = "Enter the duration as a whole number of milliseconds"
                    return@TextButton
                }
                val scene = buildScene(
                    kind, initial?.id ?: UUID.randomUUID().toString(), sender, text.trim(), time.trim(),
                    durationMs ?: 0L, target, emoji.trim(), label.trim(),
                )
                error = onSave(scene)
                if (error == null) onDismiss()
            }) { Text(stringResource(R.string.save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

/** A labelled, horizontally scrollable single-choice row of (value, display text) options. */
@Composable
private fun ChoiceRow(label: String, options: List<Pair<String, String>>, selected: String, onSelect: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, style = MaterialTheme.typography.labelLarge)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            options.forEach { (value, display) ->
                FilterChip(selected = value == selected, onClick = { onSelect(value) }, label = { Text(display) })
            }
        }
    }
}

private fun buildScene(
    kind: SceneKind,
    id: String,
    sender: String,
    text: String,
    time: String,
    durationMs: Long,
    target: String,
    emoji: String,
    label: String,
): Scene = when (kind) {
    SceneKind.MESSAGE -> Scene.Message(id, sender, text, time)
    SceneKind.DELAY -> Scene.Delay(id, durationMs)
    SceneKind.TYPING -> Scene.Typing(id, sender, durationMs)
    SceneKind.REACTION -> Scene.Reaction(id, target, sender, emoji)
    SceneKind.ZOOM -> Scene.Zoom(id, target, durationMs)
    SceneKind.SHAKE -> Scene.Shake(id, target, durationMs)
    SceneKind.READ_RECEIPT -> Scene.ReadReceipt(id, target)
    SceneKind.DATE_DIVIDER -> Scene.DateDivider(id, label)
    SceneKind.SYSTEM_NOTICE -> Scene.SystemNotice(id, text)
    SceneKind.DELETE_MESSAGE -> Scene.DeleteMessage(id, target)
}

private fun Scene?.senderOrNull(): String? = when (this) {
    is Scene.Message -> sender
    is Scene.Typing -> sender
    is Scene.Reaction -> sender
    else -> null
}

private fun Scene?.textOrNull(): String? = when (this) {
    is Scene.Message -> text
    is Scene.SystemNotice -> text
    else -> null
}

private fun Scene?.durationOrNull(): Long? = when (this) {
    is Scene.Delay -> durationMs
    is Scene.Typing -> durationMs
    is Scene.Zoom -> durationMs
    is Scene.Shake -> durationMs
    else -> null
}

private fun Scene?.targetOrNull(): String? = when (this) {
    is Scene.Reaction -> targetMessageId
    is Scene.Zoom -> targetMessageId
    is Scene.Shake -> targetMessageId
    is Scene.ReadReceipt -> targetMessageId
    is Scene.DeleteMessage -> targetMessageId
    else -> null
}
