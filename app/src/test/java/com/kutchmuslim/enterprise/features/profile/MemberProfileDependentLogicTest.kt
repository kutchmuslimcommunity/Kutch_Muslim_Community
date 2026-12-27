package com.kutchmuslim.enterprise.features.profile

import org.junit.Assert.*
import org.junit.Test

class MemberProfileDependentLogicTest {
    private val profile = mapOf<String, Any?>(
        "memberId" to "01234567", "gender" to "Male", "maritalStatus" to "Married",
        "dob" to "01/01/1990", "monthlyIncome" to "Above ₹1L", "occupation" to "Business",
        "surname" to "Example", "fatherAadhaar" to "00123456", "fatherName" to "Parent",
        "isFatherAlive" to "Yes"
    )

    @Test fun `relationship options reuse registration gender and living rules`() {
        val options = MemberProfileDependentLogic.options(profile).map { it.id }
        assertTrue("Wife" in options)
        assertFalse("Husband" in options)
        assertEquals(10, options.size)
        val female = MemberProfileDependentLogic.options(profile + ("gender" to "Female")).map { it.id }
        assertTrue("Husband" in female)
        assertFalse("Wife" in female)
        assertFalse(MemberProfileDependentLogic.options(profile + ("isFatherAlive" to "No")).any { it.id == "Father" })
    }

    @Test fun `known family member prefill preserves leading zeros and surname`() {
        val father = MemberProfileDependentLogic.local(profile, "Father")!!
        assertEquals("00123456", father.memberId)
        assertEquals("Parent Example", father.name)
        assertEquals("Parent", father.givenName)
        assertEquals("Example", father.surname)
        assertFalse(father.registered)
        assertNull(MemberProfileDependentLogic.local(profile + ("isFatherAlive" to "No"), "Father"))
    }

    @Test fun `exact ID cannot be self duplicate or another family relationship`() {
        val father = MemberProfileDependentLogic.local(profile, "Father")!!
        assertTrue(MemberProfileDependentLogic.validReference(profile, father, listOf(father)))
        assertFalse(MemberProfileDependentLogic.validReference(profile, father, listOf(father, father)))
        val wrong = father.copy(relation = "Son")
        assertFalse(MemberProfileDependentLogic.validReference(profile, wrong, listOf(wrong)))
        val self = father.copy(memberId = "01234567")
        assertFalse(MemberProfileDependentLogic.validReference(profile, self, listOf(self)))
    }

    @Test fun `deceased gender mismatch and eligibility conditions`() {
        assertTrue(MemberProfileDependentLogic.compatible("Father", "Male", "living"))
        assertFalse(MemberProfileDependentLogic.compatible("Father", "Female", "living"))
        assertFalse(MemberProfileDependentLogic.compatible("Father", "Male", "deceased"))
        assertFalse(MemberProfileDependentLogic.compatible("Father", null, "unknown"))
        assertTrue(MemberProfileDependentLogic.eligible(profile))
        assertFalse(MemberProfileDependentLogic.eligible(profile + ("occupation" to "Student")))
        assertFalse(MemberProfileDependentLogic.eligible(profile + ("monthlyIncome" to "No Income")))
    }

    @Test fun `lookup flags never turn unchanged records into edits`() {
        val row = Dependent("00123456", "Parent Example", "Father")
        assertTrue(MemberProfileDependentLogic.sameRows(listOf(row), listOf(row.copy(registered = true))))
        assertFalse(MemberProfileDependentLogic.sameRows(listOf(row), listOf(row.copy(relation = "Brother"))))
    }
}
