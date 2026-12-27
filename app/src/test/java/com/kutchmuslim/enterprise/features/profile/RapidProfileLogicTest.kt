package com.kutchmuslim.enterprise.features.profile

import org.junit.Assert.*
import org.junit.Test

class RapidProfileLogicTest {
    @Test fun onlyOwnSavedYesEnablesPage() {
        for ((type, key) in RapidProfileLogic.preferenceByType) {
            for (value in listOf("Yes", "No", "")) {
                assertEquals(value == "Yes", RapidProfileLogic.enabled(type) { if (it == key) value else "" })
            }
            assertFalse(RapidProfileLogic.enabled(type) { "yes" })
        }
    }
    @Test fun choicesAreIndependentAndOtherRemainsAvailable() {
        assertTrue(RapidProfileLogic.enabled("career") { if (it == "lookingForJob") "Yes" else "No" })
        assertFalse(RapidProfileLogic.enabled("doctor") { if (it == "lookingForJob") "Yes" else "No" })
        assertTrue(RapidProfileLogic.enabled("other") { "" })
        assertFalse(RapidProfileLogic.enabled("unknown") { "Yes" })
    }
}
