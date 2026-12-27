package com.kutchmuslim.enterprise.features.jobs

import com.kutchmuslim.enterprise.features.shared.DirectoryPhotoWork
import com.kutchmuslim.enterprise.features.shared.PendingReadSlots
import com.google.android.gms.tasks.Task
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.functions.HttpsCallableResult
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.functions.FirebaseFunctions
import com.google.firebase.functions.FirebaseFunctionsException
import java.net.URL
import java.util.concurrent.TimeUnit

/** Photo links stay in screen memory; only the verified backend can authorize them. */
internal object JobCandidatePhotoRepository {
    private const val TAG = "KMCJobPhoto"
    private const val LIMIT = 15
    internal const val OFFLINE_DEFERRED = "OFFLINE_DEFERRED"
    internal const val PAUSED_DEFERRED = "PAUSED_DEFERRED"
    internal const val INLINE_FALLBACK = "authorized-inline-image"
    private val service by lazy { FirebaseFunctions.getInstance("asia-south1") }
    private val candidateId = Regex("^(census|legacy)_[a-f0-9]{24}$")
    private val retryHandler = Handler(Looper.getMainLooper())

    // A batch shares only an unfinished identical call for the same FirebaseUser object.
    // The original transport timestamp is used by all consumers; joining never renews a lease.
    private class Viewer(private val user: FirebaseUser) {
        override fun equals(other: Any?) = other is Viewer && user === other.user
        override fun hashCode() = System.identityHashCode(user)
    }
    private data class BatchKey(val viewer: Viewer, val uid: String, val ids: List<String>)
    private data class PendingBatch(val task: Task<HttpsCallableResult>, val authorizedAt: Long)
    private val pendingBatches = PendingReadSlots<BatchKey, PendingBatch>()

    internal data class Result(
        val urls: Map<String, String>,
        val errorCode: String? = null
    )

    data class InlineImage(val encoded: String, val version: String?)

    fun loadImage(uid: String, onComplete: (InlineImage?) -> Unit) {
        val viewer = FirebaseAuth.getInstance().currentUser?.uid
        if (viewer == null || !candidateId.matches(uid)) { onComplete(null); return }
        if (!JobsPhotoConnectivity.hasNetwork()) {
            DirectoryPhotoWork.event("jobs", "inline_skipped_offline")
            onComplete(null)
            return
        }
        service.getHttpsCallable("getJobCandidatePhotosV2")
            .withTimeout(32L, TimeUnit.SECONDS)
            .call(mapOf("uids" to listOf(uid), "kind" to "image"))
            .addOnCompleteListener { task ->
                if (FirebaseAuth.getInstance().currentUser?.uid != viewer) { onComplete(null); return@addOnCompleteListener }
                val body = if (task.isSuccessful) task.result?.data as? Map<*, *> else null
                val encoded = (body?.get("images") as? Map<*, *>)?.get(uid) as? String
                val safe = encoded?.takeIf { it.length in 4..8_388_608 }
                if (safe == null) Log.w(TAG, "Inline photo unavailable: " + ((task.exception as? FirebaseFunctionsException)?.code?.name ?: "EMPTY_IMAGE"))
                else Log.i(TAG, "Inline photo delivered")
                val version = (body?.get("photoVersions") as? Map<*, *>)?.get(uid) as? String
                onComplete(safe?.let { InlineImage(it, version?.takeIf(JobPhotoReference::validVersion)) })
            }
    }

    fun load(uids: List<String>, mayContinue: () -> Boolean = { true }, onComplete: (Result) -> Unit) {
        val auth = FirebaseAuth.getInstance()
        val viewer = auth.currentUser
        val viewerUid = viewer?.uid.orEmpty()
        val selected = uids.distinct().filter(candidateId::matches)
        if (viewer == null || viewerUid.isBlank() || selected.isEmpty()) {
            onComplete(Result(emptyMap()))
            return
        }

        val batches = selected.chunked(LIMIT)
        val found = LinkedHashMap<String, String>()
        var firstError: String? = null

        fun stillSignedIn(): Boolean =
            auth.currentUser === viewer && auth.currentUser?.uid == viewerUid

        fun validSignedUrl(value: String): Boolean = runCatching {
            val url = URL(value)
            url.protocol == "https" && url.host == "storage.googleapis.com"
        }.getOrDefault(false)

        fun finish() {
            onComplete(if (stillSignedIn()) Result(found, firstError)
                       else Result(emptyMap(), "SIGNED_OUT"))
        }

        fun requestBatch(index: Int, attempt: Int = 0, done: () -> Unit) {
            if (!stillSignedIn()) {
                finish()
                return
            }
            if (!JobsPhotoConnectivity.hasNetwork()) {
                DirectoryPhotoWork.event("jobs", "authorization_skipped_offline")
                firstError = firstError ?: OFFLINE_DEFERRED
                finish()
                return
            }
            if (!mayContinue()) {
                DirectoryPhotoWork.event("jobs", "authorization_paused_background")
                firstError = firstError ?: PAUSED_DEFERRED
                finish()
                return
            }
            val key = BatchKey(Viewer(viewer), viewerUid, batches[index].toList())
            val acquired = pendingBatches.acquire(key, pending = { !it.task.isComplete }) {
                DirectoryPhotoWork.event("jobs", "authorization_attempt")
                val issued = SystemClock.elapsedRealtime()
                PendingBatch(service.getHttpsCallable("getJobCandidatePhotosV2")
                    .withTimeout(32L, TimeUnit.SECONDS)
                    .call(mapOf("uids" to key.ids)), issued)
            }
            val batch = acquired.value
            val authorizedAt = batch.authorizedAt
            if (acquired.joined) DirectoryPhotoWork.event("jobs", "authorization_join")
            else batch.task.addOnCompleteListener { completed ->
                pendingBatches.release(key, batch)
                DirectoryPhotoWork.event("jobs", if (completed.isSuccessful) "authorization_transport_success" else "authorization_transport_failure", authorizedAt)
            }
            batch.task.addOnCompleteListener { task ->
                    if (!stillSignedIn()) {
                        finish()
                        return@addOnCompleteListener
                    }
                    if (task.isSuccessful) {
                        val body = task.result?.data as? Map<*, *>
                        val photos = body?.get("photos") as? Map<*, *>
                        val versions = body?.get("photoVersions") as? Map<*, *>
                        if (photos == null) {
                            firstError = firstError ?: "BAD_RESPONSE"
                            Log.w(TAG, "Photo callable returned no photos map")
                        } else {
                            photos.forEach { (key, value) ->
                                val uid = key as? String
                                val url = value as? String
                                if (uid != null && uid in batches[index] &&
                                    url != null && validSignedUrl(url)) {
                                    found[uid] = JobPhotoReference.pack(url, versions?.get(uid) as? String, authorizedAt)
                                }
                            }
                        }
                        val fallbacks = body?.get("fallbackUids") as? List<*>
                        fallbacks.orEmpty().filterIsInstance<String>().filter { it in batches[index] }.forEach {
                            if (it !in found) found[it] = JobPhotoReference.pack(INLINE_FALLBACK, versions?.get(it) as? String, authorizedAt)
                        }
                        val serverError = body?.get("errorCode") as? String
                        if (photos != null) batches[index].forEach { id ->
                            val ref = found[id]?.let(JobPhotoReference::parse)
                            com.kutchmuslim.enterprise.features.shared.OfflinePortraitGrants.reconcile(
                                "jobs", viewerUid, id, listOfNotNull(ref?.version), authorizedAt)
                        }
                        if (serverError == "STORAGE_OR_BACKEND") firstError = firstError ?: serverError
                        Log.i(TAG, "Photo batch: requested=${batches[index].size}, delivered=${photos?.size ?: 0}, fallback=${fallbacks?.size ?: 0}")
                        done()
                    } else {
                        val code = (task.exception as? FirebaseFunctionsException)
                            ?.code?.name ?: "UNKNOWN"
                        if (code in setOf("PERMISSION_DENIED", "UNAUTHENTICATED"))
                            com.kutchmuslim.enterprise.features.shared.OfflinePortraitGrants.clearFeature("jobs")
                        // Logs contain no candidate IDs, URLs, tokens or personal information.
                        Log.w(TAG, "getJobCandidatePhotosV2 failed: $code")
                        if (attempt == 0 && code in setOf(
                                "UNAVAILABLE", "DEADLINE_EXCEEDED", "INTERNAL"
                            )) {
                            retryHandler.postDelayed({
                                if (stillSignedIn()) requestBatch(index, 1, done)
                                else finish()
                            }, 1500L)
                        } else {
                            firstError = firstError ?: code
                            done()
                        }
                    }
                }
        }

        fun next(index: Int) {
            if (index == batches.size) {
                finish()
                return
            }
            requestBatch(index) { next(index + 1) }
        }
        next(0)
    }
}
