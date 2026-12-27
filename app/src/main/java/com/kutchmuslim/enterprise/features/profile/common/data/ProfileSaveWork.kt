package com.kutchmuslim.enterprise.features.profile

import android.content.Context
import android.os.Build
import android.util.Log
import androidx.work.*
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import java.util.concurrent.TimeUnit

/** Owns durable scheduling, never includes Profile fields or raw UID in WorkManager Data. */
internal object ProfileSaveWork {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    internal val gate = Mutex()
    private fun name(uid: String, token: String) = "kmc.profile.save.${PrivateProfileSaveOutbox.accountKey(uid)}.$token"

    fun install(context: Context) {
        val app = context.applicationContext
        FirebaseAuth.getInstance().addAuthStateListener { auth ->
            val uid = auth.currentUser?.uid ?: return@addAuthStateListener
            scope.launch {
                try {
                    val pending = PrivateProfileSaveOutbox.read(app, uid) ?: return@launch
                    restoreNow(app, uid, pending.token)
                } catch (e: CancellationException) { throw e }
                catch (_: Exception) { Log.w("KMCProfileSync", "Could not recover pending work") }
            }
        }
    }

    fun enqueuePersisted(context: Context, uid: String, token: String) {
        val app = context.applicationContext
        scope.launch {
            try { enqueueNow(app, uid, token) }
            catch (e: CancellationException) { throw e }
            catch (_: Exception) { Log.w("KMCProfileSync", "Could not schedule pending work") }
        }
    }

    fun restore(context: Context, uid: String, token: String) {
        val app = context.applicationContext
        scope.launch {
            try { restoreNow(app, uid, token) }
            catch (e: CancellationException) { throw e }
            catch (_: Exception) { Log.w("KMCProfileSync", "Could not recover pending work") }
        }
    }

    private fun restoreNow(context: Context, uid: String, token: String) {
        if (FirebaseAuth.getInstance().currentUser?.uid != uid) return
        val infos = WorkManager.getInstance(context).getWorkInfosForUniqueWork(name(uid, token)).get()
        if (infos.any { !it.state.isFinished }) return
        if (infos.isEmpty() || infos.any { it.state == WorkInfo.State.CANCELLED || it.outputData.getString("status") == "account" })
            enqueueNow(context, uid, token)
    }

    private fun enqueueNow(context: Context, uid: String, token: String) {
        if (FirebaseAuth.getInstance().currentUser?.uid != uid) return
        val builder = OneTimeWorkRequestBuilder<ProfileSaveWorker>()
            .setInputData(workDataOf("account" to PrivateProfileSaveOutbox.accountKey(uid), "token" to token))
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
        // Android < 12 expedited work requires a foreground notification; use normal work there.
        if (Build.VERSION.SDK_INT >= 31) builder.setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
        WorkManager.getInstance(context).enqueueUniqueWork(name(uid, token), ExistingWorkPolicy.KEEP, builder.build()).result.get()
    }

    fun observe(context: Context, uid: String, token: String) =
        WorkManager.getInstance(context).getWorkInfosForUniqueWorkFlow(name(uid, token))

    /** Never discard while a worker holds the send gate; a previous ambiguous send cannot be undone. */
    fun discardIfIdle(context: Context, uid: String, token: String): Boolean {
        if (!gate.tryLock()) return false
        try {
            if (FirebaseAuth.getInstance().currentUser?.uid != uid) return false
            if (PrivateProfileSaveOutbox.read(context, uid)?.token != token) return false
            PrivateProfileSaveOutbox.remove(context, uid, token)
            return true
        } finally { gate.unlock() }
    }
}
