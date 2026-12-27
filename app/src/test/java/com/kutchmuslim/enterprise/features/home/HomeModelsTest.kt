package com.kutchmuslim.enterprise.features.home

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeModelsTest {
    @Test fun mapsLegacyCountsWithoutInventingAbsentFields() {
        val stats = communityNumbersFrom(mapOf(
            "total" to 123L,
            "poor" to 10,
            "unemployed" to -4,
            "islamicEducation" to "17"
        ))
        assertEquals(123L, stats.total)
        assertEquals(10L, stats.poor)
        assertNull(stats.unemployed)
        assertEquals(17L, stats.islamicEducation)
        assertNull(stats.disabled)
        assertFalse(stats.verifiedDefinitions)
    }

    @Test fun mapsV2DetailsWithPrivacySuppression() {
        val stats = communityNumbersFrom(mapOf(
            "version" to 2,
            "ready" to true,
            "total" to 250,
            "unemployed" to 12,
            "disabled" to null,
            "details" to mapOf("adult" to 200, "male" to 140, "disabled" to null)
        ))
        assertTrue(stats.verifiedDefinitions)
        assertEquals(200L, stats.detail("adult"))
        assertEquals(140L, stats.detail("male"))
        assertNull(stats.disabled)
        assertNull(stats.detail("disabled"))
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsMissingTotal() { communityNumbersFrom(emptyMap<String, Any>()) }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsIncompleteV2() { communityNumbersFrom(mapOf("total" to 0, "version" to 2, "ready" to false)) }

    @Test fun filtersOnlySendChosenDimensions() {
        val filters = CommunityFilters(taluka = "Bhuj", gender = "Female")
        assertEquals(mapOf("taluka" to "Bhuj", "gender" to "Female"), filters.callableData())
    }

    @Test fun cityNeverSentWithoutTaluka() {
        val filters = CommunityFilters(city = "Madhapar")
        assertEquals(emptyMap<String, String>(), filters.callableData())
    }

    @Test fun emptyFiltersMeanWholeCommunity() {
        assertEquals(emptyMap<String, String>(), CommunityFilters().callableData())
    }
}
