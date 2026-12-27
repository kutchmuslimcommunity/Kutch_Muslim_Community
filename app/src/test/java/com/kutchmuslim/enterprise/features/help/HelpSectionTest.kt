package com.kutchmuslim.enterprise.features.help

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HelpSectionTest {
    @Test fun emergencyIncludesBloodAndAmbulanceOnly() {
        assertEquals(listOf(HelpCategory.BLOOD, HelpCategory.AMBULANCE), KmcHelpSection.EMERGENCY.categories())
    }

    @Test fun assistanceTabsMatchApprovedOrder() {
        assertEquals(listOf(HelpCategory.DOCTORS, HelpCategory.LAWYERS, HelpCategory.LEGAL),
            KmcHelpSection.ASSISTANCE.categories())
    }

    @Test fun lawyerAndLegalHaveSeparateDirectoryTabs() {
        assertEquals(3, HelpCategory.LAWYERS.serverTab)
        assertEquals(4, HelpCategory.LEGAL.serverTab)
    }

    @Test fun helpShowsAllFiveIndependentServices() {
        assertEquals(5, KmcHelpSection.ALL.categories().size)
        assertTrue(KmcHelpSection.ALL.categories().contains(HelpCategory.DOCTORS))
    }
}
