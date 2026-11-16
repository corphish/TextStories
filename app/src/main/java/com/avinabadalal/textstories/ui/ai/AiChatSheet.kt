package com.avinabadalal.textstories.ui.ai

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp
import com.avinabadalal.textstories.R
import com.avinabadalal.textstories.domain.ai.AiChatKind
import com.avinabadalal.textstories.domain.ai.AiChatMessage
import com.avinabadalal.textstories.domain.ai.AiStep

private const val SHEET_HEIGHT_FRACTION = 0.8f
private const val BUBBLE_MAX_WIDTH_DP = 320

/**
 * The AI conversation as a chat in a bottom sheet. The user writes what they want, the assistant replies with what
 * it changed or asks a question, and tapping a suggested answer sends it. The model remembers the earlier messages.
 *
 * @param messages the conversation so far.
 * @param steps the stages of the running request, shown as the assistant's in-progress reply.
 * @param isWorking whether a request is running.
 * @param onSend sends a message; used for typed prompts and for tapped suggested answers.
 * @param emptyHint shown while the conversation is empty.
 * @param onClear deletes the conversation; the button is shown only when there is something to delete.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiChatSheet(
    messages: List<AiChatMessage>,
    steps: List<AiStep>,
    isWorking: Boolean,
    onSend: (String) -> Unit,
    onDismiss: () -> Unit,
    emptyHint: String = stringResource(R.string.ai_chat_empty),
    onClear: (() -> Unit)? = null,
) {
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.fillMaxHeight(SHEET_HEIGHT_FRACTION).navigationBarsPadding().imePadding()) {
            if (onClear != null && messages.isNotEmpty() && !isWorking) {
                TextButton(onClick = onClear, modifier = Modifier.align(Alignment.End).padding(horizontal = 8.dp)) {
                    Text(stringResource(R.string.ai_clear_conversation))
                }
            }
            val listState = rememberLazyListState()
            LaunchedEffect(messages.size, steps.size, isWorking) {
                val rows = messages.size + if (isWorking) 1 else 0
                if (rows > 0) listState.animateScrollToItem(rows - 1)
            }
            LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            ) {
                if (messages.isEmpty() && !isWorking) {
                    item { Text(emptyHint, style = MaterialTheme.typography.bodyMedium) }
                }
                items(messages, key = { it.id }) { message ->
                    MessageRow(message, canAnswer = !isWorking && message.id == messages.last().id, onOption = onSend)
                }
                if (isWorking) {
                    item(key = "progress") { AiActivityPanel(steps) }
                }
            }
            InputRow(isWorking = isWorking, onSend = onSend)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MessageRow(message: AiChatMessage, canAnswer: Boolean, onOption: (String) -> Unit) {
    var showDetails by rememberSaveable(message.id) { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth(), horizontalAlignment = if (message.isUser) Alignment.End else Alignment.Start) {
        Surface(
            shape = MaterialTheme.shapes.large,
            color = when {
                message.isUser -> MaterialTheme.colorScheme.primaryContainer
                message.kind == AiChatKind.ERROR -> MaterialTheme.colorScheme.errorContainer
                else -> MaterialTheme.colorScheme.surfaceVariant
            },
            modifier = Modifier.widthIn(max = BUBBLE_MAX_WIDTH_DP.dp),
        ) {
            Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(message.text, style = MaterialTheme.typography.bodyMedium)
                message.note?.let { Text(it, style = MaterialTheme.typography.bodySmall, fontStyle = FontStyle.Italic) }
                if (message.details.isNotEmpty()) {
                    Text(
                        stringResource(if (showDetails) R.string.ai_hide_details else R.string.ai_show_details),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.clickable { showDetails = !showDetails },
                    )
                    if (showDetails) message.details.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall) }
                }
            }
        }
        message.run?.let {
            Text(
                runLabel(it),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.outline,
                modifier = Modifier.padding(start = 8.dp, top = 2.dp),
            )
        }
        if (message.options.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(top = 4.dp),
            ) {
                message.options.forEach { option ->
                    SuggestionChip(onClick = { onOption(option) }, enabled = canAnswer, label = { Text(option) })
                }
            }
        }
    }
}

@Composable
private fun InputRow(isWorking: Boolean, onSend: (String) -> Unit) {
    var text by rememberSaveable { mutableStateOf("") }
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(
            value = text,
            onValueChange = { text = it },
            placeholder = { Text(stringResource(R.string.ai_chat_input_hint)) },
            maxLines = 4,
            enabled = !isWorking,
            modifier = Modifier.weight(1f),
        )
        IconButton(
            onClick = {
                onSend(text)
                text = ""
            },
            enabled = text.isNotBlank() && !isWorking,
        ) { Icon(Icons.AutoMirrored.Filled.Send, contentDescription = stringResource(R.string.ai_send)) }
    }
}

/** The compact bar at the bottom of the editor that opens the AI chat; shows when the AI is working. */
@Composable
fun AiEntryBar(isWorking: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Surface(onClick = onClick, tonalElevation = 3.dp, modifier = modifier.fillMaxWidth()) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(if (isWorking) R.string.ai_entry_working else R.string.ai_prompt_hint),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            Text(stringResource(R.string.ai_open_chat), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        }
    }
}
