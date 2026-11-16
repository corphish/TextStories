package com.avinabadalal.textstories.domain.script

/**
 * Immutable undo/redo history of script snapshots.
 *
 * @property present the current script.
 * @property past earlier snapshots, oldest first.
 * @property future snapshots undone and available to redo, the next one to redo last.
 */
data class ScriptHistory(
    val present: Script,
    val past: List<Script> = emptyList(),
    val future: List<Script> = emptyList(),
) {
    val canUndo: Boolean get() = past.isNotEmpty()
    val canRedo: Boolean get() = future.isNotEmpty()

    /** Records [script] as the new present and clears the redo stack; the oldest snapshots beyond [MAX_SNAPSHOTS] are dropped. */
    fun push(script: Script): ScriptHistory =
        if (script == present) this
        else ScriptHistory(script, (past + present).takeLast(MAX_SNAPSHOTS), emptyList())

    /** Steps back to the previous snapshot; returns this history unchanged if there is none. */
    fun undo(): ScriptHistory =
        if (!canUndo) this else ScriptHistory(past.last(), past.dropLast(1), future + present)

    /** Steps forward to the snapshot that was undone last; returns this history unchanged if there is none. */
    fun redo(): ScriptHistory =
        if (!canRedo) this else ScriptHistory(future.last(), past + present, future.dropLast(1))

    companion object {
        /** Maximum number of undoable snapshots kept. */
        const val MAX_SNAPSHOTS = 100
    }
}
