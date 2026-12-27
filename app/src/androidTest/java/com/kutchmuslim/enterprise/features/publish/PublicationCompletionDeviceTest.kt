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
class PublicationCompletionDeviceTest {
    @Test fun multiItemMigrationDeltaPhotosAndRevocation() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val name = "publish-completion-${UUID.randomUUID()}.db"
        val namespace = "kmc.publish.test.${UUID.randomUUID()}."
        val uid = "fixture-owner"; val other = "fixture-other"; val kind = "event"
        val photo = byteArrayOf(0xff.toByte(),0xd8.toByte(),1,2,0xff.toByte(),0xd9.toByte())
        val photo2 = byteArrayOf(0xff.toByte(),0xd8.toByte(),3,4,0xff.toByte(),0xd9.toByte())
        fun snapshot(n: Int) = PublicationDraftSnapshot(mapOf("title" to "Fixture $n"),emptyMap(),false)
        fun payload(n: Int): Map<String,Any> = mapOf("kind" to kind,"fields" to snapshot(n).fields)
        fun row(id:String,revision:Int) = PublicRecord(id,mapOf("kind" to kind,"title" to "Fixture", "status" to "Pending","revision" to revision,"imageAttached" to true))
        var db = Room.databaseBuilder(context,PublicationLocalDatabase::class.java,name).build()
        try {
            var vault = PublicationDraftVault(db.publications(),namespace)
            vault.put(uid,kind,"photo",photo)
            val legacy = requireNotNull(PublicationOfflineStore.enqueue(vault,uid,kind,snapshot(1),payload(1)))
            vault.migrateQueued(uid,kind)
            assertNull(PublicationOfflineStore.queued(vault,uid,kind,false))
            vault.put(uid,kind,"photo",photo2)
            val second = requireNotNull(PublicationOfflineStore.enqueueMultiple(vault,uid,kind,snapshot(2),payload(2)))
            assertNotEquals(legacy,second)
            vault.put(uid,kind,"draft",snapshot(3).encode())
            db.close(); db = Room.databaseBuilder(context,PublicationLocalDatabase::class.java,name).build()
            vault = PublicationDraftVault(db.publications(),namespace)
            val queued = PublicationOfflineStore.allQueued(vault,uid,kind,true).associateBy { it.id }
            assertEquals(setOf(legacy,second),queued.keys)
            assertArrayEquals(photo,queued.getValue(legacy).photo)
            assertArrayEquals(photo2,queued.getValue(second).photo)
            assertTrue(PublicationOfflineStore.view(vault,other,kind).records.isEmpty())
            val old = row("old",1); val ack = row("server-one",1)
            assertTrue(PublicationOfflineStore.applyBatch(vault,uid,kind,PublicationHistoryBatch(true,1,mapOf(old.id to old,ack.id to ack),false),queued.getValue(legacy),ack.id))
            assertEquals(listOf(second),vault.outboxIds(uid,kind))
            assertEquals(snapshot(3),PublicationDraftSnapshot.decode(requireNotNull(vault.read(uid,kind,"draft"))))
            assertTrue(PublicationPhotoCache.save(vault,uid,old,photo))
            assertArrayEquals(photo,PublicationPhotoCache.cached(vault,uid,old))
            assertNull(PublicationPhotoCache.cached(vault,other,old))
            val updated = row("old",2); val secondAck = row("server-two",1)
            assertTrue(PublicationOfflineStore.applyBatch(vault,uid,kind,PublicationHistoryBatch(false,3,mapOf(old.id to updated,secondAck.id to secondAck),false),queued.getValue(second),secondAck.id))
            assertEquals(3L,requireNotNull(vault.historyCursor(uid,kind)))
            assertNull(PublicationPhotoCache.cached(vault,uid,old))
            assertNull(vault.publishedPhoto(uid,kind,old.id,1))
            assertTrue(PublicationPhotoCache.save(vault,uid,updated,photo2))
            db.close(); db = Room.databaseBuilder(context,PublicationLocalDatabase::class.java,name).build()
            vault = PublicationDraftVault(db.publications(),namespace)
            assertArrayEquals(photo2,PublicationPhotoCache.cached(vault,uid,updated))
            assertEquals(3L,requireNotNull(vault.historyCursor(uid,kind)))
            assertTrue(PublicationOfflineStore.applyBatch(vault,uid,kind,PublicationHistoryBatch(false,4,mapOf(updated.id to null),false),null,null))
            assertNull(PublicationPhotoCache.cached(vault,uid,updated))
            assertNull(vault.publishedPhoto(uid,kind,updated.id,2))
            assertTrue(vault.outboxIds(uid,kind).isEmpty())
            assertEquals(setOf(ack.id,secondAck.id),PublicationOfflineStore.view(vault,uid,kind).records.map { it.id }.toSet())
            vault.retainOnly(other)
            assertTrue(PublicationOfflineStore.view(vault,uid,kind).records.isEmpty())
            assertNull(vault.historyCursor(uid,kind))
        } finally {
            try { PublicationDraftVault(db.publications(),namespace).retainOnly(null) }
            finally { db.close(); context.deleteDatabase(name) }
        }
    }
}
