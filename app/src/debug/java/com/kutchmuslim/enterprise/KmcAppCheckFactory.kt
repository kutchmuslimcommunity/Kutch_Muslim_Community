package com.kutchmuslim.enterprise

import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory

/** Register the generated debug token in Firebase Console; never commit that token. */
internal object KmcAppCheckFactory {
    fun install(check: FirebaseAppCheck) {
        check.installAppCheckProviderFactory(DebugAppCheckProviderFactory.getInstance())
    }
}
