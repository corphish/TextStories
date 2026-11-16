package com.avinabadalal.textstories.ui.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.avinabadalal.textstories.R
import com.avinabadalal.textstories.domain.script.ChatTheme
import com.avinabadalal.textstories.domain.script.Script
import com.avinabadalal.textstories.domain.script.ScriptPropertyChanges
import com.avinabadalal.textstories.ui.player.parseHexColor

/**
 * Form for the script's top-level properties.
 *
 * @param onChange applies [ScriptPropertyChanges]; returns an error message, or null if accepted.
 */
@Composable
fun PropertiesTab(script: Script, onChange: (ScriptPropertyChanges) -> String?, modifier: Modifier = Modifier) {
    Column(
        modifier.verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        CommitTextField(script.name, stringResource(R.string.chat_name), { onChange(ScriptPropertyChanges(name = it)) })
        CommitTextField(script.storyName, stringResource(R.string.story_name), { onChange(ScriptPropertyChanges(storyName = it)) })

        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.group_chat), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
            Switch(script.isGroupChat, onCheckedChange = { onChange(ScriptPropertyChanges(isGroupChat = it)) })
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = script.theme == ChatTheme.LIGHT,
                onClick = { onChange(ScriptPropertyChanges(theme = ChatTheme.LIGHT)) },
                label = { Text(stringResource(R.string.theme_light)) },
            )
            FilterChip(
                selected = script.theme == ChatTheme.DARK,
                onClick = { onChange(ScriptPropertyChanges(theme = ChatTheme.DARK)) },
                label = { Text(stringResource(R.string.theme_dark)) },
            )
        }

        CommitTextField(
            value = script.fontSize.toString(),
            label = stringResource(R.string.font_size),
            onCommit = { text ->
                text.toIntOrNull()?.let { onChange(ScriptPropertyChanges(fontSize = it)) } ?: "Enter a number"
            },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        )

        ColorField(stringResource(R.string.our_foreground), script.ourChatBubbleForegroundColor) {
            onChange(ScriptPropertyChanges(ourChatBubbleForegroundColor = it))
        }
        ColorField(stringResource(R.string.our_background), script.ourChatBubbleBackgroundColor) {
            onChange(ScriptPropertyChanges(ourChatBubbleBackgroundColor = it))
        }
        ColorField(stringResource(R.string.their_foreground), script.theirChatBubbleForegroundColor) {
            onChange(ScriptPropertyChanges(theirChatBubbleForegroundColor = it))
        }
        ColorField(stringResource(R.string.their_background), script.theirChatBubbleBackgroundColor) {
            onChange(ScriptPropertyChanges(theirChatBubbleBackgroundColor = it))
        }

        ParticipantsEditor(script.participants) { onChange(ScriptPropertyChanges(participants = it)) }
    }
}

@Composable
private fun ColorField(label: String, hex: String, onCommit: (String) -> String?) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        CommitTextField(hex, label, onCommit, modifier = Modifier.weight(1f))
        Box(Modifier.size(36.dp).clip(CircleShape).background(parseHexColor(hex, Color.Transparent)))
    }
}

@Composable
private fun ParticipantsEditor(participants: List<String>, onChange: (List<String>) -> String?) {
    var newName by rememberSaveable { mutableStateOf("") }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(stringResource(R.string.participants), style = MaterialTheme.typography.titleSmall)
        participants.forEach { name ->
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(name, Modifier.weight(1f))
                IconButton(onClick = { onChange(participants - name) }) {
                    Icon(Icons.Default.Close, contentDescription = stringResource(R.string.delete))
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = newName,
                onValueChange = { newName = it },
                label = { Text(stringResource(R.string.add_participant)) },
                isError = error != null,
                supportingText = error?.let { { Text(it) } },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            TextButton(
                enabled = newName.isNotBlank(),
                onClick = {
                    error = onChange(participants + newName.trim())
                    if (error == null) newName = ""
                },
            ) { Text(stringResource(R.string.add)) }
        }
    }
}
