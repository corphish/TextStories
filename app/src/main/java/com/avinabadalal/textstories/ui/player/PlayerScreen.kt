package com.avinabadalal.textstories.ui.player

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.avinabadalal.textstories.R
import com.avinabadalal.textstories.ui.export.ExportVideoButton

/** Read-only player for the script with [scriptId]. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayerScreen(
    scriptId: String,
    onBack: () -> Unit,
    viewModel: PlayerViewModel = hiltViewModel(),
) {
    val script by remember(scriptId) { viewModel.observeScript(scriptId) }.collectAsStateWithLifecycle(initialValue = null)
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(script?.storyName?.ifBlank { null } ?: script?.name.orEmpty(), maxLines = 1, overflow = TextOverflow.Ellipsis)
                },
                actions = { script?.let { ExportVideoButton(it) } },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                    }
                },
            )
        },
    ) { padding ->
        script?.let { ScriptPlayer(script = it, modifier = Modifier.padding(padding)) }
    }
}
