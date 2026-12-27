package com.kutchmuslim.enterprise.features.shared

import org.junit.Assert.*
import org.junit.Test

class OfflineContactPolicyTest {
    private val id = "census_" + "a".repeat(24)
    @Test fun onlyApprovedDirectorySubjects() {
        assertTrue(OfflineContactPolicy.eligible("career", id))
        assertTrue(OfflineContactPolicy.eligible("matrimonial", id))
        assertTrue(OfflineContactPolicy.eligible("blood", "legacy_" + "b".repeat(24)))
        assertFalse(OfflineContactPolicy.eligible("members", id))
        assertFalse(OfflineContactPolicy.eligible("blood", "12345678"))
    }
    @Test fun previouslyGrantedContactHasNoClockDeadline() {
        assertTrue(OfflineContactPolicy.permits(true, 1L, 0L))
        assertTrue(OfflineContactPolicy.permits(true, 1000L, 2000L))
    }
    @Test fun missingSessionOrMalformedGrantDenied() {
        assertFalse(OfflineContactPolicy.permits(false, 1000L, 2000L))
        assertFalse(OfflineContactPolicy.permits(true, 0L, 2000L))
        assertFalse(OfflineContactPolicy.permits(true, 1000L, -1L))
    }
}
