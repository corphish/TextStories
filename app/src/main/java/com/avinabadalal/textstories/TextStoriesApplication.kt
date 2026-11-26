package com.avinabadalal.textstories

import android.app.Application
import com.avinabadalal.textstories.data.ai.AiSettings
import com.avinabadalal.textstories.data.script.ScriptSyncer
import com.avinabadalal.textstories.domain.ai.AiStatusProvider
import com.google.firebase.Firebase
import com.google.firebase.appcheck.appCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.initialize
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Application entry point; hosts the Hilt dependency graph, initializes Firebase, starts script sync, loads Remote Config and
 * downloads the on-device AI model.
 *
 * App Check uses the debug provider: the app is not distributed through Google Play, so Play Integrity
 * cannot attest it. The debug token printed in Logcat must be registered in the Firebase console. The `demo` build type
 * instead embeds a fixed token (string resource `firebase_app_check_debug_token`), so one registered token covers every install.
 */
@HiltAndroidApp
class TextStoriesApplication : Application() {

    @Inject
    lateinit var scriptSyncer: ScriptSyncer

    @Inject
    lateinit var aiStatusProvider: AiStatusProvider

    @Inject
    lateinit var aiSettings: AiSettings

    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onCreate() {
        super.onCreate()
        Firebase.initialize(this)
        Firebase.appCheck.installAppCheckProviderFactory(DebugAppCheckProviderFactory.getInstance())
        applicationScope.launch { scriptSyncer.run() }
        applicationScope.launch { aiSettings.refresh() }
        applicationScope.launch { aiStatusProvider.downloadOnDeviceModel() }
    }
}
