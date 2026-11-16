package com.avinabadalal.textstories.ui

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.avinabadalal.textstories.ui.navigation.IncomingContent
import com.avinabadalal.textstories.ui.navigation.toIncomingContent
import com.avinabadalal.textstories.ui.theme.TextStoriesTheme
import dagger.hilt.android.AndroidEntryPoint

/** Single entry point of the app; hosts the Compose UI and receives scripts opened from other apps. */
@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    private var incoming by mutableStateOf<IncomingContent?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) incoming = intent.toIncomingContent()
        setContent {
            TextStoriesTheme {
                AppRoot(incoming = incoming, onIncomingHandled = { incoming = null })
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        incoming = intent.toIncomingContent()
    }
}
