package com.avinabadalal.textstories.ui.editor

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.avinabadalal.textstories.R

/**
 * Prompt input of the editor: the user describes a story or a change and the AI applies it.
 *
 * @param isWorking whether a request is running.
 * @param onSend sends the prompt; calls its callback when the change was applied so the input can be cleared.
 */
@Composable
fun AiPromptBar(
    isWorking: Boolean,
    onSend: (prompt: String, onEdited: () -> Unit) -> Unit,
    modifier: Modifier = Modifier,
) {
    var prompt by rememberSaveable { mutableStateOf("") }
    Surface(modifier.fillMaxWidth(), tonalElevation = 3.dp) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = prompt,
                onValueChange = { prompt = it },
                placeholder = { Text(stringResource(R.string.ai_prompt_hint)) },
                maxLines = 3,
                enabled = !isWorking,
                modifier = Modifier.weight(1f),
            )
            if (isWorking) {
                CircularProgressIndicator(Modifier.padding(start = 12.dp).size(32.dp))
            } else {
                Button(
                    onClick = { onSend(prompt) { prompt = "" } },
                    enabled = prompt.isNotBlank(),
                    modifier = Modifier.padding(start = 12.dp),
                ) { Text(stringResource(R.string.ai_send)) }
            }
        }
    }
}
