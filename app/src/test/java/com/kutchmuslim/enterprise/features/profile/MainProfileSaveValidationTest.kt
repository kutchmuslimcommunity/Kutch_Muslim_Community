package com.kutchmuslim.enterprise.features.profile

import org.junit.Assert.*
import org.junit.Test

class MainProfileSaveValidationTest {
    private val saved = mapOf<String, Any?>(
        "memberId" to "01234567", "name" to "Test", "surname" to "Member",
        "dob" to "01/01/1990", "mobile" to "9876543210"
    )

    @Test fun `supported text accepts exact limit and rejects overflow on correct tab`() {
        for ((key, limit) in mapOf("name" to 100, "surname" to 100, "bio" to 500,
            "samajikPosition" to 160, "politicalPosition" to 160)) {
            assertNull(key, validateMainProfileDraft(saved + (key to "અ".repeat(limit)), emptyList(), saved))
            val issue = validateMainProfileDraft(saved + (key to "અ".repeat(limit + 1)), emptyList(), saved)
            assertNotNull(key, issue)
            assertEquals(key, if (key in listOf("name", "surname")) 0 else 2, issue!!.tab)
        }
    }

    @Test fun `changed text rejects unsafe control characters including DEL`() {
        for (char in listOf('\u0000', '\u0008', '\u000b', '\u000c', '\u001f', '\u007f')) {
            for (key in listOf("name", "surname", "bio", "samajikPosition", "politicalPosition")) {
                assertNotNull(key, validateMainProfileDraft(saved + (key to "Text${char}value"), emptyList(), saved))
            }
        }
    }

    @Test fun `names reject line breaks and tabs while descriptions retain multiline text`() {
        for (key in listOf("name", "surname")) {
            for (separator in listOf("\r", "\n", "\t")) {
                assertNotNull(validateMainProfileDraft(saved + (key to "Test${separator}Name"), emptyList(), saved))
            }
        }
        assertNull(validateMainProfileDraft(saved + ("bio" to "Line one\r\nLine two\tઅ"), emptyList(), saved))
    }

    @Test fun `untouched historical text does not block unrelated save or get truncated`() {
        val historical = saved + mapOf("bio" to "x".repeat(700), "politicalPosition" to "Old\u007fvalue")
        val entered = historical + ("surname" to "Updated")
        assertNull(validateMainProfileDraft(entered, emptyList(), historical))
        assertEquals("x".repeat(700), entered["bio"])
        assertNotNull(validateMainProfileDraft(entered + ("bio" to "y".repeat(700)), emptyList(), historical))
    }

    @Test fun `new description can be cleared and English Gujarati text remains accepted`() {
        val previous = saved + ("bio" to "Old")
        assertNull(validateMainProfileDraft(previous + ("bio" to ""), emptyList(), previous))
        assertNull(validateMainProfileDraft(saved + ("bio" to "Community સેવા"), emptyList(), saved))
    }

    @Test fun `text validation preserves required identity date and dependent checks`() {
        assertNotNull(validateMainProfileDraft(saved + ("name" to " "), emptyList(), saved))
        assertNotNull(validateMainProfileDraft(saved + ("dob" to "31/02/2000"), emptyList(), saved))
        assertNotNull(validateMainProfileDraft(saved, listOf(Dependent("01234567", "Self", "Son")), saved))
    }
    @Test fun `blood group changes match catalog and require donor opt out`() {
        val previous = saved + ("bloodGroup" to "A+")
        assertNull(validateMainProfileDraft(previous + ("bloodGroup" to "Don't Know"), emptyList(), previous))
        assertNotNull(validateMainProfileDraft(previous + ("bloodGroup" to "X+"), emptyList(), previous))
        val donor = previous + ("contactForBloodDonation" to "Yes")
        assertNotNull(validateMainProfileDraft(donor + ("bloodGroup" to "Don't Know"), emptyList(), donor))
    }

    @Test fun `disability details required only when changed`() {
        val previous = saved + ("hasDisability" to "No")
        val changed = previous + mapOf("hasDisability" to "Yes", "disabilityType" to "Visual", "disabilityPercentage" to "21-40%")
        assertNull(validateMainProfileDraft(changed, emptyList(), previous))
        assertNotNull(validateMainProfileDraft(changed + ("disabilityPercentage" to "101%"), emptyList(), previous))
        assertNotNull(validateMainProfileDraft(changed + ("disabilityType" to "Other"), emptyList(), previous))
        val historical = changed + ("disabilityType" to "Legacy custom")
        assertNull(validateMainProfileDraft(historical + ("bio" to "Updated"), emptyList(), historical))
    }
    @Test fun `old dependent ids restore registration names and relations without blocking unrelated save`() {
        val previous = saved + mapOf("dependentsPendingMemberIds" to listOf("08765432", "00012345"),
            "dependentNamesById" to mapOf("08765432" to "Example Member"),
            "dependentRelationsById" to mapOf("08765432" to "Mother"))
        val rows = getDependents(previous)
        assertEquals(Dependent("08765432", "Example Member", "Mother"), rows[0])
        assertEquals(Dependent("00012345"), rows[1])
        assertNull(validateMainProfileDraft(previous + ("bio" to "New biography"), rows, previous))
    }
    @Test fun `changed dependent rows still reject duplicate or wrong relationship`() {
        val previous = saved + mapOf("monthlyIncome" to "Above ₹1L", "gender" to "Male", "occupation" to "Business")
        val row = Dependent("08765432", "Example Member", "Mother")
        assertNull(validateMainProfileDraft(previous, listOf(row), previous))
        assertNotNull(validateMainProfileDraft(previous, listOf(row, row), previous))
        assertNotNull(validateMainProfileDraft(previous, listOf(row.copy(relation = "Husband")), previous))
        assertNotNull(validateMainProfileDraft(previous + ("isMotherAlive" to "No"), listOf(row), previous))
        assertNotNull(validateMainProfileDraft(previous + ("fatherAadhaar" to row.memberId), listOf(row), previous))
    }
    @Test fun `standard location changes require a valid taluka and village pair`() {
        val catalog = com.kutchmuslim.enterprise.features.registration.RegistrationCatalog
        val bhuj = catalog.villages("Bhuj").first { it.id != "Other" }.id
        val anjar = catalog.villages("Anjar").first { it.id != "Other" &&
            catalog.villages("Bhuj").none { b -> b.id == it.id } }.id
        val previous = saved + mapOf("taluka" to "Bhuj", "cityVillage" to bhuj, "samaj" to "Memon")
        assertNull(validateMainProfileDraft(previous + mapOf("taluka" to "Anjar", "cityVillage" to anjar), emptyList(), previous))
        assertEquals(0, validateMainProfileDraft(previous + ("cityVillage" to anjar), emptyList(), previous)?.tab)
        assertEquals(0, validateMainProfileDraft(previous + ("cityVillage" to ""), emptyList(), previous)?.tab)
        assertNull(validateMainProfileDraft(previous + ("samaj" to "Arab"), emptyList(), previous))
        assertEquals(1, validateMainProfileDraft(previous + ("samaj" to "Other"), emptyList(), previous)?.tab)
    }

    @Test fun `unchanged legacy location does not block other edits`() {
        val previous = saved + mapOf("taluka" to "Historical", "cityVillage" to "Historical", "samaj" to "Historical")
        assertNull(validateMainProfileDraft(previous + ("bio" to "Updated"), emptyList(), previous))
    }
}
