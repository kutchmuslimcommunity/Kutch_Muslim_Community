package com.kutchmuslim.enterprise.features.jobs

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class JobsErrorPresentationTest {
    @Test fun missingAndExpiredSavedContentHaveDistinctRecoveryMessages() {
        for (gu in listOf(false, true)) {
            assertNotEquals(jobsErrorMessage("SAVED_DIRECTORY_MISSING", gu), jobsErrorMessage("CACHE_EXPIRED", gu))
            assertEquals(jobsErrorMessage("SAVED_DIRECTORY_MISSING", gu),
                jobsErrorMessage("No saved directory. Connect once to load this page.", gu))
            assertEquals(jobsErrorMessage("SAVED_DIRECTORY_MISSING", gu),
                jobsErrorMessage("Connect to the internet once to load this directory", gu))
        }
    }

    @Test fun authenticationAndDenialAreDifferentFromRetryableNetworkFailure() {
        for (gu in listOf(false, true)) {
            assertEquals(jobsErrorMessage("UNAUTHENTICATED", gu), jobsErrorMessage("Sign in to view candidates", gu))
            assertEquals(jobsErrorMessage("PERMISSION_DENIED", gu),
                jobsErrorMessage("Directory access is no longer permitted", gu))
            assertNotEquals(jobsErrorMessage("PERMISSION_DENIED", gu), jobsErrorMessage("UNAVAILABLE", gu))
            assertNotEquals(jobsErrorMessage("UNAUTHENTICATED", gu), jobsErrorMessage("UNAVAILABLE", gu))
        }
    }

    @Test fun invalidPageResponseAndRequestHaveSpecificRecovery() {
        for (gu in listOf(false, true)) {
            assertEquals(jobsErrorMessage("INVALID_RESPONSE", gu), jobsErrorMessage("Unexpected directory response", gu))
            assertNotEquals(jobsErrorMessage("INVALID_CURSOR", gu), jobsErrorMessage("INVALID_ARGUMENT", gu))
            assertNotEquals(jobsErrorMessage("INVALID_RESPONSE", gu), jobsErrorMessage("INVALID_CURSOR", gu))
            assertNotEquals(jobsErrorMessage("NOT_FOUND", gu), jobsErrorMessage("UNAVAILABLE", gu))
            assertNotEquals(jobsErrorMessage("DEADLINE_EXCEEDED", gu), jobsErrorMessage("UNAVAILABLE", gu))
        }
    }

    @Test fun symbolicCodeNormalizationDoesNotDependOnDeviceLocale() {
        for (gu in listOf(false, true)) {
            assertEquals(jobsErrorMessage("PERMISSION_DENIED", gu), jobsErrorMessage(" permission-denied ", gu))
            assertEquals(jobsErrorMessage("INVALID_ARGUMENT", gu), jobsErrorMessage("invalid-argument", gu))
            assertEquals(jobsErrorMessage("UNAVAILABLE", gu), jobsErrorMessage("unavailable", gu))
        }
    }

    @Test fun unknownSdkMessagesAreNeverEchoedOrClassifiedByAnEmbeddedCode() {
        val raw = "UNAVAILABLE: phone=9876543210 uid=private-user https://private.example/token"
        for (gu in listOf(false, true)) {
            val fallback = jobsErrorMessage("UNKNOWN", gu)
            assertEquals(fallback, jobsErrorMessage(raw, gu))
            assertEquals(fallback, jobsErrorMessage("", gu))
            assertEquals(fallback, jobsErrorMessage("Unable to load candidates", gu))
            for (secret in listOf("9876543210", "private-user", "private.example", "UNAVAILABLE")) {
                assertFalse(jobsErrorMessage(raw, gu).contains(secret))
            }
        }
    }

    @Test fun everySupportedStateHasGujaratiParityAndNoNonAsciiDigits() {
        val states = listOf("CACHE_EXPIRED", "CACHE_MISS", "UNAUTHENTICATED", "PERMISSION_DENIED",
            "INVALID_RESPONSE", "INVALID_CURSOR", "INVALID_ARGUMENT", "NOT_FOUND", "FAILED_PRECONDITION",
            "UNAVAILABLE", "DEADLINE_EXCEEDED", "RESOURCE_EXHAUSTED", "CANCELLED", "UNKNOWN")
        for (state in states) {
            val en = jobsErrorMessage(state, false)
            val gu = jobsErrorMessage(state, true)
            assertTrue(en.isNotBlank())
            assertTrue(gu.any { it in '\u0A80'..'\u0AFF' })
            assertNotEquals(en, gu)
            for (message in listOf(en, gu)) assertFalse(message.any { it.isDigit() && it !in '0'..'9' })
        }
    }
}
