package com.avinabadalal.textstories

import android.app.Application
import com.google.firebase.Firebase
import com.google.firebase.appcheck.appCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.initialize
import dagger.hilt.android.HiltAndroidApp

/**
 * Application entry point; hosts the Hilt dependency graph and initializes Firebase.
 *
 * App Check uses the debug provider: the app is not distributed through Google Play, so Play Integrity
 * cannot attest it. The debug token printed in Logcat must be registered in the Firebase console.
 */
@HiltAndroidApp
class TextStoriesApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        Firebase.initialize(this)
        Firebase.appCheck.installAppCheckProviderFactory(DebugAppCheckProviderFactory.getInstance())
    }
}
