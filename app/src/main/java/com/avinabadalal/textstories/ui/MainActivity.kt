package com.avinabadalal.textstories.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.avinabadalal.textstories.ui.theme.TextStoriesTheme
import dagger.hilt.android.AndroidEntryPoint

/** Single entry point of the app; hosts the Compose UI. */
@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            TextStoriesTheme { AppRoot() }
        }
    }
}
