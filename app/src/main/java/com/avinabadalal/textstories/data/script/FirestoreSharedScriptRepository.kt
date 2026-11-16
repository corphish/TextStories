package com.avinabadalal.textstories.data.script

import com.avinabadalal.textstories.domain.auth.AuthRepository
import com.avinabadalal.textstories.domain.script.Script
import com.avinabadalal.textstories.domain.script.ScriptCodec
import com.avinabadalal.textstories.domain.script.SharedScriptRepository
import com.avinabadalal.textstories.domain.script.forSharing
import com.google.firebase.firestore.FirebaseFirestore
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.tasks.await

/** [SharedScriptRepository] that keeps published scripts in the top-level Firestore collection `sharedScripts`. */
@Singleton
class FirestoreSharedScriptRepository @Inject constructor(
    private val firestore: FirebaseFirestore,
    private val authRepository: AuthRepository,
) : SharedScriptRepository {

    private val sharedScripts get() = firestore.collection("sharedScripts")

    override suspend fun publish(script: Script, includeEmail: Boolean): String {
        val user = checkNotNull(authRepository.currentUser.first()) { "Not signed in" }
        sharedScripts.document(script.id).set(
            mapOf(
                "scriptJson" to ScriptCodec.encode(script.forSharing(includeEmail)),
                "ownerUid" to user.uid,
                "lastModified" to script.lastModified,
            ),
        ).await()
        return script.id
    }

    override suspend fun fetch(shareId: String): Script? {
        val document = sharedScripts.document(shareId).get().await()
        return document.getString("scriptJson")?.let(ScriptCodec::decode)
    }
}
