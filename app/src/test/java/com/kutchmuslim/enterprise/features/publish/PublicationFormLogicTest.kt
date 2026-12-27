package com.kutchmuslim.enterprise.features.publish

import org.junit.Assert.*
import org.junit.Test
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

class PublicationFormLogicTest {
    private fun date(offset: Int): String = SimpleDateFormat("dd/MM/yyyy", Locale.US).apply { timeZone = TimeZone.getTimeZone("Asia/Kolkata") }.format(Calendar.getInstance(TimeZone.getTimeZone("Asia/Kolkata")).apply { add(Calendar.DAY_OF_MONTH, offset) }.time)
    @Test fun deathRejectsFutureAndInvalidDates() {
        val fields = mapOf("description" to "Test description", "aadhaar" to "12345678", "nameOfDeceased" to "Test member", "date" to date(0))
        assertNull(PublicationFormLogic.validate(0, fields, false))
        assertNotNull(PublicationFormLogic.validate(0, fields + ("date" to date(1)), false))
        assertNotNull(PublicationFormLogic.validate(0, fields + ("date" to "31/02/2024"), false))
        assertNotNull(PublicationFormLogic.validate(0, fields + ("aadhaar" to "1234"), false))
    }
    @Test fun jobRequiresExistingFieldsAndPhone() {
        val fields = mapOf("description" to "Test description", "title" to "Job", "company" to "Test", "location" to "Bhuj", "contact" to "9876543210")
        assertNull(PublicationFormLogic.validate(1, fields, false))
        assertNotNull(PublicationFormLogic.validate(1, fields - "company", false))
        assertNotNull(PublicationFormLogic.validate(1, fields + ("contact" to "123"), false))
    }
    @Test fun eventRejectsPastAndAcceptsFuture() {
        val fields = mapOf("description" to "Test description", "title" to "Event", "date" to date(0))
        assertNull(PublicationFormLogic.validate(2, fields, false))
        assertNull(PublicationFormLogic.validate(2, fields + ("date" to date(1)), false))
        assertNotNull(PublicationFormLogic.validate(2, fields + ("date" to date(-1)), false))
        assertEquals("વિગતો જરૂરી છે", PublicationFormLogic.validate(2, emptyMap(), true))
    }
    @Test fun manualDateContract() {
        assertFalse(PublicationFormLogic.validDate("1/1/2020", true))
        assertFalse(PublicationFormLogic.validDate("29/02/2023", true))
        assertTrue(PublicationFormLogic.validDate("29/02/2024", true))
        assertFalse(PublicationFormLogic.validDate("01/01/1899", true))
        assertFalse(PublicationFormLogic.validDate("01/01/2101", false))
        assertTrue(PublicationFormLogic.validDate(date(0), true))
        assertTrue(PublicationFormLogic.validDate(date(0), false))
    }
    @Test fun serverContractAndPayload() {
        val job = mapOf("title" to "Driver", "company" to "Fixture", "location" to "Bhuj", "contact" to "9876543210", "description" to "Valid description")
        assertNotNull(PublicationFormLogic.validate(1, job + ("description" to "Test"), false))
        assertNotNull(PublicationFormLogic.validate(1, job + ("contact" to "1234567890"), false))
        assertNotNull(PublicationFormLogic.validate(1, job + ("contact" to "98765 43210"), false))
        assertNotNull(PublicationFormLogic.validate(1, job + ("company" to "a".repeat(201)), false))
        assertEquals("job", PublicationFormLogic.payload(1, job, emptyMap(), true)["kind"])
        assertEquals(true, PublicationFormLogic.payload(1, job, emptyMap(), true)["contactConsent"])
        assertFalse(PublicationFormLogic.payload(0, emptyMap(), emptyMap(), true).containsKey("contactConsent"))
        assertFalse(PublicationFormLogic.fields(job + ("status" to "Approved")).containsKey("status"))
    }
}
