package com.avinabadalal.textstories.data.script

import com.avinabadalal.textstories.data.local.ScriptDao
import com.avinabadalal.textstories.data.local.ScriptEntity
import com.avinabadalal.textstories.data.local.SyncState
import com.avinabadalal.textstories.domain.ai.AiConversationRepository
import com.avinabadalal.textstories.domain.auth.AuthRepository
import com.avinabadalal.textstories.domain.script.Script
import com.avinabadalal.textstories.domain.script.ScriptCodec
import com.avinabadalal.textstories.domain.script.ScriptRepository
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map

/** [ScriptRepository] that keeps scripts in the local database and marks changes for upload. */
@Singleton
class DefaultScriptRepository @Inject constructor(
    private val dao: ScriptDao,
    private val authRepository: AuthRepository,
    private val conversations: AiConversationRepository,
) : ScriptRepository {

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun observeScripts(): Flow<List<Script>> = authRepository.currentUser.flatMapLatest { user ->
        if (user == null) emptyFlow()
        else dao.observeAll(user.uid).map { entities -> entities.mapNotNull { it.toScriptOrNull() } }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun observeScript(id: String): Flow<Script?> = authRepository.currentUser.flatMapLatest { user ->
        if (user == null) emptyFlow() else dao.observe(id, user.uid).map { it?.toScriptOrNull() }
    }

    override suspend fun newScript(name: String): Script {
        val user = requireUser()
        return Script(
            id = UUID.randomUUID().toString(),
            name = name,
            createdByName = user.displayName,
            createdByEmail = user.email,
        )
    }

    override suspend fun createScript(name: String): Script = saveScript(newScript(name))

    override suspend fun saveScript(script: Script): Script {
        val stored = script.copy(lastModified = System.currentTimeMillis())
        dao.upsert(
            ScriptEntity(
                id = stored.id,
                ownerUid = requireUser().uid,
                name = stored.name,
                storyName = stored.storyName,
                scriptJson = ScriptCodec.encode(stored),
                lastModified = stored.lastModified,
                syncState = SyncState.PENDING,
            ),
        )
        return stored
    }

    override suspend fun deleteScript(id: String) {
        val uid = requireUser().uid
        val existing = dao.get(id, uid) ?: return
        conversations.clear(id)
        dao.upsert(
            existing.copy(
                isDeleted = true,
                lastModified = System.currentTimeMillis(),
                syncState = SyncState.PENDING,
            ),
        )
    }

    private suspend fun requireUser() = checkNotNull(authRepository.currentUser.first()) { "Not signed in" }

    private fun ScriptEntity.toScriptOrNull(): Script? = runCatching { ScriptCodec.decode(scriptJson) }.getOrNull()
}
