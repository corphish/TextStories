package com.avinabadalal.textstories.ui.editor

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Tab
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.style.TextOverflow
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.avinabadalal.textstories.R
import com.avinabadalal.textstories.ui.ai.AiChatSheet
import com.avinabadalal.textstories.ui.ai.AiEntryBar
import com.avinabadalal.textstories.ui.export.ExportVideoButton
import com.avinabadalal.textstories.ui.player.ScriptPlayer
import com.avinabadalal.textstories.ui.share.ShareDialog
import kotlinx.coroutines.launch

/** Editor for the script with [scriptId]: details, scenes and a live preview, with undo and redo. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditorScreen(
    scriptId: String,
    onBack: () -> Unit,
    viewModel: EditorViewModel = hiltViewModel(),
) {
    LaunchedEffect(scriptId) { viewModel.load(scriptId) }
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val aiChat by viewModel.aiChatState.collectAsStateWithLifecycle()
    val history = state.history
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var showShareDialog by rememberSaveable { mutableStateOf(false) }
    var showAiSheet by rememberSaveable { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(state.aiMessage) {
        state.aiMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.aiMessageShown()
        }
    }
    val scope = rememberCoroutineScope()

    /** Runs an edit and shows its error, if any, in a snackbar. */
    val showError: (String?) -> String? = { error ->
        if (error != null) scope.launch { snackbarHostState.showSnackbar(error) }
        error
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(history?.present?.name.orEmpty(), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                    }
                },
                actions = {
                    IconButton(onClick = { showShareDialog = true }, enabled = history != null) {
                        Icon(Icons.Default.Share, contentDescription = stringResource(R.string.share))
                    }
                    TextButton(onClick = viewModel::undo, enabled = history?.canUndo == true) {
                        Text(stringResource(R.string.undo))
                    }
                    TextButton(onClick = viewModel::redo, enabled = history?.canRedo == true) {
                        Text(stringResource(R.string.redo))
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            if (history != null) {
                AiEntryBar(
                    isWorking = aiChat.isWorking,
                    onClick = { showAiSheet = true },
                    modifier = Modifier.navigationBarsPadding(),
                )
            }
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            when {
                state.notFound -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(stringResource(R.string.script_not_found))
                }
                history == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
                else -> {
                    val tabs = listOf(R.string.tab_details, R.string.tab_scenes, R.string.tab_preview)
                    PrimaryTabRow(selectedTabIndex = selectedTab) {
                        tabs.forEachIndexed { index, title ->
                            Tab(selected = selectedTab == index, onClick = { selectedTab = index }, text = { Text(stringResource(title)) })
                        }
                    }
                    when (selectedTab) {
                        0 -> PropertiesTab(
                            script = history.present,
                            onChange = { showError(viewModel.updateProperties(it)) },
                            modifier = Modifier.weight(1f),
                        )
                        1 -> ScenesTab(
                            script = history.present,
                            onAdd = { showError(viewModel.addScene(it)) },
                            onUpdate = { showError(viewModel.updateScene(it)) },
                            onRemove = { showError(viewModel.removeScene(it)) },
                            onMove = { id, after -> showError(viewModel.moveScene(id, after)) },
                            modifier = Modifier.weight(1f),
                        )
                        2 -> Column(Modifier.weight(1f)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) { ExportVideoButton(history.present) }
                            ScriptPlayer(script = history.present, modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }

    if (showAiSheet && history != null) {
        AiChatSheet(
            messages = aiChat.messages,
            steps = aiChat.steps,
            isWorking = aiChat.isWorking,
            onSend = viewModel::sendPrompt,
            onDismiss = { showAiSheet = false },
            onClear = viewModel::clearAiChat,
        )
    }
    if (showShareDialog && history != null) {
        ShareDialog(script = history.present, onDismiss = { showShareDialog = false })
    }
}
