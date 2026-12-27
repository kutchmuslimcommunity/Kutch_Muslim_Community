package com.kutchmuslim.enterprise

import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.playintegrity.PlayIntegrityAppCheckProviderFactory

/** Production integrity requires registered app signing certificate / Play Integrity setup. */
internal object KmcAppCheckFactory {
    fun install(check: FirebaseAppCheck) {
        check.installAppCheckProviderFactory(PlayIntegrityAppCheckProviderFactory.getInstance())
    }
}
