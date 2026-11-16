package com.avinabadalal.textstories.ui.auth

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.avinabadalal.textstories.domain.auth.AuthRepository
import com.avinabadalal.textstories.domain.auth.User
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** What the auth gate shows. */
sealed interface AuthUiState {
    /** The auth state is not known yet. */
    data object Loading : AuthUiState

    /** Nobody is signed in; [isSigningIn] is true while the sign-in flow runs, [error] is the last failure. */
    data class SignedOut(val isSigningIn: Boolean = false, val error: String? = null) : AuthUiState

    /** [user] is signed in. */
    data class SignedIn(val user: User) : AuthUiState
}

/** Drives the mandatory login gate. */
@HiltViewModel
class AuthViewModel @Inject constructor(
    private val authRepository: AuthRepository,
) : ViewModel() {

    private val signInProgress = MutableStateFlow(SignInProgress())

    val uiState: StateFlow<AuthUiState> = combine(authRepository.currentUser, signInProgress) { user, progress ->
        if (user != null) AuthUiState.SignedIn(user) else AuthUiState.SignedOut(progress.isSigningIn, progress.error)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AuthUiState.Loading)

    /** Starts the Google sign-in flow; [activityContext] must be an Activity context. */
    fun signIn(activityContext: Context) {
        if (signInProgress.value.isSigningIn) return
        signInProgress.value = SignInProgress(isSigningIn = true)
        viewModelScope.launch {
            val result = authRepository.signIn(activityContext)
            signInProgress.update { SignInProgress(error = result.exceptionOrNull()?.let { it.message ?: it.toString() }) }
        }
    }

    /** Signs the user out. */
    fun signOut() {
        viewModelScope.launch { authRepository.signOut() }
    }

    private data class SignInProgress(val isSigningIn: Boolean = false, val error: String? = null)
}
