package com.avinabadalal.textstories.ui.scripts

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.avinabadalal.textstories.R
import com.avinabadalal.textstories.domain.ai.AiStep
import com.avinabadalal.textstories.domain.script.Script
import com.avinabadalal.textstories.ui.ai.AiActivityPanel

/**
 * Lists the user's scripts and lets them create, play and delete scripts.
 *
 * @param onPlay opens the read-only player for a script id.
 * @param onEdit opens the editor for a script id.
 * @param onAiStatus opens the screen that explains how AI is used.
 * @param onSignOut signs the user out.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScriptListScreen(
    onPlay: (String) -> Unit,
    onEdit: (String) -> Unit,
    onAiStatus: () -> Unit,
    onSignOut: () -> Unit,
    viewModel: ScriptListViewModel = hiltViewModel(),
) {
    val scripts by viewModel.scripts.collectAsStateWithLifecycle()
    var showCreateDialog by rememberSaveable { mutableStateOf(false) }
    var showGenerateDialog by rememberSaveable { mutableStateOf(false) }
    val generation by viewModel.generation.collectAsStateWithLifecycle()
    var scriptToDelete by rememberSaveable { mutableStateOf<String?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.app_name)) },
                actions = {
                    TextButton(onClick = onAiStatus) { Text(stringResource(R.string.ai_status)) }
                    TextButton(onClick = onSignOut) { Text(stringResource(R.string.sign_out)) }
                },
            )
        },
        floatingActionButton = {
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SmallFloatingActionButton(onClick = { showCreateDialog = true }) {
                    Icon(Icons.Default.Add, contentDescription = stringResource(R.string.new_script))
                }
                ExtendedFloatingActionButton(onClick = { showGenerateDialog = true }) {
                    Text(stringResource(R.string.generate_with_ai))
                }
            }
        },
    ) { padding ->
        if (scripts.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(padding).padding(24.dp), contentAlignment = Alignment.Center) {
                Text(stringResource(R.string.no_scripts), style = MaterialTheme.typography.bodyLarge)
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(scripts, key = { it.id }) { script ->
                    ScriptCard(script, onClick = { onPlay(script.id) }, onEdit = { onEdit(script.id) }, onDelete = { scriptToDelete = script.id })
                }
            }
        }
    }

    if (showCreateDialog) {
        CreateScriptDialog(
            onConfirm = {
                viewModel.createScript(it)
                showCreateDialog = false
            },
            onDismiss = { showCreateDialog = false },
        )
    }
    if (showGenerateDialog) {
        GenerateScriptDialog(
            isWorking = generation.isWorking,
            message = generation.message,
            steps = generation.steps,
            onGenerate = { prompt ->
                viewModel.generate(prompt) { id ->
                    showGenerateDialog = false
                    onEdit(id)
                }
            },
            onDismiss = {
                showGenerateDialog = false
                viewModel.generationMessageShown()
            },
        )
    }
    scriptToDelete?.let { id ->
        AlertDialog(
            onDismissRequest = { scriptToDelete = null },
            title = { Text(stringResource(R.string.delete_script_title)) },
            text = { Text(stringResource(R.string.delete_script_message)) },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.deleteScript(id)
                    scriptToDelete = null
                }) { Text(stringResource(R.string.delete)) }
            },
            dismissButton = { TextButton(onClick = { scriptToDelete = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

@Composable
private fun ScriptCard(script: Script, onClick: () -> Unit, onEdit: () -> Unit, onDelete: () -> Unit) {
    OutlinedCard(Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Row(Modifier.padding(start = 16.dp, top = 8.dp, bottom = 8.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(script.name, style = MaterialTheme.typography.titleMedium)
                if (script.storyName.isNotBlank()) Text(script.storyName, style = MaterialTheme.typography.bodyMedium)
                Text(
                    pluralStringResource(R.plurals.scene_count, script.scenes.size, script.scenes.size),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            IconButton(onClick = onEdit) {
                Icon(Icons.Default.Edit, contentDescription = stringResource(R.string.edit))
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Default.Delete, contentDescription = stringResource(R.string.delete))
            }
        }
    }
}

@Composable
private fun CreateScriptDialog(onConfirm: (String) -> Unit, onDismiss: () -> Unit) {
    var name by rememberSaveable { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.new_script)) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text(stringResource(R.string.chat_name)) },
                singleLine = true,
            )
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(name.trim()) }, enabled = name.isNotBlank()) {
                Text(stringResource(R.string.create))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
private fun GenerateScriptDialog(
    isWorking: Boolean,
    message: String?,
    steps: List<AiStep>,
    onGenerate: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var prompt by rememberSaveable { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = { if (!isWorking) onDismiss() },
        title = { Text(stringResource(R.string.generate_with_ai)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = prompt,
                    onValueChange = { prompt = it },
                    label = { Text(stringResource(R.string.generate_prompt_label)) },
                    minLines = 3,
                    enabled = !isWorking,
                )
                if (steps.isNotEmpty()) AiActivityPanel(steps)
                message?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = {
            TextButton(onClick = { onGenerate(prompt.trim()) }, enabled = prompt.isNotBlank() && !isWorking) {
                Text(stringResource(R.string.generate))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss, enabled = !isWorking) { Text(stringResource(R.string.cancel)) } },
    )
}
