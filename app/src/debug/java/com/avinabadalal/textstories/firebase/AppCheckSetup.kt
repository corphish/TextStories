package com.avinabadalal.textstories.firebase

import com.google.firebase.appcheck.AppCheckProviderFactory
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory

/** Debug builds attest with the App Check debug provider, whose token must be registered in the Firebase console. */
internal object AppCheckSetup {
    fun providerFactory(): AppCheckProviderFactory = DebugAppCheckProviderFactory.getInstance()
}
