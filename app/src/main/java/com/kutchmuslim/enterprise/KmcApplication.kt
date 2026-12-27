package com.kutchmuslim.enterprise

import android.app.Application
import android.os.SystemClock
import android.util.Log
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.appcheck.FirebaseAppCheck
import com.kutchmuslim.enterprise.core.authentication.RECOVERY_FIREBASE_APP_NAME
import com.kutchmuslim.enterprise.features.admin.ADMIN_OTP_FIREBASE_APP_NAME
import com.kutchmuslim.enterprise.features.profile.ProfileSaveWork
import com.kutchmuslim.enterprise.features.shared.OptionalCachePressure

/** Installed before authentication and callables: Flutter legacy functions enforce App Check. */
class KmcApplication : Application() {
    override fun onCreate() {
        val started = SystemClock.elapsedRealtime()
        super.onCreate()
        FirebaseApp.initializeApp(this)
        KmcAppCheckFactory.install(FirebaseAppCheck.getInstance())
        ProfileSaveWork.install(this)
        com.kutchmuslim.enterprise.features.publish.PublicationDraftStore.install(this)
        com.kutchmuslim.enterprise.features.publish.PublicationSyncWork.install(this)
        Log.i("KMCStartup", "application_init_ms=${SystemClock.elapsedRealtime() - started}")
    }

    private val optionalStartupScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val indexingStarted = AtomicBoolean(false)

    /** Optional local index setup, only after first authorized Home draw. */
    internal fun enableFirestoreIndexingAfterHome() {
        if (!indexingStarted.compareAndSet(false, true)) return
        optionalStartupScope.launch {
            runCatching {
                FirebaseFirestore.getInstance().persistentCacheIndexManager
                    ?.enableIndexAutoCreation()
            }.onFailure {
                indexingStarted.set(false)
                Log.w("KMCStartup", "Deferred local index setup unavailable")
            }
        }
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        OptionalCachePressure.onPressure(level)
    }

    @Suppress("DEPRECATION")
    override fun onLowMemory() {
        super.onLowMemory()
        OptionalCachePressure.onPressure(80)
    }

    companion object {
        // Named Firebase apps are not used by normal startup. Configure each once,
        // and clear any abandoned credential BEFORE exposing it to its consumer.
        private val recovery by lazy {
            val primary = FirebaseApp.getInstance()
            val recoveryApp = FirebaseApp.initializeApp(
                primary.applicationContext, primary.options, RECOVERY_FIREBASE_APP_NAME
            )
            KmcAppCheckFactory.install(FirebaseAppCheck.getInstance(recoveryApp))
            FirebaseAuth.getInstance(recoveryApp).signOut()
            recoveryApp
        }
        private val adminOtp by lazy {
            val primary = FirebaseApp.getInstance()
            val adminOtpApp = FirebaseApp.initializeApp(
                primary.applicationContext, primary.options, ADMIN_OTP_FIREBASE_APP_NAME
            )
            KmcAppCheckFactory.install(FirebaseAppCheck.getInstance(adminOtpApp))
            FirebaseAuth.getInstance(adminOtpApp).signOut()
            adminOtpApp
        }

        internal fun ensureRecoveryApp(): FirebaseApp = recovery
        internal fun ensureAdminOtpApp(): FirebaseApp = adminOtp
    }
}
