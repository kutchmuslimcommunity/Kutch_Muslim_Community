package com.kutchmuslim.enterprise.features.publish

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.kutchmuslim.enterprise.core.database.PublicationLocalDatabase
import com.kutchmuslim.enterprise.core.database.PublicationLocalRow
import com.kutchmuslim.enterprise.core.common.bilingual.BilingualText
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class PublicationDraftVaultDeviceTest {
    @Test fun encryptedDraftPhotoAndRetrySurviveDatabaseReopen() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val name = "publish-fixture-${UUID.randomUUID()}.db"
        val ns = "kmc.publish.test.${UUID.randomUUID()}."
        val uid = "fixture-a"; val other = "fixture-b"; val kind = "event"
        var db = Room.databaseBuilder(context, PublicationLocalDatabase::class.java, name).build()
        try {
            var vault = PublicationDraftVault(db.publications(),ns)
            val draft = PublicationDraftSnapshot(mapOf("title" to "Synthetic event", "date" to "31/12/2099"),
                mapOf("title" to BilingualText.fromInput("Synthetic event").withManualCounterpart("કાર્યક્રમ")),false)
            val photo = ByteArray(PublicationDraftVault.MAX_PHOTO).apply {
                this[0]=0xff.toByte(); this[1]=0xd8.toByte(); this[lastIndex-1]=0xff.toByte(); this[lastIndex]=0xd9.toByte()
            }
            assertTrue(PublicationDraftVault.isJpeg(photo))
            assertFalse(PublicationDraftVault.isJpeg(byteArrayOf(1,2,3)))
            vault.put(uid,kind,"draft",draft.encode()); vault.put(uid,kind,"photo",photo)
            val token = vault.requestId(uid,kind,mapOf("kind" to kind,"fields" to draft.fields),draft.encode())
            assertNotNull(token)
            val raw = db.publications().get(PublicationDraftVault.accountKey(uid),kind,"draft")!!
            assertFalse(String(raw.ciphertext,Charsets.UTF_8).contains("Synthetic event"))
            assertNull(vault.read(other,kind,"draft")); assertNull(vault.read(uid,"job","draft"))
            db.close(); db = Room.databaseBuilder(context, PublicationLocalDatabase::class.java,name).build()
            vault = PublicationDraftVault(db.publications(),ns)
            assertEquals(draft,PublicationDraftSnapshot.decode(vault.read(uid,kind,"draft")!!))
            assertArrayEquals(photo,vault.read(uid,kind,"photo")); assertTrue(vault.hasPhoto(uid,kind))
            assertEquals(token,vault.requestId(uid,kind,mapOf("fields" to draft.fields,"kind" to kind)))
            assertNull(vault.requestId(uid,kind,mapOf("kind" to kind,"fields" to mapOf("title" to "Changed"))))
            assertEquals(draft,PublicationDraftSnapshot.decode(vault.frozenDraft(uid,kind)!!))
            // A ciphertext moved to another category must fail authentication.
            db.publications().put(PublicationLocalRow(raw.account,"job","draft",raw.ciphertext))
            assertTrue(runCatching { vault.read(uid,"job","draft") }.isFailure)
            vault.retainOnly(other)
            assertNull(vault.read(uid,kind,"draft")); assertFalse(vault.hasPhoto(uid,kind))
        } finally {
            try { PublicationDraftVault(db.publications(),ns).retainOnly(null) } finally { db.close(); context.deleteDatabase(name) }
        }
    }
}
