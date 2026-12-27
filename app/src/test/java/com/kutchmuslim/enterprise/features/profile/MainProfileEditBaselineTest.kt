package com.kutchmuslim.enterprise.features.profile

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MainProfileEditBaselineTest {
    private val original = mapOf("memberId" to "01234567", "bio" to "Original")

    @Test fun `unchanged snapshot can save`() {
        val baseline = MainProfileEditBaseline.capture(original, 100L)
        assertTrue(baseline.matches(original.toMap(), 100L))
        assertEquals(100L, baseline.revision)
    }

    @Test fun `new revision cannot replace edit start revision`() {
        val baseline = MainProfileEditBaseline.capture(original, 100L)
        assertFalse(baseline.matches(original, 101L))
        assertEquals(100L, baseline.revision)
    }

    @Test fun `legacy document change without timestamp blocks overwrite`() {
        val baseline = MainProfileEditBaseline.capture(original, null)
        assertTrue(baseline.matches(original, null))
        assertFalse(baseline.matches(original + ("bio" to "Other"), null))
    }

    @Test fun `snapshot copy is not changed by later top level edits`() {
        val mutable = original.toMutableMap()
        val baseline = MainProfileEditBaseline.capture(mutable, 100L)
        mutable["bio"] = "Other"
        assertFalse(baseline.matches(mutable, 100L))
        assertTrue(baseline.matches(original, 100L))
    }

    @Test fun `missing or different owner snapshot is rejected`() {
        val baseline = MainProfileEditBaseline.capture(original, 100L)
        assertFalse(baseline.matches(emptyMap(), 100L))
        assertFalse(baseline.matches(original + ("memberId" to "12345678"), 100L))
    }
}
