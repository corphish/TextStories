package com.avinabadalal.textstories.data.remote

import com.google.firebase.firestore.FirebaseFirestore
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

/**
 * A script as stored in Firestore.
 *
 * @property id the script id, also the document id.
 * @property scriptJson the whole script as JSON.
 * @property lastModified epoch millis of the last edit.
 * @property isDeleted tombstone: the script was deleted and other devices must delete their copy.
 */
data class RemoteScript(
    val id: String,
    val scriptJson: String,
    val lastModified: Long,
    val isDeleted: Boolean,
)

/** Reads and writes a user's private scripts at `users/{uid}/scripts/{scriptId}` in Firestore. */
@Singleton
class ScriptRemoteDataSource @Inject constructor(
    private val firestore: FirebaseFirestore,
) {
    private fun scripts(uid: String) = firestore.collection("users").document(uid).collection("scripts")

    /** Emits all of the user's remote scripts, including tombstones, whenever any of them changes. */
    fun observeAll(uid: String): Flow<List<RemoteScript>> = callbackFlow {
        val registration = scripts(uid).addSnapshotListener { snapshot, error ->
            if (error != null) {
                close(error)
                return@addSnapshotListener
            }
            trySend(snapshot?.documents.orEmpty().mapNotNull { document ->
                RemoteScript(
                    id = document.id,
                    scriptJson = document.getString(FIELD_SCRIPT_JSON) ?: return@mapNotNull null,
                    lastModified = document.getLong(FIELD_LAST_MODIFIED) ?: 0L,
                    isDeleted = document.getBoolean(FIELD_IS_DELETED) ?: false,
                )
            })
        }
        awaitClose { registration.remove() }
    }

    /** Writes [script] to the user's private scripts, replacing any previous version. */
    suspend fun upload(uid: String, script: RemoteScript) {
        scripts(uid).document(script.id).set(
            mapOf(
                FIELD_SCRIPT_JSON to script.scriptJson,
                FIELD_LAST_MODIFIED to script.lastModified,
                FIELD_IS_DELETED to script.isDeleted,
            ),
        ).await()
    }

    private companion object {
        const val FIELD_SCRIPT_JSON = "scriptJson"
        const val FIELD_LAST_MODIFIED = "lastModified"
        const val FIELD_IS_DELETED = "isDeleted"
    }
}
