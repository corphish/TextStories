package com.avinabadalal.textstories.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.avinabadalal.textstories.ui.auth.AuthUiState
import com.avinabadalal.textstories.ui.auth.AuthViewModel
import com.avinabadalal.textstories.ui.auth.LoginScreen
import com.avinabadalal.textstories.ui.navigation.AppNavigation
import com.avinabadalal.textstories.ui.navigation.IncomingContent

/**
 * Root of the UI: shows the login screen until a user is signed in, because login is mandatory.
 * A script in [incoming] is opened once the user is signed in; [onIncomingHandled] then clears it.
 */
@Composable
fun AppRoot(
    incoming: IncomingContent?,
    onIncomingHandled: () -> Unit,
    authViewModel: AuthViewModel = hiltViewModel(),
) {
    val state by authViewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    when (val current = state) {
        AuthUiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        is AuthUiState.SignedOut -> LoginScreen(
            isSigningIn = current.isSigningIn,
            error = current.error,
            onSignInClick = { authViewModel.signIn(context) },
        )
        is AuthUiState.SignedIn -> AppNavigation(onSignOut = authViewModel::signOut, incoming = incoming, onIncomingHandled = onIncomingHandled)
    }
}
