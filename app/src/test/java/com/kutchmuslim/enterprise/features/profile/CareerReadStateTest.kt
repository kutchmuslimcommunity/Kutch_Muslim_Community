package com.kutchmuslim.enterprise.features.profile

import org.junit.Assert.*
import org.junit.Test

class CareerReadStateTest {
    @Test fun cacheMissDoesNotOpenBlankProfile() {
        assertEquals(CareerReadEvent.CacheMiss, careerSnapshotEvent(false, true, false, emptyMap()))
    }
    @Test fun serverConfirmedMissingOpensNewProfile() {
        assertEquals(CareerReadEvent.Content(emptyMap()), careerSnapshotEvent(false, false, false, emptyMap()))
    }
    @Test fun pendingDeletionIsNotConfirmedMissing() {
        assertEquals(CareerReadEvent.CacheMiss, careerSnapshotEvent(false, false, true, emptyMap()))
    }
    @Test fun cachedExistingProfileLoadsImmediately() {
        val record = mapOf("designation" to "Driver")
        assertEquals(CareerReadEvent.Content(record), careerSnapshotEvent(true, true, false, record))
    }
    @Test fun accessFailureInvalidatesContentOnlyForAuthIssues() {
        assertTrue(CareerReadIssue.ACCESS_DENIED.invalidatesContent)
        assertTrue(CareerReadIssue.SIGN_IN.invalidatesContent)
        assertFalse(CareerReadIssue.TIMEOUT.invalidatesContent)
        assertFalse(CareerReadIssue.UNAVAILABLE.invalidatesContent)
    }
}
