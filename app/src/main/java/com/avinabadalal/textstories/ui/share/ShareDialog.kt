package com.avinabadalal.textstories.ui.share

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.avinabadalal.textstories.R
import com.avinabadalal.textstories.domain.script.Script
import com.avinabadalal.textstories.domain.script.forSharing

/**
 * Warns that the author's name and email become visible to everyone who receives the script, lets the user
 * leave their email out, and shares the script.
 */
@Composable
fun ShareDialog(script: Script, onDismiss: () -> Unit, viewModel: ShareViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var includeEmail by rememberSaveable { mutableStateOf(true) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.share_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.share_warning))
                Text(stringResource(R.string.share_link_note), style = MaterialTheme.typography.bodySmall)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(includeEmail, onCheckedChange = { includeEmail = it })
                    Text(stringResource(R.string.share_include_email))
                }
                state.error?.let {
                    Text(stringResource(R.string.share_failed, it), color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            if (state.isPublishing) {
                CircularProgressIndicator()
            } else {
                Row {
                    TextButton(onClick = {
                        shareScriptFile(context, script.forSharing(includeEmail))
                        onDismiss()
                    }) { Text(stringResource(R.string.share_file)) }
                    TextButton(onClick = {
                        viewModel.publish(script, includeEmail) { link ->
                            shareScriptLink(context, link, script.name)
                            onDismiss()
                        }
                    }) { Text(stringResource(R.string.share_link)) }
                }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
