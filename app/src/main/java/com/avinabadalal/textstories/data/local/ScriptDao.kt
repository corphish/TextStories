package com.avinabadalal.textstories.data.local

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

/** Database access for [ScriptEntity]. */
@Dao
interface ScriptDao {

    /** Emits the owner's scripts that are not deleted, most recently modified first. */
    @Query("SELECT * FROM scripts WHERE ownerUid = :ownerUid AND isDeleted = 0 ORDER BY lastModified DESC")
    fun observeAll(ownerUid: String): Flow<List<ScriptEntity>>

    /** Emits the script with [id] while it exists and is not deleted, otherwise null. */
    @Query("SELECT * FROM scripts WHERE id = :id AND ownerUid = :ownerUid AND isDeleted = 0")
    fun observe(id: String, ownerUid: String): Flow<ScriptEntity?>

    /** Returns the script with [id], including tombstones, or null. */
    @Query("SELECT * FROM scripts WHERE id = :id AND ownerUid = :ownerUid")
    suspend fun get(id: String, ownerUid: String): ScriptEntity?

    /** Emits every script, including tombstones, whose changes are not uploaded yet. */
    @Query("SELECT * FROM scripts WHERE ownerUid = :ownerUid AND syncState = 'PENDING'")
    fun observePending(ownerUid: String): Flow<List<ScriptEntity>>

    /**
     * Marks a script as uploaded, but only if it was not edited since [lastModified] was read,
     * so that an edit made during the upload stays pending.
     */
    @Query("UPDATE scripts SET syncState = 'SYNCED' WHERE id = :id AND ownerUid = :ownerUid AND lastModified = :lastModified")
    suspend fun markSynced(id: String, ownerUid: String, lastModified: Long)

    /** Returns every script of the owner, including tombstones. */
    @Query("SELECT * FROM scripts WHERE ownerUid = :ownerUid")
    suspend fun getAll(ownerUid: String): List<ScriptEntity>

    /** Inserts or replaces [script]. */
    @Upsert
    suspend fun upsert(script: ScriptEntity)

    /** Removes the script row for good, e.g. once its deletion is uploaded. */
    @Query("DELETE FROM scripts WHERE id = :id AND ownerUid = :ownerUid")
    suspend fun deletePermanently(id: String, ownerUid: String)
}
