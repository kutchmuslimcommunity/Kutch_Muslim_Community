package com.kutchmuslim.enterprise.features.profile

import org.junit.Assert.*
import org.junit.Test

class CareerExpandedCatalogTest {
    @Test fun `expanded catalog has stable unique IDs and all work categories`() {
        assertEquals(24, careerWorkTypes.size)
        assertTrue(careerRoles.size >= 300)
        assertEquals(careerRoles.size, careerRoles.distinctBy { it.id }.size)
        assertEquals("General Labour", careerWorkTypes.first().id)
        assertTrue(careerWorkTypes.any { it.id == "Science & Research" })
        assertEquals(careerWorkTypes, careerProfileSpecs().first { it.key == "careerTrack" }.choices)
    }
    @Test fun `role matches either language and keeps custom entries`() {
        assertTrue(careerMatchingChoices(careerRoles, "વૈજ્ઞાનિક").any { it.id == "Scientist" })
        assertTrue(careerMatchingChoices(careerRoles, "scientist").any { it.id == "Data Scientist" })
        assertTrue(careerMatchingChoices(careerRoles, "મજૂર").any { it.id == "General Labourer" })
        assertTrue(careerMatchingChoices(careerRoles, "ડ્રાઇવર").any { it.id == "Driver" })
        assertEquals(listOf("Custom rare job", "Driver"), careerSelection("Custom rare job, Driver", true))
    }
}
