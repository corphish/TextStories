package com.avinabadalal.textstories.ui.editor

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.text.input.ImeAction

/**
 * A text field that edits a local copy and reports it through [onCommit] only when it loses focus or the
 * user presses Done, so that one edit creates one undo step instead of one per keystroke.
 *
 * @param value the stored value; the local copy resets when it changes.
 * @param onCommit receives the edited text; returns an error message to show, or null if accepted.
 */
@Composable
fun CommitTextField(
    value: String,
    label: String,
    onCommit: (String) -> String?,
    modifier: Modifier = Modifier,
    singleLine: Boolean = true,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
) {
    var text by remember(value) { mutableStateOf(value) }
    var error by remember(value) { mutableStateOf<String?>(null) }
    fun commit() {
        if (text != value) {
            error = onCommit(text)
            if (error != null) text = value
        }
    }
    OutlinedTextField(
        value = text,
        onValueChange = { text = it },
        label = { Text(label) },
        isError = error != null,
        supportingText = error?.let { { Text(it) } },
        singleLine = singleLine,
        keyboardOptions = keyboardOptions.copy(imeAction = if (singleLine) ImeAction.Done else keyboardOptions.imeAction),
        keyboardActions = KeyboardActions(onDone = { commit() }),
        modifier = modifier.fillMaxWidth().onFocusChanged { if (!it.isFocused) commit() },
    )
}
