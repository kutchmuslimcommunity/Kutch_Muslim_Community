package com.kutchmuslim.enterprise.features.shared

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.assertEquals
import org.junit.Test

class MigrationRulesTest {
    @Test fun memberIdentifiersMustBeEightDigits() {
        assertTrue(MigrationRules.memberId("10527658"))
        assertFalse(MigrationRules.memberId("1234567"))
        assertFalse(MigrationRules.memberId("1234567a"))
    }
    @Test fun mobileAndFormLengthValidation() {
        assertTrue(MigrationRules.validPhone("9876543210"))
        assertFalse(MigrationRules.validPhone("1234"))
        assertFalse(MigrationRules.nonBlank("  "))
    }
    @Test fun allDatabaseQueriesAreBounded() {
        assertEquals(1,MigrationRules.pageSize(-20))
        assertEquals(20,MigrationRules.pageSize(20))
        assertEquals(25,MigrationRules.pageSize(1000000))
    }
    @Test fun invalidCalendarDatesAreRejected() {
        assertFalse(MigrationRules.validDate("31/02/2026"))
        assertFalse(MigrationRules.validDate("01/01/1890"))
        assertFalse(MigrationRules.validDate("not a date"))
        assertTrue(MigrationRules.validDate("01/01/2020"))
    }
}
