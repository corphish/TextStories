package com.avinabadalal.textstories.ui.export

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.avinabadalal.textstories.R
import com.avinabadalal.textstories.domain.script.Script
import com.avinabadalal.textstories.ui.share.shareVideo

/**
 * Renders [script] to a video and offers to share it. The dialog cannot be dismissed while rendering, which takes a
 * while for a long story; the screen stays on so the phone does not lock during that time.
 */
@Composable
fun ExportVideoDialog(script: Script, onDismiss: () -> Unit, viewModel: ExportViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    LaunchedEffect(Unit) { viewModel.start(script) }

    val view = LocalView.current
    DisposableEffect(state is ExportState.Running) {
        view.keepScreenOn = state is ExportState.Running
        onDispose { view.keepScreenOn = false }
    }

    val close = {
        viewModel.reset()
        onDismiss()
    }
    AlertDialog(
        onDismissRequest = { if (state !is ExportState.Running) close() },
        title = { Text(stringResource(R.string.export_video)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                when (val current = state) {
                    ExportState.Idle -> Unit
                    is ExportState.Running -> {
                        Text(stringResource(R.string.export_progress, (current.progress * 100).toInt(), current.videoSeconds))
                        LinearProgressIndicator(progress = { current.progress }, modifier = Modifier.fillMaxWidth())
                        Text(stringResource(R.string.export_keep_open), style = MaterialTheme.typography.bodySmall)
                    }
                    is ExportState.Done -> Text(stringResource(R.string.export_saved))
                    is ExportState.Failed -> Text(stringResource(R.string.export_failed, current.message), color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            val current = state
            if (current is ExportState.Done) {
                TextButton(onClick = { shareVideo(context, current.uri) }) { Text(stringResource(R.string.share)) }
            }
        },
        dismissButton = {
            if (state is ExportState.Running) {
                TextButton(onClick = {
                    viewModel.cancel()
                    close()
                }) { Text(stringResource(R.string.cancel)) }
            } else {
                TextButton(onClick = close) { Text(stringResource(R.string.export_close)) }
            }
        },
    )
}

/** A text button that exports [script] as a video; disabled while the script has no scenes. */
@Composable
fun ExportVideoButton(script: Script, modifier: Modifier = Modifier) {
    var showDialog by rememberSaveable { mutableStateOf(false) }
    TextButton(onClick = { showDialog = true }, enabled = script.scenes.isNotEmpty(), modifier = modifier) {
        Text(stringResource(R.string.export_video))
    }
    if (showDialog) ExportVideoDialog(script = script, onDismiss = { showDialog = false })
}
