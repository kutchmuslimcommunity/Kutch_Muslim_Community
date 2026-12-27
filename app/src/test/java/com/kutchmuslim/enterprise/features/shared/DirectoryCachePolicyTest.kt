package com.kutchmuslim.enterprise.features.shared

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Retention is authorization-sensitive and independent of freshness or query cursors. */
class DirectoryCachePolicyTest {
    private val hour = 60L * 60 * 1000

    @Test fun peopleAndLeadershipUseOneHourRetentionAcrossQueryScopes() {
        for (type in listOf("career", "matrimonial", "blood")) {
            assertEquals(hour, DirectoryCachePolicy.retentionMillis(
                "listCommunityCensusDiscoveriesV3", mapOf("type" to type)))
            assertEquals(hour, DirectoryCachePolicy.retentionMillis(
                "listCommunityCensusDiscoveriesV3", mapOf("type" to type, "cursor" to "next", "limit" to 15)))
        }
        assertEquals(hour, DirectoryCachePolicy.retentionMillis("listCommunityLeadershipV2", emptyMap()))
        assertEquals(hour, DirectoryCachePolicy.retentionMillis(
            "listCommunityLeadershipV2", mapOf("taluka" to "Bhuj", "cursor" to "next")))
    }

    @Test fun generalDirectoryRetentionDoesNotChangeWithFiltersOrPaging() {
        assertEquals(24 * hour, DirectoryCachePolicy.retentionMillis(
            "listCommunityPublicListingsV2", mapOf("category" to "job")))
        assertEquals(24 * hour, DirectoryCachePolicy.retentionMillis(
            "listCommunityPublicListingsV2",
            mapOf("category" to "job", "type" to "Full time", "location" to "Bhuj", "salary" to "20000", "cursor" to "next")))
        assertEquals(24 * hour, DirectoryCachePolicy.retentionMillis(
            "listCommunityInstitutionsV2", mapOf("category" to "masjids")))
    }

    @Test fun missingAndInvalidSavedTimesCannotBeRetained() {
        assertFalse(DirectoryCachePolicy.retained(0, hour, hour))
        assertFalse(DirectoryCachePolicy.retained(-1, hour, hour))
        assertFalse(DirectoryCachePolicy.retained(1, 0, hour))
        assertFalse(DirectoryCachePolicy.retained(1, -1, hour))
    }

    @Test fun futureClockValuesFailClosedEvenInsideNominalRetentionWindow() {
        val now = 100_000L
        assertFalse(DirectoryCachePolicy.retained(now + 1, now, hour))
        assertFalse(DirectoryCachePolicy.retained(now + hour, now, hour))
    }

    @Test fun retentionBoundaryIsInclusiveAndExpiresOneMillisecondLater() {
        val savedAt = 100_000L
        assertTrue(DirectoryCachePolicy.retained(savedAt, savedAt, hour))
        assertTrue(DirectoryCachePolicy.retained(savedAt, savedAt + hour - 1, hour))
        assertTrue(DirectoryCachePolicy.retained(savedAt, savedAt + hour, hour))
        assertFalse(DirectoryCachePolicy.retained(savedAt, savedAt + hour + 1, hour))
    }

    @Test fun personPageExpiresBeforeGeneralPageFromSameSyncTime() {
        val savedAt = 100_000L
        val now = savedAt + hour + 1
        val people = DirectoryCachePolicy.retentionMillis(
            "listCommunityCensusDiscoveriesV3", mapOf("type" to "career"))
        val jobs = DirectoryCachePolicy.retentionMillis(
            "listCommunityPublicListingsV2", mapOf("category" to "job"))
        assertFalse(DirectoryCachePolicy.retained(savedAt, now, people))
        assertTrue(DirectoryCachePolicy.retained(savedAt, now, jobs))
        assertFalse(DirectoryCachePolicy.retained(savedAt, savedAt + jobs + 1, jobs))
    }

    @Test fun invalidNegativeRetentionNeverPermitsRows() {
        assertFalse(DirectoryCachePolicy.retained(1, 1, -1))
        assertFalse(DirectoryCachePolicy.retained(1, 2, -1))
        assertTrue(DirectoryCachePolicy.retained(1, 1, 0))
        assertFalse(DirectoryCachePolicy.retained(1, 2, 0))
    }
}
