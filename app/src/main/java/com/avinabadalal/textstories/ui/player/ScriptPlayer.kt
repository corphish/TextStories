package com.avinabadalal.textstories.ui.player

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.avinabadalal.textstories.R
import com.avinabadalal.textstories.domain.player.PlaybackSession
import com.avinabadalal.textstories.domain.player.PlayerCapabilities
import com.avinabadalal.textstories.domain.script.Script

/**
 * The one component that plays a script, used by both the editor preview and the read-only player.
 *
 * Playback restarts whenever [script] changes. Scripts whose schema version is not in
 * [PlayerCapabilities.supportedVersions] are not played; a message asking to update the app is shown instead.
 *
 * @param autoPlay whether playback starts as soon as the player appears.
 * @param showControls whether to show play/pause, restart and progress.
 */
@Composable
fun ScriptPlayer(
    script: Script,
    modifier: Modifier = Modifier,
    autoPlay: Boolean = true,
    showControls: Boolean = true,
) {
    if (!PlayerCapabilities.canPlay(script.schemaVersion)) {
        Box(modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            Text(stringResource(R.string.player_unsupported), textAlign = TextAlign.Center)
        }
        return
    }

    val scope = rememberCoroutineScope()
    val session = remember(script) { PlaybackSession(script, scope) }
    val state by session.state.collectAsStateWithLifecycle()
    val isPlaying by session.isPlaying.collectAsStateWithLifecycle()
    LaunchedEffect(session) { if (autoPlay) session.play() }
    DisposableEffect(session) { onDispose { session.pause() } }

    Column(modifier) {
        ChatView(script = script, state = state, modifier = Modifier.weight(1f).fillMaxWidth())
        if (showControls) {
            Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                LinearProgressIndicator(
                    progress = { if (state.total == 0) 0f else state.position / state.total.toFloat() },
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = session::restart) {
                        Icon(Icons.Filled.Refresh, contentDescription = stringResource(R.string.player_restart))
                    }
                    FilledIconButton(onClick = { if (isPlaying) session.pause() else session.play() }, modifier = Modifier.size(56.dp)) {
                        Icon(
                            if (isPlaying) Icons.Filled.PauseBars else Icons.Filled.PlayArrow,
                            contentDescription = stringResource(if (isPlaying) R.string.player_pause else R.string.player_play),
                            modifier = Modifier.size(32.dp),
                        )
                    }
                }
            }
        }
    }
}
