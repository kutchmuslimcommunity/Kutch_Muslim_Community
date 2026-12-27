package com.kutchmuslim.enterprise.features.shared

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.firebase.auth.FirebaseAuth
import com.kutchmuslim.enterprise.core.authentication.MemberLoginRepository
import com.kutchmuslim.enterprise.core.authentication.MemberLoginResult
import com.kutchmuslim.enterprise.features.religious.InstitutionStatisticsRepository
import kotlinx.coroutines.*
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.atomic.AtomicInteger

/** Test APK only. No test entry point is added to the distributed application. */
@RunWith(AndroidJUnit4::class)
class V531NetworkDeviceTest {
    @Test fun syntheticOverlap() = runBlocking {
        withTimeout(10_000L) {
            val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
            try {
                val reads = InFlightReads<String, Int>(scope)
                val calls = AtomicInteger()
                val joins = AtomicInteger()
                val started = CompletableDeferred<Unit>()
                val release = CompletableDeferred<Unit>()
                val a = async { reads.read("test") { calls.incrementAndGet(); started.complete(Unit); release.await(); 42 } }
                started.await()
                val b = async(start = CoroutineStart.UNDISPATCHED) { reads.read("test", { joins.incrementAndGet() }) { error("duplicate operation") } }
                val c = async(start = CoroutineStart.UNDISPATCHED) { reads.read("test", { joins.incrementAndGet() }) { error("duplicate operation") } }
                release.complete(Unit)
                check(listOf(a.await(), b.await(), c.await()) == listOf(42, 42, 42))
                check(calls.get() == 1 && joins.get() == 2)
                check(reads.read("test") { calls.incrementAndGet(); 43 } == 43 && calls.get() == 2)
                android.util.Log.i("KMCV531Test", "synthetic_overlap starts=1 joins=2 fresh_after_completion=1")
            } finally { scope.cancel() }
        }
        Unit
    }

    @Test fun liveTotalsOverlap() = runBlocking {
        withTimeout(90_000L) {
            // Same mandatory verification as normal startup, not a test authorization shortcut.
            check(MemberLoginRepository().restoreVerifiedSession() is MemberLoginResult.Success) { "Session verification failed" }
            val uid = FirebaseAuth.getInstance().currentUser?.uid ?: error("No verified account")
            android.util.Log.i("KMCV531Test", "live_totals_begin")
            val results = coroutineScope {
                List(3) { async(start = CoroutineStart.UNDISPATCHED) { InstitutionStatisticsRepository.fetch(uid, force = false) } }.awaitAll()
            }
            check(results.size == 3 && results.all { it == results.first() }) { "Totals differed" }
            android.util.Log.i("KMCV531Test", "live_totals_complete consumers=3")
        }
        Unit
    }
}
