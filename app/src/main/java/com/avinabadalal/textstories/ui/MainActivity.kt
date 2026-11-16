package com.avinabadalal.textstories.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import com.avinabadalal.textstories.ui.theme.TextStoriesTheme
import dagger.hilt.android.AndroidEntryPoint

/** Single entry point of the app; hosts the Compose UI. */
@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            TextStoriesTheme {
                Surface { Text("TextStories") }
            }
        }
    }
}
