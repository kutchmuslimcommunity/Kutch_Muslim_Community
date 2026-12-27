
package com.kutchmuslim.enterprise.features.home

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.ensureActive
import kotlin.coroutines.coroutineContext
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.withContext
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.Query
import com.google.firebase.functions.FirebaseFunctions
import com.google.firebase.functions.FirebaseFunctionsException
import com.google.firebase.functions.HttpsCallableResult
import com.google.android.gms.tasks.Task
import com.kutchmuslim.enterprise.core.common.bilingual.BilingualText

/** Home-only Firebase access. Never scan private users to calculate statistics. */
internal class HomeRepository(
    private val context: Context,
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance(),
    private val functions: FirebaseFunctions = FirebaseFunctions.getInstance("asia-south1")
) {
    fun observeMember(
        uid: String,
        onMember: (BilingualText, BilingualText) -> Unit
    ): ListenerRegistration = db.collection("users")
        .document(uid)
        .addSnapshotListener(MetadataChanges.INCLUDE) { snap, _ ->
            if (auth.currentUser?.uid != uid) return@addSnapshotListener
            if (snap?.exists() == true) {
                val fields = snap.data.orEmpty()
                onMember(
                    BilingualText.fromDocument(fields, "name"),
                    BilingualText.fromDocument(fields, "surname")
                )
            }
        }

    suspend fun readCachedApprovedNews(uid: String): List<HomeUpdate>? {
        if (auth.currentUser?.uid != uid) return null
        val snapshot = try { kotlinx.coroutines.withTimeoutOrNull(3000L) {
            db.collection("news").whereEqualTo("status", "Approved").orderBy("timestamp", Query.Direction.DESCENDING)
                .limit(20).get(com.google.firebase.firestore.Source.CACHE).await()
        } } catch (e: CancellationException) { throw e } catch (_: Exception) { null }
        if (snapshot == null || auth.currentUser?.uid != uid) return null
        return snapshot.documents.filter { !it.metadata.hasPendingWrites() && it.getString("status") == "Approved" }.mapNotNull { doc ->
            val content = doc.getString("text")?.trim().orEmpty()
            if (content.isBlank()) return@mapNotNull null
            val fields = doc.data.orEmpty()
            HomeUpdate(doc.id, content.take(1200), doc.getString("type").orEmpty(),
                (doc.get("timestamp") as? Timestamp)?.toDate()?.time ?: (doc.get("timestamp") as? Number)?.toLong() ?: 0L,
                BilingualText.fromDocument(fields, "title"), BilingualText.fromDocument(fields, "description"))
        }.takeIf { auth.currentUser?.uid == uid }
    }

    fun observeApprovedNews(
        uid: String,
        onNews: (List<HomeUpdate>?, Boolean, String?) -> Unit
    ): ListenerRegistration = db.collection("news")
        .whereEqualTo("status", "Approved")
        .orderBy("timestamp", Query.Direction.DESCENDING)
        .limit(20)
        .addSnapshotListener(MetadataChanges.INCLUDE) { snap, error ->
            if (auth.currentUser?.uid != uid) return@addSnapshotListener
            if (error != null) {
                val transient = error.code == FirebaseFirestoreException.Code.UNAVAILABLE ||
                    error.code == FirebaseFirestoreException.Code.DEADLINE_EXCEEDED
                // Null means retain existing authorized content on temporary failure;
                // other failures are fail-closed, including access denial.
                onNews(if (transient) null else emptyList(), transient, "Unable to load latest updates. Please retry.")
                return@addSnapshotListener
            }
            if (snap == null) return@addSnapshotListener
            val items = snap.documents.mapNotNull { doc ->
                val content = doc.getString("text")?.trim().orEmpty()
                if (content.isBlank()) return@mapNotNull null
                val publishedAt = when (val value = doc.get("timestamp")) {
                    is Timestamp -> value.toDate().time
                    is Number -> value.toLong()
                    else -> 0L
                }
                val fields = doc.data.orEmpty()
                HomeUpdate(
                    id = doc.id,
                    text = content.take(1200),
                    type = doc.getString("type").orEmpty(),
                    publishedMillis = publishedAt,
                    title = BilingualText.fromDocument(fields, "title"),
                    description = BilingualText.fromDocument(fields, "description")
                )
            }
            onNews(items, snap.metadata.isFromCache, null)
        }

    /**
     * Prefer approved V2 aggregates. While the V2 backfill or deployment is
     * incomplete, use the existing Flutter getCommunityStatistics callable.
     * Never use a client-side users scan or bypass authentication/denial.
     */
    suspend fun requestStatistics(
        uid: String,
        filters: CommunityFilters,
        force: Boolean = false,
        onResult: (CommunityNumbers?, String?, Boolean) -> Unit
    ) {
        if (auth.currentUser?.uid != uid) {
            onResult(null, "Sign in required", false)
            return
        }
        val cached = withContext(Dispatchers.IO) {
            HomeOfflineCache.readStatistics(context, uid, filters)
        }
        if (auth.currentUser?.uid != uid) return
        // Show the last successful result before any network request, including offline.
        val fresh = !force && cached?.isFresh(HomeOfflineCache.STATS_FRESH_MS) == true
        cached?.let { onResult(it.value, null, !fresh) }
        if (fresh) return

        val query = filters.callableData()
        suspend fun request(task: Task<HttpsCallableResult>): CommunityNumbers? {
            val result = task.await()
            coroutineContext.ensureActive()
            if (auth.currentUser?.uid != uid) return null
            return (result.data as? Map<*, *>)?.let { response ->
                runCatching { communityNumbersFrom(response) }.getOrNull()
            }
        }

        try {
            val v2 = try {
                request(functions.getHttpsCallable("getCommunityStatisticsV2").call(query))
            } catch (error: FirebaseFunctionsException) {
                when (error.code) {
                    FirebaseFunctionsException.Code.NOT_FOUND,
                    FirebaseFunctionsException.Code.UNIMPLEMENTED,
                    FirebaseFunctionsException.Code.FAILED_PRECONDITION -> null
                    else -> throw error
                }
            }
            coroutineContext.ensureActive()
            if (auth.currentUser?.uid != uid) return
            val numbers = if (v2?.verifiedDefinitions == true) v2 else request(functions.getHttpsCallable("getCommunityStatistics").call(query))
            coroutineContext.ensureActive()
            if (auth.currentUser?.uid != uid) return
            if (numbers != null) {
                val persisted = withContext(Dispatchers.IO) {
                    coroutineContext.ensureActive()
                    auth.currentUser?.uid == uid && HomeOfflineCache.saveStatistics(context, uid, filters, numbers)
                }
                if (!persisted) android.util.Log.w("KMCOffline", "statistics_cache_write_failed")
                if (auth.currentUser?.uid == uid) onResult(numbers, null, false)
            } else {
                onResult(null, "Statistics response is invalid. Please retry.", false)
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            coroutineContext.ensureActive()
            if (auth.currentUser?.uid != uid) return
            val code = (error as? FirebaseFunctionsException)?.code
            if (code == FirebaseFunctionsException.Code.UNAUTHENTICATED ||
                code == FirebaseFunctionsException.Code.PERMISSION_DENIED) {
                withContext(Dispatchers.IO) { HomeOfflineCache.clearStatistics(context) }
            }
            if (auth.currentUser?.uid != uid) return
            val transient = code == FirebaseFunctionsException.Code.UNAVAILABLE ||
                code == FirebaseFunctionsException.Code.DEADLINE_EXCEEDED
            onResult(if (transient) cached?.value else null, statisticsError(error), false)
        }
    }

    private fun statisticsError(error: Exception): String = when (
        (error as? FirebaseFunctionsException)?.code
    ) {
        FirebaseFunctionsException.Code.UNAUTHENTICATED ->
            "Please sign in again and check Firebase App Check"
        FirebaseFunctionsException.Code.PERMISSION_DENIED ->
            "Statistics access is not permitted for this account"
        FirebaseFunctionsException.Code.FAILED_PRECONDITION ->
            "Statistics are being prepared on the server"
        FirebaseFunctionsException.Code.NOT_FOUND,
        FirebaseFunctionsException.Code.UNIMPLEMENTED ->
            "Statistics service is not deployed"
        FirebaseFunctionsException.Code.UNAVAILABLE,
        FirebaseFunctionsException.Code.DEADLINE_EXCEEDED ->
            "Statistics service is temporarily unavailable"
        else -> "Unable to load community statistics. Tap retry."
    }
}
