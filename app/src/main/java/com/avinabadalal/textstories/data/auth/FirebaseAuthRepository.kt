package com.avinabadalal.textstories.data.auth

import android.content.Context
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import com.avinabadalal.textstories.R
import com.avinabadalal.textstories.domain.auth.AuthRepository
import com.avinabadalal.textstories.domain.auth.User
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

/** [AuthRepository] backed by Credential Manager (Google sign-in) and Firebase Authentication. */
@Singleton
class FirebaseAuthRepository @Inject constructor(
    private val firebaseAuth: FirebaseAuth,
) : AuthRepository {

    override val currentUser: Flow<User?> = callbackFlow {
        val listener = FirebaseAuth.AuthStateListener { trySend(it.currentUser?.toUser()) }
        firebaseAuth.addAuthStateListener(listener)
        awaitClose { firebaseAuth.removeAuthStateListener(listener) }
    }

    override suspend fun signIn(activityContext: Context): Result<User> = runCatching {
        val googleIdOption = GetGoogleIdOption.Builder()
            .setServerClientId(activityContext.getString(R.string.default_web_client_id))
            .setFilterByAuthorizedAccounts(false)
            .build()
        val request = GetCredentialRequest.Builder().addCredentialOption(googleIdOption).build()
        val credential = CredentialManager.create(activityContext)
            .getCredential(activityContext, request)
            .credential
        require(
            credential is CustomCredential &&
                credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL,
        ) { "Unexpected credential type" }
        val idToken = GoogleIdTokenCredential.createFrom(credential.data).idToken
        val result = firebaseAuth.signInWithCredential(GoogleAuthProvider.getCredential(idToken, null)).await()
        checkNotNull(result.user) { "Sign-in returned no user" }.toUser()
    }

    override suspend fun signOut() {
        firebaseAuth.signOut()
        // Clear the cached credential state so the account chooser is shown again on next sign-in.
        // Credential Manager needs a context, so use the application context held by FirebaseAuth's app.
        CredentialManager.create(firebaseAuth.app.applicationContext)
            .clearCredentialState(ClearCredentialStateRequest())
    }

    private fun FirebaseUser.toUser() = User(
        uid = uid,
        displayName = displayName.orEmpty(),
        email = email.orEmpty(),
    )
}
