package com.kutchmuslim.enterprise.features.profile

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProfileSaveRetryPolicyTest {
    @Test fun transientErrorsUseBoundedRetries() {
        for (code in listOf("UNAVAILABLE", "DEADLINE_EXCEEDED", "RESOURCE_EXHAUSTED", "INTERNAL", "UNKNOWN", "CANCELLED")) {
            assertTrue(ProfileSaveRetryPolicy.shouldRetry(code, 0))
            assertTrue(ProfileSaveRetryPolicy.shouldRetry(code, 6))
            assertFalse(ProfileSaveRetryPolicy.shouldRetry(code, 7))
        }
    }
    @Test fun conflictsAndPermanentRejectionsNeverAutomaticallyReplay() {
        for (code in listOf("ABORTED", "INVALID_ARGUMENT", "FAILED_PRECONDITION", "PERMISSION_DENIED", "UNAUTHENTICATED", "NOT_FOUND")) {
            assertFalse(ProfileSaveRetryPolicy.shouldRetry(code, 0))
        }
        assertFalse(ProfileSaveRetryPolicy.shouldRetry("UNAVAILABLE", -1))
    }
}
