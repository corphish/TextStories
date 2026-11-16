package com.avinabadalal.textstories.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** Whether a locally stored script is in step with the server copy. */
enum class SyncState {
    /** The server holds the same version. */
    SYNCED,

    /** The local version, or its deletion, still has to be uploaded. */
    PENDING,
}

/**
 * Local copy of a script.
 *
 * @property id the script id.
 * @property ownerUid uid of the user who owns the script.
 * @property name chat name, kept as a column for listing without decoding [scriptJson].
 * @property storyName story name, kept as a column for listing.
 * @property scriptJson the whole script as JSON.
 * @property lastModified epoch millis of the last edit; the larger value wins in a sync conflict.
 * @property syncState whether the change still has to be uploaded.
 * @property isDeleted tombstone: the script is deleted locally and the deletion may still have to be uploaded.
 */
@Entity(tableName = "scripts", indices = [Index("ownerUid")])
data class ScriptEntity(
    @PrimaryKey val id: String,
    val ownerUid: String,
    val name: String,
    val storyName: String,
    val scriptJson: String,
    val lastModified: Long,
    val syncState: SyncState,
    val isDeleted: Boolean = false,
)
