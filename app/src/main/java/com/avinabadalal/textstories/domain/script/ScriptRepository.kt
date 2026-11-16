package com.avinabadalal.textstories.domain.script

import kotlinx.coroutines.flow.Flow

/** Stores the signed-in user's scripts. The local database is the source of truth the UI observes. */
interface ScriptRepository {

    /** Emits the user's scripts, most recently modified first; empty while signed out. */
    fun observeScripts(): Flow<List<Script>>

    /** Emits the script with [id], or null if it does not exist or was deleted. */
    fun observeScript(id: String): Flow<Script?>

    /** Returns a new empty script named [name], authored by the signed-in user, without storing it. */
    suspend fun newScript(name: String): Script

    /** Creates, stores and returns a new empty script named [name], authored by the signed-in user. */
    suspend fun createScript(name: String): Script

    /** Stores [script], stamping [Script.lastModified] with the current time, and returns the stored script. */
    suspend fun saveScript(script: Script): Script

    /** Deletes the script with [id]. */
    suspend fun deleteScript(id: String)
}
