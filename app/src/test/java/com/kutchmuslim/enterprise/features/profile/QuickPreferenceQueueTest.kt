package com.kutchmuslim.enterprise.features.profile

import org.junit.Assert.*
import org.junit.Test

class QuickPreferenceQueueTest {
    @Test fun immediateSelectionDoesNotChangeSavedValue() {
        val q = QuickPreferenceQueue().enqueue("isDoctor", "Yes", "No")
        assertEquals("Yes", q.value("isDoctor", "No"))
        assertEquals("No", q.value("isPolitician", "No"))
        assertNull(q.active)
    }

    @Test fun duplicateAndInvalidRequestsAreIgnored() {
        val q = QuickPreferenceQueue().enqueue("isDoctor", "Yes", "No")
        assertSame(q, q.enqueue("isDoctor", "No", "No"))
        assertSame(q, q.enqueue("isAdmin", "Yes", "No"))
        assertSame(q, q.enqueue("isPolitician", "No", "No"))
    }

    @Test fun independentRowsQueueWithoutParallelWrites() {
        val q = QuickPreferenceQueue().enqueue("isDoctor", "Yes", "No")
            .start(100).enqueue("isPolitician", "Yes", "No")
        assertEquals("Yes", q.value("isPolitician", "No"))
        assertSame(q, q.start(100))
        val done = q.acknowledge(q.active!!).reconcile({ "Yes" }, false)
        assertEquals("isPolitician", done.start(200).active?.key)
        assertEquals(200L, done.start(200).active?.revision)
    }

    @Test fun snapshotBeforeAcknowledgementWaits() {
        val q = QuickPreferenceQueue().enqueue("isDoctor", "Yes", "No").start(1)
        assertSame(q, q.reconcile({ "Yes" }, false))
        assertTrue(q.acknowledge(q.active!!).reconcile({ "Yes" }, false).pending.isEmpty())
    }

    @Test fun acknowledgementBeforeSnapshotWaits() {
        val q = QuickPreferenceQueue().enqueue("isDoctor", "Yes", "No").start(1)
        val ack = q.acknowledge(q.active!!)
        assertSame(ack, ack.reconcile({ "No" }, false))
        assertTrue(ack.reconcile({ "Yes" }, false).pending.isEmpty())
    }

    @Test fun cacheCannotConfirmAWrite() {
        val q = QuickPreferenceQueue().enqueue("isDoctor", "Yes", "No").start(1)
        val ack = q.acknowledge(q.active!!)
        assertSame(ack, ack.reconcile({ "Yes" }, true))
    }

    @Test fun abandonedRequestCannotAcknowledgeNewRequest() {
        val old = QuickPreferenceQueue().enqueue("isDoctor", "Yes", "No").start(1)
        val fresh = QuickPreferenceQueue().enqueue("isDoctor", "Yes", "No").start(1)
        assertSame(fresh, fresh.acknowledge(old.active!!))
        assertEquals("No", QuickPreferenceQueue().value("isDoctor", "No"))
    }
}
