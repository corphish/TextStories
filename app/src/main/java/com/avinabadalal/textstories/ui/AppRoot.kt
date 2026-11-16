package com.avinabadalal.textstories.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.avinabadalal.textstories.R
import com.avinabadalal.textstories.ui.auth.AuthUiState
import com.avinabadalal.textstories.ui.auth.AuthViewModel
import com.avinabadalal.textstories.ui.auth.LoginScreen

/** Root of the UI: shows the login screen until a user is signed in, because login is mandatory. */
@Composable
fun AppRoot(authViewModel: AuthViewModel = hiltViewModel()) {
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
        is AuthUiState.SignedIn -> Scaffold { padding ->
            Column(
                modifier = Modifier.fillMaxSize().padding(padding).padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(stringResource(R.string.signed_in_as, current.user.email))
                Button(onClick = authViewModel::signOut) { Text(stringResource(R.string.sign_out)) }
            }
        }
    }
}
