package com.kutchmuslim.enterprise.features.profile

import org.junit.Assert.*
import org.junit.Test

class CareerV336FormTest {
    @Test fun employerDatesAndAnnualCtc() {
        assertEquals(26, careerEmployerDuration("01/01/2020", "01/03/2022", false)!!)
        assertEquals(0, careerEmployerDuration("01/01/2020", "01/01/2020", false)!!)
        assertNull(careerEmployerDuration("01/02/2020", "01/01/2020", false))
        assertNull(careerV33Issue(mapOf("employerStartDate" to "01/01/2020", "employerEndDate" to "01/01/2022", "currentAnnualCtc" to "1200000")))
        assertEquals("CAREER_INVALID_EMPLOYER_DATE", careerV33Issue(mapOf("employerEndDate" to "01/01/2022")))
        assertEquals("CAREER_INVALID_EMPLOYER_DATE", careerV33Issue(mapOf("employerStartDate" to "01/01/2020", "employerEndDate" to "01/01/2022", "employmentStatus" to "Employed")))
        assertEquals("CAREER_INVALID_PAY", careerV33Issue(mapOf("expectedAnnualCtc" to "-1")))
    }
    @Test fun catalogAndSeparateCareerPhoto() {
        val specs = careerProfileSpecs().associateBy { it.key }
        assertEquals(500, specs.getValue("jobTitle").maxLength)
        assertEquals(500, specs.getValue("preferredLocation").maxLength)
        assertEquals(careerWorkTypes, specs.getValue("employerIndustry").choices)
        assertTrue(careerMatchingChoices(careerRoles, "વૈજ્ઞાનિક").any { it.en == "Scientist" })
        assertTrue(careerMatchingChoices(careerLocations, "આદિપુર").any { it.id == "Adipur" })
        val uid = "firebase-user-123"
        val path = "specialized_photos/$uid/photo_career_test.jpg"
        assertTrue(SpecializedMediaPaths.careerPhoto(uid, path))
        assertFalse(SpecializedMediaPaths.photo(uid, path))
        assertFalse(SpecializedMediaPaths.careerPhoto("another-uid", path))
    }
}
