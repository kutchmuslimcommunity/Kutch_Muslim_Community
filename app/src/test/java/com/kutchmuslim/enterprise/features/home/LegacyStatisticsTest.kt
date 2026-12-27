package com.kutchmuslim.enterprise.features.home

import org.junit.Assert.*
import org.junit.Test

class LegacyStatisticsTest {
    @Test fun preservesOriginalCategoriesWithoutCountingMissingIslamicQualification() {
        val stats=legacyStatistics(listOf(
            mapOf("dob" to "01/01/1990","gender" to "Male","monthlyIncome" to "10000","occupation" to "Unemployed","education" to "Primary","hasDisability" to "Yes"),
            mapOf("dob" to "01/01/1990","gender" to "Female","maritalStatus" to "Widowed","islamicQualification" to "Hafiz"),
            mapOf("dob" to "31/02/1990","gender" to "Male","monthlyIncome" to "1000","islamicQualification" to "No")
        ))
        assertEquals(3L,stats.total);assertEquals(1L,stats.poor);assertEquals(1L,stats.unemployed)
        assertEquals(1L,stats.uneducated);assertEquals(1L,stats.unmarriedWidowDivorced)
        assertEquals(1L,stats.disabled);assertEquals(1L,stats.islamicEducation)
        assertFalse(stats.verifiedDefinitions)
    }
}
