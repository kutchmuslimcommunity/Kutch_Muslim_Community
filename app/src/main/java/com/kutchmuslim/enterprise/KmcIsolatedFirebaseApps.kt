package com.kutchmuslim.enterprise

import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.auth.FirebaseAuth
import com.kutchmuslim.enterprise.core.authentication.RECOVERY_FIREBASE_APP_NAME
import com.kutchmuslim.enterprise.features.admin.ADMIN_OTP_FIREBASE_APP_NAME

/** Lazy isolated authentication apps. App Check and orphan cleanup precede use. */
internal object KmcIsolatedFirebaseApps {
    private val recoveryApp: FirebaseApp by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        val primary = FirebaseApp.getInstance()
        val recoveryApp = FirebaseApp.initializeApp(primary.applicationContext, primary.options, RECOVERY_FIREBASE_APP_NAME)
        KmcAppCheckFactory.install(FirebaseAppCheck.getInstance(recoveryApp))
        FirebaseAuth.getInstance(recoveryApp).signOut()
        recoveryApp
    }
    private val adminOtpApp: FirebaseApp by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        val primary = FirebaseApp.getInstance()
        val adminOtpApp = FirebaseApp.initializeApp(primary.applicationContext, primary.options, ADMIN_OTP_FIREBASE_APP_NAME)
        KmcAppCheckFactory.install(FirebaseAppCheck.getInstance(adminOtpApp))
        FirebaseAuth.getInstance(adminOtpApp).signOut()
        adminOtpApp
    }
    fun prepareRecovery() { recoveryApp }
    fun adminAuth(): FirebaseAuth = FirebaseAuth.getInstance(adminOtpApp)
}
