package com.avinabadalal.textstories.ui.shared

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.style.TextOverflow
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.avinabadalal.textstories.R
import com.avinabadalal.textstories.ui.player.ScriptPlayer

/**
 * Read-only player for a script received from someone else, with an option to keep a copy.
 *
 * @param shareId id of a published script, or null.
 * @param fileUri uri of a script file, or null.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SharedScriptScreen(
    shareId: String?,
    fileUri: String?,
    onBack: () -> Unit,
    viewModel: SharedScriptViewModel = hiltViewModel(),
) {
    LaunchedEffect(shareId, fileUri) { viewModel.load(shareId, fileUri) }
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text((state as? SharedScriptUiState.Loaded)?.script?.name.orEmpty(), maxLines = 1, overflow = TextOverflow.Ellipsis)
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                    }
                },
            )
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
            when (val current = state) {
                SharedScriptUiState.Loading -> CircularProgressIndicator()
                SharedScriptUiState.NeedsUpdate -> CenteredMessage(stringResource(R.string.player_unsupported))
                is SharedScriptUiState.Failed -> CenteredMessage(stringResource(R.string.shared_script_failed, current.message))
                is SharedScriptUiState.Loaded -> Column(Modifier.fillMaxSize()) {
                    ScriptPlayer(script = current.script, modifier = Modifier.weight(1f))
                    Button(
                        onClick = viewModel::saveCopy,
                        enabled = !current.isSaved,
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                    ) {
                        Text(stringResource(if (current.isSaved) R.string.saved_to_my_scripts else R.string.save_to_my_scripts))
                    }
                }
            }
        }
    }
}

@Composable
private fun CenteredMessage(text: String) {
    Text(text, textAlign = TextAlign.Center, modifier = Modifier.padding(24.dp))
}
