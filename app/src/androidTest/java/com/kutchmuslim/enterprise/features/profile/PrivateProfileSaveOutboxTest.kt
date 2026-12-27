package com.kutchmuslim.enterprise.features.profile

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class PrivateProfileSaveOutboxTest {
    @Test fun roundTripRetainsPayloadRevisionAndAccountIsolation() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val uid = "local-test-" + UUID.randomUUID()
        val payload = PendingMainProfileSave(MainProfileEditBaseline.capture(emptyMap(), 1234L),
            mapOf("name" to "Example", "nested" to listOf(mapOf("value" to true))),
            mapOf("name" to mapOf("gu" to "ઉદાહરણ")),
            listOf(mapOf("type" to "career", "revision" to null)), listOf("career"))
        try {
            PrivateProfileSaveOutbox.put(context, uid, payload)
            val restored = requireNotNull(PrivateProfileSaveOutbox.read(context, uid))
            assertEquals(payload.main, restored.main)
            assertEquals(payload.bilingual, restored.bilingual)
            assertEquals(payload.specialized, restored.specialized)
            assertEquals(payload.modifiedTypes, restored.modifiedTypes)
            assertEquals(payload.token, restored.token)
            assertEquals(1234L, restored.baseline.revision)
            assertTrue(restored.baseline.matches(emptyMap(), 1234L))
            assertFalse(restored.baseline.matches(emptyMap(), 1235L))
            assertNull(PrivateProfileSaveOutbox.read(context, uid + "-other"))
            assertTrue(runCatching { PrivateProfileSaveOutbox.put(context, uid, payload) }.isFailure)
            assertTrue(runCatching { PrivateProfileSaveOutbox.remove(context, uid, "wrong-token") }.isFailure)
            assertNotNull(PrivateProfileSaveOutbox.read(context, uid))
        } finally {
            PrivateProfileSaveOutbox.remove(context, uid, payload.token)
        }
        assertNull(PrivateProfileSaveOutbox.read(context, uid))
    }
}
