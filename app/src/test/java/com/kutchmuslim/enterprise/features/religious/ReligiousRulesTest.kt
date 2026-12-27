package com.kutchmuslim.enterprise.features.religious

import com.kutchmuslim.enterprise.features.shared.PublicRecord
import org.junit.Assert.*
import org.junit.Test
import java.util.Calendar

class ReligiousRulesTest {
    @Test fun parsesMidnightNoon24HourAndRejectsInvalidTimes() {
        assertEquals(0,prayerMinute("12:00 AM"))
        assertEquals(720,prayerMinute("12:00 PM"))
        assertEquals(1170,prayerMinute("7:30 pm"))
        assertEquals(1170,prayerMinute("19:30"))
        assertNull(prayerMinute("25:10"));assertNull(prayerMinute("12:65 PM"));assertNull(prayerMinute("00:10 AM"))
    }
    @Test fun fridayUsesJumaAndRollsToTomorrow() {
        val record=PublicRecord("a",mapOf("fajrJamat" to "6:00 AM","zuhrJamat" to "12:30 PM","jumaJamat" to "1:30 PM","ishaJamat" to "8:00 PM"))
        val friday=Calendar.getInstance().apply {set(2026,Calendar.NOVEMBER,13,12,0,0)}
        assertEquals("juma",nextPrayer(record,friday)?.first)
        friday.set(Calendar.HOUR_OF_DAY,22)
        assertEquals("fajr",nextPrayer(record,friday)?.first)
    }
    @Test fun noFabricatedScheduleAndValidDistance() {
        assertNull(nextPrayer(PublicRecord("a",emptyMap())))
        assertNull(coordinates(PublicRecord("a",mapOf("latitude" to "NaN","longitude" to "70"))))
        assertEquals(0.0,distanceMeters(23.25,69.66,23.25,69.66),0.001)
        assertEquals(111194.9,distanceMeters(0.0,0.0,0.0,1.0),1.0)
    }
    @Test fun hidesPendingButKeepsOriginalFlutterRecords() {
        assertTrue(PublicRecord("a",emptyMap()).isPublic())
        assertTrue(PublicRecord("a",mapOf("status" to "Approved")).isPublic())
        assertFalse(PublicRecord("a",mapOf("status" to "Pending")).isPublic())
        assertFalse(PublicRecord("a",mapOf("status" to "Rejected")).isPublic())
    }
}
