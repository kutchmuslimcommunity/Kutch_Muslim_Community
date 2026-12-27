package com.kutchmuslim.enterprise.features.family

import android.content.Context
import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.functions.FirebaseFunctions
import com.google.firebase.functions.FirebaseFunctionsException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await

/**
 * Online authority remains getMyFamilyTreeV2 (asia-south1). Last authorized tree is
 * persisted privately and encrypted for read-only offline reopens under the signed-in
 * account lease. A successful server refresh replaces the saved snapshot; a confirmed
 * tree-permission denial clears the saved tree. No time-based cache expiry.
 */
internal class FamilyRepository {
    private val functions = FirebaseFunctions.getInstance("asia-south1")
    private val auth = FirebaseAuth.getInstance()

    suspend fun load(
        context: Context,
        done: (FamilyGraph?, String?, String?) -> Unit,
        force: Boolean = false,
        localOnly: Boolean = false
    ) {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            done(null, null, "Please sign in")
            return
        }
        val ticket = FamilyOfflineSnapshot.ticket()
        val prior = FamilyOfflineSnapshot.read(context, uid)
        if (auth.currentUser?.uid != uid) return
        if (prior != null) {
            done(FamilyGraph(prior.records), prior.selfId,
                if (localOnly) "Showing your previously authorized saved Family Tree offline."
                else if (force) "Refreshing Family Tree; your saved version remains visible."
                else "Showing your saved Family Tree while checking for updates.")
        }
        if (localOnly) {
            if (prior == null) done(null, null,
                "No saved Family Tree is available yet. Open it once while connected to save an authorized copy.")
            return
        }
        // Refresh always requests server data; regular navigation also reconciles the saved view.
        // There is no elapsed-time validity deadline for previously authorized offline reads.
        try {
            val result = functions.getHttpsCallable("getMyFamilyTreeV2")
                .call(emptyMap<String, Any>()).await()
            if (auth.currentUser?.uid != uid || FamilyOfflineSnapshot.ticket() != ticket) return
            val payload = result.data as? Map<*, *>
            val selfId = payload?.get("selfMemberId") as? String
            val rawRecords = payload?.get("records") as? List<*>
            if (selfId == null || !selfId.matches(Regex("[0-9]{8}")) || rawRecords == null) {
                done(if (prior == null) null else FamilyGraph(prior.records), prior?.selfId,
                    "Family Tree response is invalid; saved content was retained.")
                return
            }
            val records = rawRecords.mapNotNull { raw ->
                val map = raw as? Map<*, *> ?: return@mapNotNull null
                map.entries.mapNotNull fields@ { entry ->
                    val k = entry.key as? String ?: return@fields null
                    k to entry.value
                }.toMap()
            }
            if (records.isEmpty() || records.none { it["memberId"] == selfId }) {
                done(if (prior == null) null else FamilyGraph(prior.records), prior?.selfId,
                    "Family Tree identity mismatch; saved content was retained.")
                return
            }
            val graph = FamilyGraph(records)
            val truncated = payload["truncated"] == true
            val note = when {
                truncated && graph.issues.isNotEmpty() ->
                    "Some branches could not be fully loaded; some relationships need review."
                truncated -> "Some family branches may be incomplete due to retrieval limits."
                graph.issues.isNotEmpty() -> "Some family relationships need review."
                else -> null
            }
            val saved = FamilyOfflineSnapshot.save(context, uid, selfId, records, note, ticket)
            if (auth.currentUser?.uid != uid || FamilyOfflineSnapshot.ticket() != ticket) return
            if (!saved) Log.w("KMCFamilyOffline", "Authorized Family Tree visible online; encrypted cache not stored")
            done(graph, selfId, note)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            if (auth.currentUser?.uid != uid || FamilyOfflineSnapshot.ticket() != ticket) return
            val code = (failure as? FirebaseFunctionsException)?.code
            val denied = code == FirebaseFunctionsException.Code.UNAUTHENTICATED ||
                code == FirebaseFunctionsException.Code.PERMISSION_DENIED
            if (denied) {
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    FamilyOfflineSnapshot.clear(context, uid)
                }
                done(null, null, "Family Tree access was denied by the server.")
            } else if (prior != null) {
                done(FamilyGraph(prior.records), prior.selfId,
                    "Showing your saved Family Tree; the latest server update is unavailable.")
            } else {
                done(null, null, "Family Tree is unavailable. Check your connection or permissions.")
            }
        }
    }
}
