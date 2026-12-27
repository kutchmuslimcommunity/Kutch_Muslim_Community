package com.kutchmuslim.enterprise.features.home

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeFeatureCatalogTest {
    @Test fun approvedFeatureOrderIsExact() {
        assertEquals(listOf("jobs", "matrimonial", "emergency", "assistance", "family",
            "publish", "masjid", "members", "loans", "donation"),
            HomeFeatureCatalog.all.map { it.id })
    }

    @Test fun allCardsHaveBilingualLabelsAndIcons() {
        assertTrue(HomeFeatureCatalog.all.all { it.en.isNotBlank() && it.gu.isNotBlank() && it.emoji.isNotBlank() })
        assertEquals(10, HomeFeatureCatalog.all.map { it.id }.distinct().size)
    }

    @Test fun deferredFinancialFeaturesRemainExplicit() {
        assertEquals(setOf("loans", "donation"),
            HomeFeatureCatalog.all.filter { it.deferred }.map { it.id }.toSet())
    }
}
