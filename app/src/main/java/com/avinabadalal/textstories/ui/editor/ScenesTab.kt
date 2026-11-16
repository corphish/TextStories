package com.avinabadalal.textstories.ui.editor

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.avinabadalal.textstories.R
import com.avinabadalal.textstories.domain.script.Scene
import com.avinabadalal.textstories.domain.script.Script

/**
 * Lists the scenes of a script and lets the user add, edit, delete and reorder them.
 *
 * Every callback returns an error message, or null if the change was accepted.
 */
@Composable
fun ScenesTab(
    script: Script,
    onAdd: (Scene) -> String?,
    onUpdate: (Scene) -> String?,
    onRemove: (String) -> String?,
    onMove: (sceneId: String, afterSceneId: String?) -> String?,
    modifier: Modifier = Modifier,
) {
    var pickingKind by rememberSaveable { mutableStateOf(false) }
    var addingKind by rememberSaveable { mutableStateOf<SceneKind?>(null) }
    var editingId by rememberSaveable { mutableStateOf<String?>(null) }
    val messages = remember(script.scenes) { script.scenes.filterIsInstance<Scene.Message>().associateBy { it.id } }
    val senders = listOf(Script.ME) + script.participants

    Column(modifier) {
        if (script.scenes.isEmpty()) {
            Box(Modifier.weight(1f).fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                Text(stringResource(R.string.no_scenes), style = MaterialTheme.typography.bodyLarge)
            }
        } else {
            LazyColumn(
                Modifier.weight(1f).fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                itemsIndexed(script.scenes, key = { _, scene -> scene.id }) { index, scene ->
                    OutlinedCard(Modifier.fillMaxWidth()) {
                        Row(Modifier.padding(start = 16.dp, top = 4.dp, bottom = 4.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(stringResource(scene.kind.label), style = MaterialTheme.typography.labelMedium)
                                Text(scene.summary(messages), style = MaterialTheme.typography.bodyMedium, maxLines = 2)
                            }
                            IconButton(
                                enabled = index > 0,
                                onClick = { onMove(scene.id, script.scenes.getOrNull(index - 2)?.id) },
                            ) { Icon(Icons.Default.KeyboardArrowUp, contentDescription = stringResource(R.string.move_up)) }
                            IconButton(
                                enabled = index < script.scenes.lastIndex,
                                onClick = { onMove(scene.id, script.scenes[index + 1].id) },
                            ) { Icon(Icons.Default.KeyboardArrowDown, contentDescription = stringResource(R.string.move_down)) }
                            IconButton(onClick = { editingId = scene.id }) {
                                Icon(Icons.Default.Edit, contentDescription = stringResource(R.string.edit))
                            }
                            IconButton(onClick = { onRemove(scene.id) }) {
                                Icon(Icons.Default.Delete, contentDescription = stringResource(R.string.delete))
                            }
                        }
                    }
                }
            }
        }
        Button(onClick = { pickingKind = true }, modifier = Modifier.fillMaxWidth().padding(16.dp)) {
            Text(stringResource(R.string.add_scene))
        }
    }

    if (pickingKind) {
        AlertDialog(
            onDismissRequest = { pickingKind = false },
            title = { Text(stringResource(R.string.add_scene)) },
            text = {
                Column {
                    SceneKind.entries.forEach { kind ->
                        TextButton(onClick = {
                            pickingKind = false
                            addingKind = kind
                        }) { Text(stringResource(kind.label)) }
                    }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { pickingKind = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
    addingKind?.let { kind ->
        SceneDialog(
            kind = kind,
            initial = null,
            senders = senders,
            earlierMessages = messages.values.toList(),
            onSave = onAdd,
            onDismiss = { addingKind = null },
        )
    }
    editingId?.let { id ->
        val index = script.scenes.indexOfFirst { it.id == id }
        if (index >= 0) {
            val scene = script.scenes[index]
            SceneDialog(
                kind = scene.kind,
                initial = scene,
                senders = senders,
                earlierMessages = script.scenes.take(index).filterIsInstance<Scene.Message>(),
                onSave = onUpdate,
                onDismiss = { editingId = null },
            )
        } else {
            editingId = null
        }
    }
}
