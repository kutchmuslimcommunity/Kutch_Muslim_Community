package com.kutchmuslim.enterprise.features.publish

import android.content.Context
import android.os.Process
import android.os.SystemClock
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.work.*
import com.kutchmuslim.enterprise.features.shared.PublicRecord
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.TimeUnit

/** Run individual methods from the host audit. Fixture rows intentionally survive between processes. */
@RunWith(AndroidJUnit4::class)
class PublicationLifecycleDeviceTest {
    private val f = PublicationLifecycleFixture
    private val context: Context get() = InstrumentationRegistry.getInstrumentation().targetContext
    private val run: String get() = f.checked(requireNotNull(InstrumentationRegistry.getArguments().getString("fixtureRun")))
    private fun work() = WorkManager.getInstance(context)
    private fun waitOp(operation: Operation) { operation.result.get(30, TimeUnit.SECONDS) }
    private suspend fun offline() {
        repeat(40) { if (!f.connected(context)) return; delay(500) }
        fail("Device still has an active Internet-capable network")
    }
    @Test fun seedOffline() = runBlocking {
        offline()
        val db = f.db(context, run)
        try {
            val v = f.vault(db, run)
            for (kind in PublicationOfflineStore.kinds) {
                val fields = mapOf("title" to "Synthetic $kind", "description" to "Lifecycle fixture only")
                val payload = mapOf<String, Any>("kind" to kind, "fields" to fields)
                val snapshot = PublicationDraftSnapshot(fields, emptyMap(), false)
                PublicationOfflineStore.reconcile(v, f.owner, kind, listOf(PublicRecord("cached-$kind",
                    mapOf("kind" to kind, "title" to "Cached fixture", "status" to "Pending","revision" to 1,"imageAttached" to (kind != "job")))), null)
                if (kind != "job") {
                    val cached = requireNotNull(v.historyRecord(f.owner,kind,"cached-$kind")).let(PublicationOfflineStore::decodeRecord)
                    assertTrue(PublicationPhotoCache.save(v,f.owner,cached,f.photo))
                }
                if (kind != "job") v.put(f.owner, kind, "photo", f.photo)
                val oldId = requireNotNull(PublicationOfflineStore.enqueue(v,f.owner,kind,snapshot,payload))
                v.migrateQueued(f.owner,kind)
                if (kind != "job") v.put(f.owner,kind,"photo",f.photo)
                val newFields = fields + ("title" to "Second synthetic $kind")
                val second = requireNotNull(PublicationOfflineStore.enqueueMultiple(v,f.owner,kind,
                    PublicationDraftSnapshot(newFields,emptyMap(),false),payload + ("fields" to newFields)))
                assertNotEquals(oldId,second)
                v.put(f.owner,f.meta,"id:$kind",oldId.toByteArray(Charsets.UTF_8))
                v.put(f.owner,f.meta,"second:$kind",second.toByteArray(Charsets.UTF_8))
            }
            v.put(f.owner, f.meta, "seed-pid", Process.myPid().toString().toByteArray(Charsets.UTF_8))
            val request = OneTimeWorkRequestBuilder<PublicationLifecycleFixtureWorker>()
                .setInputData(workDataOf("run" to run))
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()).build()
            waitOp(work().enqueueUniqueWork(f.work(run), ExistingWorkPolicy.KEEP, request))
            assertNull(v.read(f.owner, f.meta, "delivered"))
        } finally { db.close() }
    }
    @Test fun recoverOffline() = runBlocking {
        offline()
        val db = f.db(context, run)
        try {
            val v = f.vault(db, run)
            val seedPid = String(requireNotNull(v.read(f.owner, f.meta, "seed-pid")), Charsets.UTF_8).toInt()
            assertNotEquals("Seed and recovery must be separate processes", seedPid, Process.myPid())
            assertNull(v.read(f.owner, f.meta, "delivered"))
            for (kind in PublicationOfflineStore.kinds) {
                val id = String(requireNotNull(v.read(f.owner, f.meta, "id:$kind")), Charsets.UTF_8)
                val second = String(requireNotNull(v.read(f.owner,f.meta,"second:$kind")),Charsets.UTF_8)
                val queued = PublicationOfflineStore.allQueued(v,f.owner,kind,true)
                assertEquals(setOf(id,second),queued.map { it.id }.toSet())
                for (q in queued) if (kind != "job") assertArrayEquals(f.photo,q.photo) else assertNull(q.photo)
                val started = SystemClock.elapsedRealtime()
                val view = PublicationOfflineStore.view(v,f.owner,kind)
                android.util.Log.i("KMCPublishLifecycle", "$run fixture_history_read_ms $kind ${SystemClock.elapsedRealtime() - started}")
                assertEquals(setOf("cached-$kind","local-$id","local-$second"),view.records.map { it.id }.toSet())
                assertTrue(view.known && view.queued)
                if (kind != "job") {
                    val record = view.records.first { it.id == "cached-$kind" }
                    assertArrayEquals(f.photo,PublicationPhotoCache.cached(v,f.owner,record))
                }
                assertTrue(PublicationOfflineStore.view(v, f.other, kind).records.isEmpty())
            }
            val states = work().getWorkInfosForUniqueWork(f.work(run)).get(15, TimeUnit.SECONDS)
            assertEquals(1, states.size)
            assertEquals(WorkInfo.State.ENQUEUED, states.single().state)
        } finally { db.close() }
    }
    @Test fun verifyReconnect() = runBlocking {
        var succeeded = false
        for (i in 0 until 120) {
            val states = work().getWorkInfosForUniqueWork(f.work(run)).get(15, TimeUnit.SECONDS)
            assertEquals(1, states.size)
            val state = states.single().state
            if (state == WorkInfo.State.SUCCEEDED) { succeeded = true; break }
            assertFalse("Fixture WorkManager ended: $state", state.isFinished)
            delay(1000)
        }
        assertTrue("Network-constrained fixture work did not finish", succeeded)
        assertTrue("No validated network at verification", f.validated(context))
        val db = f.db(context, run)
        try {
            val v = f.vault(db, run)
            assertNotNull(v.read(f.owner, f.meta, "delivered"))
            for (kind in PublicationOfflineStore.kinds) {
                val id = String(requireNotNull(v.read(f.owner, f.meta, "id:$kind")), Charsets.UTF_8)
                val view = PublicationOfflineStore.view(v, f.owner, kind)
                assertFalse(view.queued); assertTrue(view.known)
                val second = String(requireNotNull(v.read(f.owner,f.meta,"second:$kind")),Charsets.UTF_8)
                assertEquals(setOf("fixture-server-$id","fixture-server-$second"),view.records.map { it.id }.toSet())
                assertTrue(PublicationOfflineStore.allQueued(v,f.owner,kind,true).isEmpty())
                assertEquals(3L,requireNotNull(v.historyCursor(f.owner,kind)))
                if (kind != "job") for (record in view.records) assertArrayEquals(f.photo,PublicationPhotoCache.cached(v,f.owner,record))
                assertNull(v.publishedPhoto(f.owner,kind,"cached-$kind",1))
                assertTrue(PublicationOfflineStore.view(v, f.other, kind).records.isEmpty())
            }
        } finally { db.close() }
    }
    /** Actual installed Home navigation, read-only. No fixture injected into the real account. */
    @Test fun openOfflinePublish() = runBlocking {
        offline()
        val launch = requireNotNull(context.packageManager.getLaunchIntentForPackage(context.packageName))
        launch.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK or android.content.Intent.FLAG_ACTIVITY_CLEAR_TASK)
        context.startActivity(launch)
        val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
        fun nodes(root: android.view.accessibility.AccessibilityNodeInfo?): List<android.view.accessibility.AccessibilityNodeInfo> {
            if (root == null) return emptyList()
            val found = mutableListOf(root)
            for (i in 0 until root.childCount) found.addAll(nodes(root.getChild(i)))
            return found
        }
        fun label(node: android.view.accessibility.AccessibilityNodeInfo) = listOfNotNull(node.text?.toString(), node.contentDescription?.toString())
        val titles = setOf("My Publications", "મારા પ્રકાશનો")
        val homeLabels = setOf("Publish", "પ્રકાશિત કરો")
        var openedAt: Long? = null
        var scrolls = 0
        for (i in 0 until 60) {
            val tree = nodes(automation.rootInActiveWindow).filter { it.packageName?.toString() == context.packageName }
            if (tree.any { label(it).any(titles::contains) }) {
                assertNotNull("Publish was not opened from Home", openedAt)
                assertFalse(f.connected(context))
                android.util.Log.i("KMCPublishLifecycle", "$run actual_offline_navigation_ms ${SystemClock.elapsedRealtime() - requireNotNull(openedAt)}")
                val uid = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid
                if (uid != null) {
                    val cached = PublicationOfflineStore.view(context,uid,"death").records.firstOrNull()
                    if (cached != null) {
                        val labels = setOf(publicationTitle(cached,false),publicationTitle(cached,true))
                        var rendered = false
                        repeat(20) {
                            if (nodes(automation.rootInActiveWindow).any { label(it).any(labels::contains) }) rendered = true
                            if (!rendered) delay(250)
                        }
                        assertTrue("Cached first Death News row was not rendered",rendered)
                        android.util.Log.i("KMCPublishLifecycle","$run actual_offline_cached_row PASS")
                    } else android.util.Log.i("KMCPublishLifecycle","$run actual_offline_cached_row SKIP no cached Death News row")
                }
                return@runBlocking
            }
            if (openedAt == null) {
                val match = tree.firstOrNull { label(it).any(homeLabels::contains) }
                var click = match
                while (click != null && !click.isClickable) click = click.parent
                if (click != null && click.performAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_CLICK)) {
                    openedAt = SystemClock.elapsedRealtime()
                } else if (i > 8 && i % 5 == 0 && scrolls < 7) {
                    val scroll = tree.firstOrNull { it.isScrollable }
                    if (scroll?.performAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_SCROLL_FORWARD) == true) scrolls++
                }
            }
            delay(500)
        }
        fail("Actual signed-in offline Publish navigation not proven; cached session or Home accessibility may be unavailable")
    }
    @Test fun cleanup() = runBlocking {
        waitOp(work().cancelUniqueWork(f.work(run)))
        val db = f.db(context, run)
        try { f.vault(db, run).retainOnly(null) } finally { db.close() }
        assertTrue(context.deleteDatabase(f.name(run)))
    }
}
