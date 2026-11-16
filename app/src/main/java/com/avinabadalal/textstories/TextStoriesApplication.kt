package com.avinabadalal.textstories

import android.app.Application
import com.avinabadalal.textstories.firebase.AppCheckSetup
import com.google.firebase.Firebase
import com.google.firebase.appcheck.appCheck
import com.google.firebase.initialize
import dagger.hilt.android.HiltAndroidApp

/** Application entry point; hosts the Hilt dependency graph and initializes Firebase App Check. */
@HiltAndroidApp
class TextStoriesApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        Firebase.initialize(this)
        Firebase.appCheck.installAppCheckProviderFactory(AppCheckSetup.providerFactory())
    }
}
