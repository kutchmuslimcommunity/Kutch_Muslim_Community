package com.kutchmuslim.enterprise.features.publish

import android.content.Context
import androidx.work.*
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.TimeUnit

internal object PublicationSyncWork {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    internal val gate = Mutex()
    private val generation = java.util.concurrent.atomic.AtomicLong(0)
    @Volatile private var observedUid: String? = null
    @Volatile private var revokedUid: String? = null
    @Volatile private var revocations: android.content.SharedPreferences? = null
    private fun revoked(uid: String) = revokedUid == uid || revocations?.getBoolean(PublicationDraftVault.accountKey(uid),false) == true
    internal fun validAuth(uid: String,lease: Long) = session() == lease && PublicationRepository.isOwner(uid)
    private val epochs = kotlinx.coroutines.flow.MutableStateFlow(0L)
    internal val sessionChanges: kotlinx.coroutines.flow.StateFlow<Long> = epochs
    private fun advance(): Long = generation.incrementAndGet().also { epochs.value = it }
    internal fun session(): Long = generation.get()
    internal fun valid(uid: String, lease: Long): Boolean = validAuth(uid,lease) && !revoked(uid)
    fun install(context: Context) {
        val app = context.applicationContext
        revocations = app.getSharedPreferences("kmc_publish_revocations_v1",Context.MODE_PRIVATE)
        FirebaseAuth.getInstance().addAuthStateListener { auth ->
            val current = auth.currentUser?.uid
            if (observedUid != current) { observedUid = current; revokedUid = null; advance() }
            val uid = current ?: return@addAuthStateListener
            val lease = session()
            if (revoked(uid)) { scheduleRecheck(app,uid); return@addAuthStateListener }
            scope.launch {
                for (kind in PublicationOfflineStore.kinds) {
                    try { if (valid(uid,lease)) PublicationOfflineStore.pendingIds(app, uid, kind).forEach { if (valid(uid,lease)) schedule(app, uid, kind, it) } }
                    catch (e: CancellationException) { throw e }
                    catch (_: Exception) { android.util.Log.w("KMCPublish", "Queued work recovery unavailable") }
                }
            }
        }
    }
    internal suspend fun revoke(context: Context,uid: String,lease: Long) {
        if (!valid(uid,lease)) return
        revokedUid = uid
        val revokedLease = advance()
        // Persist the deny marker before removing keys; a crash cannot reopen the revoked cache.
        try {
            withContext(Dispatchers.IO) { check(revocations?.edit()?.putBoolean(PublicationDraftVault.accountKey(uid),true)?.commit() == true) }
        } finally {
            PublicationDraftStore.clearRevoked(context,uid) { session() == revokedLease && revoked(uid) }
        }
        scheduleRecheck(context,uid)
    }
    internal fun canAccess(uid: String) = !revoked(uid) && PublicationRepository.isOwner(uid)
    private fun scheduleRecheck(context: Context,uid: String) {
        if (!PublicationRepository.isOwner(uid)) return
        val account = PublicationDraftVault.accountKey(uid)
        val work = OneTimeWorkRequestBuilder<PublicationReauthorizationWorker>()
            .setInputData(workDataOf("account" to account))
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL,30,TimeUnit.SECONDS).build()
        WorkManager.getInstance(context).enqueueUniqueWork("kmc.publish.reauthorize.$account",ExistingWorkPolicy.KEEP,work)
    }
    internal suspend fun reauthorize(context: Context,uid: String,lease: Long): Boolean {
        if (!validAuth(uid,lease) || !revoked(uid)) return false
        // Verify active status with the server before allowing new data. Remove any leftover old key first.
        PublicationSyncTransport.authorizePhotos(uid,"job") { validAuth(uid,lease) }
        PublicationDraftStore.clearRevoked(context,uid) { validAuth(uid,lease) && revoked(uid) }
        if (!validAuth(uid,lease)) return false
        withContext(Dispatchers.IO) { check(revocations?.edit()?.remove(PublicationDraftVault.accountKey(uid))?.commit() == true) }
        if (revokedUid == uid) revokedUid = null
        advance()
        PublicationOfflineStore.kinds.forEach { request(context,uid,it) }
        return true
    }
    fun request(context: Context, uid: String, kind: String) {
        val app = context.applicationContext
        if (revoked(uid)) { scheduleRecheck(app,uid); return }
        scope.launch {
            try {
                val pending = PublicationOfflineStore.pendingIds(app, uid, kind)
                pending.forEach { schedule(app,uid,kind,it) }
                schedule(app,uid,kind,"history")
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { android.util.Log.w("KMCPublish", "Publication work scheduling unavailable") }
        }
    }
    private fun schedule(context: Context, uid: String, kind: String, token: String) {
        if (!canAccess(uid)) return
        val account = PublicationDraftVault.accountKey(uid)
        val request = OneTimeWorkRequestBuilder<PublicationSyncWorker>()
            .setInputData(workDataOf("account" to account, "kind" to kind, "token" to token))
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS).build()
        WorkManager.getInstance(context).enqueueUniqueWork("kmc.publish.$account.$kind.$token", ExistingWorkPolicy.KEEP, request).result.get()
    }
}

class PublicationSyncWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result = PublicationSyncWork.gate.withLock {
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return@withLock Result.success()
        val kind = inputData.getString("kind") ?: return@withLock Result.failure()
        val token = inputData.getString("token") ?: return@withLock Result.failure()
        if (PublicationDraftVault.accountKey(uid) != inputData.getString("account") || kind !in PublicationOfflineStore.kinds) return@withLock Result.success()
        val lease = PublicationSyncWork.session()
        fun allowed() = PublicationSyncWork.valid(uid, lease)
        try {
            val queued = if (token == "history") null else PublicationOfflineStore.pending(applicationContext, uid, kind, token)
            if (token != "history" && (queued == null || queued.id != token || queued.attention)) return@withLock Result.success()
            if (!allowed()) return@withLock Result.success()
            val acknowledgedId = queued?.let { PublicationSyncTransport.submit(uid, it, ::allowed) }
            val prior = PublicationOfflineStore.cursor(applicationContext,uid,kind)
            val batch = PublicationSyncTransport.historyBatch(uid,kind,prior,::allowed)
            if (!allowed()) return@withLock Result.success()
            val complete = PublicationOfflineStore.applyBatch(applicationContext,uid,kind,batch,queued,acknowledgedId,::allowed)
            if (batch.more) {
                // A history task must continue even when this request has already been acknowledged.
                if (complete && queued != null) PublicationSyncWork.request(applicationContext,uid,kind)
                if (queued == null || !complete) return@withLock Result.retry()
            }
            if (!complete) return@withLock Result.retry()
            PublicationPhotoCache.request(applicationContext,uid,kind)
            Result.success()
        } catch (e: CancellationException) { throw e }
        catch (e: Exception) {
            if (!allowed()) return@withLock Result.success()
            if (e is com.google.firebase.functions.FirebaseFunctionsException &&
                e.code == com.google.firebase.functions.FirebaseFunctionsException.Code.PERMISSION_DENIED && e.message == "Active member required.") {
                PublicationSyncWork.revoke(applicationContext,uid,lease)
                return@withLock Result.failure()
            }
            if (PublicationSyncTransport.requiresAttention(e)) {
                if (token != "history") PublicationOfflineStore.attention(applicationContext, uid, kind, token)
                Result.failure()
            } else Result.retry()
        }
    }
}

class PublicationReauthorizationWorker(context: Context,params: WorkerParameters) : CoroutineWorker(context,params) {
    override suspend fun doWork(): Result = PublicationSyncWork.gate.withLock {
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return@withLock Result.success()
        if (PublicationDraftVault.accountKey(uid) != inputData.getString("account")) return@withLock Result.success()
        val lease = PublicationSyncWork.session()
        if (PublicationSyncWork.canAccess(uid)) return@withLock Result.success()
        try {
            PublicationSyncWork.reauthorize(applicationContext,uid,lease)
            Result.success()
        } catch(e: CancellationException) { throw e }
        catch(e: Exception) {
            if (!PublicationSyncWork.validAuth(uid,lease)) Result.success()
            else if (e is com.google.firebase.functions.FirebaseFunctionsException && e.code == com.google.firebase.functions.FirebaseFunctionsException.Code.PERMISSION_DENIED) Result.retry()
            else Result.retry()
        }
    }
}
