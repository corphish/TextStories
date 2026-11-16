package com.avinabadalal.textstories.ui.auth

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.avinabadalal.textstories.R

/**
 * Login screen shown while signed out.
 *
 * @param isSigningIn whether the sign-in flow is running.
 * @param error the last sign-in failure, shown verbatim, or null.
 * @param onSignInClick starts the sign-in flow.
 */
@Composable
fun LoginScreen(
    isSigningIn: Boolean,
    error: String?,
    onSignInClick: () -> Unit,
) {
    Scaffold { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(stringResource(R.string.login_title), style = MaterialTheme.typography.headlineMedium)
            Text(stringResource(R.string.login_subtitle), style = MaterialTheme.typography.bodyLarge)
            if (isSigningIn) {
                CircularProgressIndicator()
            } else {
                Button(onClick = onSignInClick) { Text(stringResource(R.string.login_button)) }
            }
            if (error != null) {
                Text(
                    stringResource(R.string.login_error, error),
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }
}
