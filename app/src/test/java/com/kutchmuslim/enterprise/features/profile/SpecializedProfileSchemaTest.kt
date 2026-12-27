package com.kutchmuslim.enterprise.features.profile

import org.junit.Assert.*
import org.junit.Test

class SpecializedProfileSchemaTest {
    private val adult: Map<String, Any?> = mapOf(
        "dob" to "01/01/2000",
        "gender" to "Female",
        "maritalStatus" to "Single",
        "lookingForJob" to "Yes"
    )

    @Test fun `all requested categories have fields`() {
        listOf("career", "matrimonial", "samajik", "political", "other")
            .forEach { assertTrue(specializedSpecs(it).isNotEmpty()) }
    }

    @Test fun `industry Other shows a custom field only when selected`() {
        assertTrue(isSpecialVisible("career", "industryOther", mapOf("industry" to "Other"), adult))
        assertFalse(isSpecialVisible("career", "industryOther", mapOf("industry" to "Education"), adult))
    }

    @Test fun `only selected height units are shown`() {
        assertTrue(isSpecialVisible("matrimonial", "heightCm", mapOf("heightUnit" to "cm"), adult))
        assertFalse(isSpecialVisible("matrimonial", "heightFeet", mapOf("heightUnit" to "cm"), adult))
        assertTrue(isSpecialVisible("matrimonial", "heightFeet", mapOf("heightUnit" to "ft"), adult))
    }

    @Test fun `invalid partner age range is rejected`() {
        val values = mapOf(
            "matrimonial.partnerAgeMin" to "31",
            "matrimonial.partnerAgeMax" to "25"
        )
        assertNotNull(validateSpecialized("matrimonial", adult, emptyMap(), values))
    }

    @Test fun `career save does not require review or skills`() {
        val valid = mapOf(
            "career.jobTitle" to "Accounts Officer",
            "career.employmentStatus" to "Fresher",
            "career.skills" to "Accounting and Excel",
            "career.locationScope" to "Anywhere in Kutch",
            "career.preferredLocation" to "Bhuj",
            "career.listingRequest" to "Request Review"
        )
        assertNull(validateSpecialized("career", adult, emptyMap(), valid))
        assertNull(validateSpecialized("career", adult, emptyMap(), valid + ("career.skills" to "")))
    }

    @Test fun `hidden custom category data is cleared`() {
        val values = sanitizedSpecialValues(
            "other", adult, emptyMap(), mapOf(
                "other.category" to "Education",
                "other.categoryOther" to "Previous custom label"
            )
        )
        assertEquals("", values["categoryOther"])
    }

    @Test fun `career owner can save regardless of job seeking preference without review`() {
        val job = mapOf(
            "career.jobTitle" to "Accounts Officer",
            "career.employmentStatus" to "Fresher",
            "career.skills" to "Excel and accounting",
            "career.locationScope" to "Anywhere in Kutch"
        )
        for (preference in listOf("Yes", "No")) {
            val member = adult + ("lookingForJob" to preference)
            assertNull(validateSpecialized("career", member, emptyMap(), job))
            assertNull(validateSpecialized("career", member, emptyMap(),
                job + ("career.listingRequest" to "Request Review")))
            assertFalse(isSpecialVisible("career", "listingRequest", emptyMap(), member))
            assertEquals("", sanitizedSpecialValues("career", member, emptyMap(),
                job + ("career.listingRequest" to "Request Review"))["listingRequest"])
            // Owner editing does not bypass field validation or backend publication policy.
            assertNotNull(validateSpecialized("career", member, emptyMap(),
                job + ("career.employmentStatus" to "Invalid status")))
        }
    }

    @Test fun `general member is not prompted for formal appointment`() {
        val values = mapOf("membershipType" to "General Member")
        assertFalse(isSpecialVisible("samajik", "designation", values, adult))
        assertFalse(isSpecialVisible("samajik", "appointmentReference", values, adult))
    }

    @Test fun `volunteers cannot accidentally retain an election year`() {
        val values = sanitizedSpecialValues(
            "political", adult, emptyMap(), mapOf(
                "political.participationType" to "Volunteer",
                "political.electionYear" to "2022"
            )
        )
        assertEquals("", values["electionYear"])
    }

    @Test fun `political election year only applies to elected representatives`() {
        assertFalse(isSpecialVisible("political", "electionYear",
            mapOf("participationType" to "Volunteer"), adult))
        assertTrue(isSpecialVisible("political", "electionYear",
            mapOf("participationType" to "Elected Representative"), adult))
    }
}
