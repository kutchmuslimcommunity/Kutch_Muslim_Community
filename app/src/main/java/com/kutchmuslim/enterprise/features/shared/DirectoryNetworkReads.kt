package com.kutchmuslim.enterprise.features.shared

import android.os.SystemClock
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.functions.FirebaseFunctions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.tasks.await

/** Only reviewed directory reads; never use for writes, OTP, session or photo leases. */
internal object DirectoryNetworkReads {
    private class Viewer(private val user: FirebaseUser) {
        override fun equals(other: Any?): Boolean = other is Viewer && user === other.user
        override fun hashCode(): Int = System.identityHashCode(user)
    }
    private data class Key(val viewer: Viewer, val uid: String, val callable: String,
                           val args: Map<String, Any>)
    private val flights = InFlightReads<Key, Map<*, *>>(CoroutineScope(SupervisorJob() + Dispatchers.IO))
    private val reviewed = setOf("listCommunityPublicListingsV2", "listCommunityInstitutionsV2",
        "listCommunityCensusDiscoveriesV3", "listCommunityLeadershipV2", "getCommunityInstitutionTotalsV1")

    suspend fun read(uid: String, callable: String, args: Map<String, Any>,
                     share: Boolean, metric: String = callable): Map<*, *> {
        val auth = FirebaseAuth.getInstance()
        val user = auth.currentUser
        check(uid.isNotBlank() && user != null && user.uid == uid) { "Account changed" }
        val exact = args.toMap()
        // Only scalar argument maps are safe to use as immutable structural keys.
        val canShare = share && callable in reviewed && exact.values.all {
            it is String || it is Boolean || it is Int || it is Long || it is Double || it is Float
        }
        fun current() = auth.currentUser === user && auth.currentUser?.uid == uid
        suspend fun remote(): Map<*, *> {
            check(current()) { "Account changed" }
            val start = SystemClock.elapsedRealtime()
            val contactFeature = (exact["type"] as? String)?.takeIf {
                callable == "listCommunityCensusDiscoveriesV3" && it in OfflineContactPolicy.features && exact["bloodFacetsOnly"] != true
            }
            val contactTicket = if (contactFeature != null) OfflineContactGrants.ticket() else -1L
            OfflinePerf.network(metric, exact, "start", 0L)
            try {
                val answer = FirebaseFunctions.getInstance("asia-south1")
                    .getHttpsCallable(callable).call(exact).await().data as? Map<*, *>
                    ?: error("Invalid directory response")
                check(current()) { "Account changed" }
                if (contactFeature != null) {
                    val rows = answer[if (contactFeature == "blood") "records" else "members"] as? List<*>
                    if (rows != null) kotlinx.coroutines.withContext(Dispatchers.IO) {
                        if (current()) OfflineContactGrants.reconcile(uid, contactFeature, rows, contactTicket, start)
                    }
                }
                check(current()) { "Account changed" }
                OfflinePerf.network(metric, exact, "success", SystemClock.elapsedRealtime() - start)
                return answer
            } catch (cancel: CancellationException) {
                OfflinePerf.network(metric, exact, "cancelled", SystemClock.elapsedRealtime() - start)
                throw cancel
            } catch (failure: Exception) {
                val code = (failure as? com.google.firebase.functions.FirebaseFunctionsException)?.code
                if (current() && contactFeature != null && code in setOf(
                        com.google.firebase.functions.FirebaseFunctionsException.Code.PERMISSION_DENIED,
                        com.google.firebase.functions.FirebaseFunctionsException.Code.UNAUTHENTICATED)) {
                    OfflineContactGrants.clearFeature(contactFeature)
                }
                OfflinePerf.network(metric, exact, "failure", SystemClock.elapsedRealtime() - start)
                throw failure
            }
        }
        val result = if (canShare) flights.read(Key(Viewer(user), uid, callable, exact),
            onJoin = { OfflinePerf.network(metric, exact, "join", 0L) }, operation = { remote() })
        else remote()
        check(current()) { "Account changed" }
        return result
    }
}
