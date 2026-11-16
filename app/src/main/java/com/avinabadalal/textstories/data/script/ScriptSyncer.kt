package com.avinabadalal.textstories.data.script

import android.util.Log
import com.avinabadalal.textstories.data.local.ScriptDao
import com.avinabadalal.textstories.data.local.ScriptEntity
import com.avinabadalal.textstories.data.local.SyncState
import com.avinabadalal.textstories.data.remote.RemoteScript
import com.avinabadalal.textstories.data.remote.ScriptRemoteDataSource
import com.avinabadalal.textstories.domain.ai.AiConversationRepository
import com.avinabadalal.textstories.domain.auth.AuthRepository
import com.avinabadalal.textstories.domain.script.ScriptCodec
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * Keeps the local database and the user's Firestore scripts in step while a user is signed in.
 *
 * Local changes marked pending are uploaded; remote changes are applied locally. When both sides differ,
 * the copy with the larger `lastModified` wins. Deletions travel as tombstones (`isDeleted`), so a script
 * deleted on one device disappears on the others.
 */
@Singleton
class ScriptSyncer @Inject constructor(
    private val dao: ScriptDao,
    private val remote: ScriptRemoteDataSource,
    private val authRepository: AuthRepository,
    private val conversations: AiConversationRepository,
) {
    /** Syncs for as long as the caller's coroutine is active; follows the signed-in user. */
    suspend fun run() {
        authRepository.currentUser.collectLatest { user ->
            if (user != null) syncWithRetry(user.uid)
        }
    }

    private suspend fun syncWithRetry(uid: String) {
        while (true) {
            try {
                coroutineScope {
                    launch { push(uid) }
                    launch { pull(uid) }
                }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (failure: Exception) {
                Log.w(TAG, "Sync failed, retrying", failure)
                delay(RETRY_DELAY_MS)
            }
        }
    }

    private suspend fun push(uid: String) {
        dao.observePending(uid).collectLatest { pending ->
            pending.forEach { entity ->
                remote.upload(uid, entity.toRemote())
                dao.markSynced(entity.id, uid, entity.lastModified)
            }
        }
    }

    private suspend fun pull(uid: String) {
        remote.observeAll(uid).collect { remoteScripts ->
            remoteScripts.forEach { applyRemote(uid, it) }
        }
    }

    private suspend fun applyRemote(uid: String, remoteScript: RemoteScript) {
        val local = dao.get(remoteScript.id, uid)
        // A script deleted on another device loses its conversation here too.
        if (remoteScript.isDeleted) conversations.clear(remoteScript.id)
        when {
            local == null || remoteScript.lastModified > local.lastModified -> {
                // Scripts from a newer app version cannot be decoded here and are left out.
                val script = runCatching { ScriptCodec.decode(remoteScript.scriptJson) }.getOrNull() ?: return
                dao.upsert(
                    ScriptEntity(
                        id = remoteScript.id,
                        ownerUid = uid,
                        name = script.name,
                        storyName = script.storyName,
                        scriptJson = remoteScript.scriptJson,
                        lastModified = remoteScript.lastModified,
                        syncState = SyncState.SYNCED,
                        isDeleted = remoteScript.isDeleted,
                    ),
                )
            }
            remoteScript.lastModified == local.lastModified -> dao.markSynced(local.id, uid, local.lastModified)
        }
    }

    private fun ScriptEntity.toRemote() = RemoteScript(id, scriptJson, lastModified, isDeleted)

    private companion object {
        const val TAG = "ScriptSyncer"
        const val RETRY_DELAY_MS = 30_000L
    }
}
