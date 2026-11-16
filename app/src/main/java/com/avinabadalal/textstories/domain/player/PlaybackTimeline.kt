package com.avinabadalal.textstories.domain.player

import com.avinabadalal.textstories.domain.script.Scene
import com.avinabadalal.textstories.domain.script.Script

/**
 * One scene of a [PlaybackTimeline]: [scene] starts at [startMs], leaves the chat in [state], and the next scene
 * starts at [endMs].
 */
data class TimelineStep(val index: Int, val scene: Scene, val startMs: Long, val endMs: Long, val state: PlaybackState)

/**
 * The whole playback of a script laid out in time, using the same rules and waits as the live player
 * ([SceneReducer]), so an exported video has exactly the timing of the player.
 *
 * The chat is empty for [INTRO_MS] first, and the last state is held for [OUTRO_MS] at the end.
 */
class PlaybackTimeline(script: Script) {

    val steps: List<TimelineStep>

    /** Total length of the playback, including the intro and the final hold. */
    val totalMs: Long

    init {
        var state = PlaybackState(total = script.scenes.size)
        var time = INTRO_MS
        steps = script.scenes.mapIndexed { index, scene ->
            val step = SceneReducer.reduce(state, scene)
            TimelineStep(index, scene, time, time + step.waitMs, step.state).also {
                state = step.state
                time += step.waitMs
            }
        }
        totalMs = time + OUTRO_MS
    }

    /** The step that is current at [timeMs], or null while the intro is still running. */
    fun stepAt(timeMs: Long): TimelineStep? {
        var low = 0
        var high = steps.lastIndex
        var found: TimelineStep? = null
        while (low <= high) {
            val mid = (low + high) ushr 1
            if (steps[mid].startMs <= timeMs) {
                found = steps[mid]
                low = mid + 1
            } else {
                high = mid - 1
            }
        }
        return found
    }

    companion object {
        /** Empty chat shown before the first scene. */
        const val INTRO_MS = 600L

        /** The finished chat is held this long at the end. */
        const val OUTRO_MS = 2_000L
    }
}
