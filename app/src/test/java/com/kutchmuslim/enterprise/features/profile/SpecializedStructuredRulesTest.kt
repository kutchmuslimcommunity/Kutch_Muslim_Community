package com.kutchmuslim.enterprise.features.profile

import org.junit.Assert.*
import org.junit.Test

class SpecializedStructuredRulesTest {
    private val adult = mapOf<String, Any?>(
        "dob" to "01/01/2000", "gender" to "Female", "maritalStatus" to "Divorced",
        "lookingForJob" to "Yes")
    private val education = listOf(mapOf("qualification" to "Graduate", "passingYear" to "2020"))
    private val jobs = listOf(
        mapOf("employer" to "Alpha", "role" to "Clerk", "startDate" to "01/01/2021",
            "endDate" to "01/12/2022", "currentlyWorkingHere" to "No"),
        mapOf("employer" to "Beta", "role" to "Manager", "startDate" to "01/01/2022",
            "endDate" to "01/12/2023", "currentlyWorkingHere" to "No")
    )
    private val requiredCareer = mapOf(
        "isFresher" to "No", "jobTitle" to "Sales Officer", "industry" to "Insurance",
        "employmentType" to "Full-time", "locationScope" to "Anywhere in Kutch")

    @Test fun `employment overlap is counted only once`() {
        assertEquals(36, totalExperienceMonths(jobs))
    }

    @Test fun `fresher does not require employment history`() {
        val drafts = mapOf("career.educationRecords" to education)
        assertNull(validateStructuredSpecial("career", adult,
            requiredCareer + ("isFresher" to "Yes"), emptyMap(), drafts))
    }

    @Test fun `experienced candidate may save private draft without work history`() {
        val drafts = mapOf("career.educationRecords" to education)
        assertNull(validateStructuredSpecial("career", adult, requiredCareer, emptyMap(), drafts))
    }

    @Test fun `invalid employment dates are refused`() {
        val bad = listOf(jobs[0] + ("endDate" to "01/01/2020"))
        val drafts = mapOf("career.educationRecords" to education, "career.employmentRecords" to bad)
        assertNotNull(validateStructuredSpecial("career", adult, requiredCareer, emptyMap(), drafts))
    }

    @Test fun `job search opt in is necessary`() {
        val drafts = mapOf("career.educationRecords" to education, "career.employmentRecords" to jobs)
        assertNotNull(validateStructuredSpecial("career", adult + ("lookingForJob" to "No"),
            requiredCareer, emptyMap(), drafts))
    }

    @Test fun `female married profile does not show children questions`() {
        assertFalse(matrimonialChildrenRelevant(adult + ("maritalStatus" to "Married")))
        assertTrue(matrimonialChildrenRelevant(adult))
    }

    @Test fun `children gender and age must be provided`() {
        val complete = mapOf("matrimonial.childrenDetails" to
            listOf(mapOf("gender" to "Female", "age" to "8")))
        val incomplete = mapOf("matrimonial.childrenDetails" to
            listOf(mapOf("gender" to "", "age" to "8")))
        assertNull(validateStructuredSpecial("matrimonial", adult,
            mapOf("hasChildren" to "Yes"), emptyMap(), complete))
        assertNotNull(validateStructuredSpecial("matrimonial", adult,
            mapOf("hasChildren" to "Yes"), emptyMap(), incomplete))
    }

    @Test fun `income and partner Other fields appear conditionally`() {
        assertFalse(isSpecialVisible("matrimonial", "incomeRange",
            mapOf("currentlyEarning" to "No"), adult))
        assertTrue(isSpecialVisible("matrimonial", "incomeRange",
            mapOf("currentlyEarning" to "Yes"), adult))
        assertTrue(isSpecialVisible("matrimonial", "partnerLocationOther",
            mapOf("partnerLocation" to "Other"), adult))
    }

    @Test fun `career and matrimonial publishing controls have different visibility`() {
        assertFalse(isSpecialVisible("career", "listingRequest", emptyMap(), adult))
        assertFalse(isSpecialVisible("matrimonial", "listingRequest", emptyMap(), adult))
    }
}
