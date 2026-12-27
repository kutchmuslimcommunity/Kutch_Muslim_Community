package com.kutchmuslim.enterprise.features.publish

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.kutchmuslim.enterprise.core.database.PublicationLocalDatabase
import com.kutchmuslim.enterprise.features.shared.PublicRecord
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class PublicationOfflineDeviceTest {
    @Test fun localQueueAndHistoryRecoverThenReconcileWithoutDuplicates() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val name = "publish-offline-fixture-${UUID.randomUUID()}.db"
        val ns = "kmc.publish.test.${UUID.randomUUID()}."
        val uid = "fixture-a"; val other = "fixture-b"
        var db = Room.databaseBuilder(context, PublicationLocalDatabase::class.java, name).build()
        try {
            var vault = PublicationDraftVault(db.publications(), ns)
            val ids = linkedMapOf<String, String>()
            val photo = byteArrayOf(0xff.toByte(), 0xd8.toByte(), 1, 2, 0xff.toByte(), 0xd9.toByte())
            for (kind in PublicationOfflineStore.kinds) {
                val fields = mapOf("title" to "Synthetic $kind", "description" to "Fixture only")
                val snapshot = PublicationDraftSnapshot(fields, emptyMap(), false)
                val payload = mapOf<String, Any>("kind" to kind, "fields" to fields)
                val previous = PublicRecord("old-$kind", mapOf("kind" to kind, "title" to "Previously downloaded", "status" to "Pending"))
                PublicationOfflineStore.reconcile(vault, uid, kind, listOf(previous), null)
                if (kind != "job") vault.put(uid, kind, "photo", photo)
                ids[kind] = requireNotNull(PublicationOfflineStore.enqueue(vault, uid, kind, snapshot, payload))
                assertEquals(ids[kind], PublicationOfflineStore.enqueue(vault, uid, kind, snapshot, payload))
                assertNull(PublicationOfflineStore.enqueue(vault, uid, kind, snapshot, payload + ("fields" to mapOf("title" to "Altered"))))
                val view = PublicationOfflineStore.view(vault, uid, kind)
                assertTrue(view.queued); assertTrue(view.known); assertEquals(2, view.records.size)
                assertEquals("QueuedOffline", view.records.first().text("status"))
                assertTrue(PublicationOfflineStore.view(vault, other, kind).records.isEmpty())
            }
            db.close(); db = Room.databaseBuilder(context, PublicationLocalDatabase::class.java, name).build()
            vault = PublicationDraftVault(db.publications(), ns)
            for ((kind, id) in ids) {
                val attempt = requireNotNull(PublicationOfflineStore.queued(vault, uid, kind, true))
                assertEquals(id, attempt.id)
                if (kind != "job") assertArrayEquals(photo, attempt.photo) else assertNull(attempt.photo)
                assertEquals(2, PublicationOfflineStore.view(vault, uid, kind).records.size)
                // Fixture acknowledgement: actual Firebase retry idempotence is tested separately in JS.
                val acknowledged = PublicRecord("server-$kind", mapOf("kind" to kind, "title" to "Synthetic $kind", "status" to if (kind == "job") "Approved" else "Pending"))
                PublicationOfflineStore.reconcile(vault, uid, kind, listOf(acknowledged), "wrong-token")
                assertTrue(PublicationOfflineStore.view(vault, uid, kind).queued)
                PublicationOfflineStore.reconcile(vault, uid, kind, listOf(acknowledged), id)
                val after = PublicationOfflineStore.view(vault, uid, kind)
                assertFalse(after.queued); assertEquals(listOf("server-$kind"), after.records.map { it.id })
                assertNull(PublicationOfflineStore.queued(vault, uid, kind, false))
                assertFalse(vault.hasPhoto(uid, kind))
            }
            vault.retainOnly(other)
            for (kind in PublicationOfflineStore.kinds) assertTrue(PublicationOfflineStore.view(vault, uid, kind).records.isEmpty())
        } finally {
            try { PublicationDraftVault(db.publications(), ns).retainOnly(null) }
            finally { db.close(); context.deleteDatabase(name) }
        }
    }
}
