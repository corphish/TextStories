package com.avinabadalal.textstories.domain.auth

import android.content.Context
import kotlinx.coroutines.flow.Flow

/** Authentication of the app user. Login is mandatory. */
interface AuthRepository {

    /** Emits the signed-in user, or null when signed out. */
    val currentUser: Flow<User?>

    /**
     * Runs the Google sign-in flow and signs the user in.
     *
     * @param activityContext an Activity context used to show the account chooser.
     * @return the signed-in user, or a failure if the user cancelled or sign-in failed.
     */
    suspend fun signIn(activityContext: Context): Result<User>

    /** Signs the current user out. */
    suspend fun signOut()
}
