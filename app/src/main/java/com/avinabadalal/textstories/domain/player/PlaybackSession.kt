package com.avinabadalal.textstories.domain.player

import com.avinabadalal.textstories.domain.script.Script
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Declares which script schema versions the player can play. */
object PlayerCapabilities {

    /**
     * Versions the player plays. The player is backward compatible, so every version from 1 up to the newest
     * one this app writes is supported.
     */
    val supportedVersions: IntRange = 1..Script.CURRENT_SCHEMA_VERSION

    /** Returns true if a script with [schemaVersion] can be played. */
    fun canPlay(schemaVersion: Int): Boolean = schemaVersion in supportedVersions
}

/**
 * Plays the scenes of [script] in order. The same session type serves the editor preview and the read-only
 * player.
 *
 * @param script the script to play; must be playable according to [PlayerCapabilities].
 * @param scope scope the playback coroutine runs in.
 */
class PlaybackSession(
    private val script: Script,
    private val scope: CoroutineScope,
) {
    private val initialState = PlaybackState(total = script.scenes.size)
    private val mutableState = MutableStateFlow(initialState)
    private val mutableIsPlaying = MutableStateFlow(false)
    private var job: Job? = null

    /** What the chat currently looks like. */
    val state: StateFlow<PlaybackState> = mutableState.asStateFlow()

    /** Whether scenes are currently being played. */
    val isPlaying: StateFlow<Boolean> = mutableIsPlaying.asStateFlow()

    /** Starts or resumes playback; starts from the beginning if the script already finished. */
    fun play() {
        if (job?.isActive == true) return
        if (mutableState.value.isFinished) mutableState.value = initialState
        mutableIsPlaying.value = true
        job = scope.launch {
            try {
                while (!mutableState.value.isFinished) {
                    val step = SceneReducer.reduce(mutableState.value, script.scenes[mutableState.value.position])
                    mutableState.value = step.state
                    delay(step.waitMs)
                }
                // Let the last scene's typing indicator or effect end.
                mutableState.value = mutableState.value.copy(typingSender = null)
            } finally {
                mutableIsPlaying.value = false
            }
        }
    }

    /** Pauses playback; [play] resumes from the same position. */
    fun pause() {
        job?.cancel()
        job = null
    }

    /** Plays the script again from the beginning. */
    fun restart() {
        pause()
        mutableState.value = initialState
        play()
    }
}
