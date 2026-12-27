package com.kutchmuslim.enterprise.features.profile

import org.junit.Assert.*
import org.junit.Test

class QuickPreferenceSaveContractTest {
    @Test fun `every Main Profile choice carries its captured revision`() {
        for (key in RapidProfileLogic.preferenceByType.values) {
            for (value in listOf("Yes", "No")) {
                val payload = QuickPreferenceSaveContract.payload(key, value, 123L)!!
                assertEquals(setOf("key", "value", "revision"), payload.keys)
                assertEquals(key, payload["key"])
                assertEquals(value, payload["value"])
                assertEquals(123L, payload["revision"])
            }
        }
    }

    @Test fun `legacy missing timestamp sends explicit null revision`() {
        val payload = QuickPreferenceSaveContract.payload("lookingForJob", "No", null)!!
        assertTrue(payload.containsKey("revision"))
        assertNull(payload["revision"])
    }

    @Test fun `invalid choices and unsafe revisions fail before a request`() {
        assertNull(QuickPreferenceSaveContract.payload("isAdmin", "Yes", null))
        assertNull(QuickPreferenceSaveContract.payload("lookingForJob", "yes", null))
        assertNull(QuickPreferenceSaveContract.payload("lookingForJob", "", null))
        assertNull(QuickPreferenceSaveContract.payload("lookingForJob", "Yes", -1L))
        assertNull(QuickPreferenceSaveContract.payload("lookingForJob", "Yes", Long.MAX_VALUE))
        assertNotNull(QuickPreferenceSaveContract.payload("lookingForJob", "Yes", 0L))
    }

    @Test fun `only explicit acknowledgement of the requested choice succeeds`() {
        val response = mapOf("saved" to true, "key" to "lookingForJob", "value" to "Yes")
        assertTrue(QuickPreferenceSaveContract.acknowledges(response, "lookingForJob", "Yes"))
        for (data in listOf(null, true, emptyMap<String, Any>(), response - "saved",
            response + ("saved" to false), response + ("saved" to "true"),
            response + ("key" to "isDoctor"), response + ("value" to "No"))) {
            assertFalse(QuickPreferenceSaveContract.acknowledges(data, "lookingForJob", "Yes"))
        }
    }
}
