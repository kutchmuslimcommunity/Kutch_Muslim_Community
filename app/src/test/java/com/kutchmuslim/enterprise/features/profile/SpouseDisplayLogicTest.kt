package com.kutchmuslim.enterprise.features.profile

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SpouseDisplayLogicTest {
    private val wife = SpouseDisplayLogic.WifeRow("01234567", "Example wife")
    private val other = SpouseDisplayLogic.WifeRow("12345678", "Other example")

    @Test fun marriedMaleShowsWife() = assertEquals(SpouseDisplayLogic.Role.WIFE, SpouseDisplayLogic.role("Male", "Married"))
    @Test fun marriedFemaleShowsHusband() = assertEquals(SpouseDisplayLogic.Role.HUSBAND, SpouseDisplayLogic.role("Female", "Married"))
    @Test fun widowedFemaleRetainsHusband() = assertEquals(SpouseDisplayLogic.Role.HUSBAND, SpouseDisplayLogic.role("Female", "Widowed"))
    @Test fun singleMaleHidesSpouse() = assertNull(SpouseDisplayLogic.role("Male", "Single"))
    @Test fun divorcedFemaleHidesSpouse() = assertNull(SpouseDisplayLogic.role("Female", "Divorced"))
    @Test fun widowedMaleRetainsRegistrationCondition() = assertNull(SpouseDisplayLogic.role("Male", "Widowed"))
    @Test fun canonicalWifeWins() = assertEquals(wife, SpouseDisplayLogic.wife(wife.memberId, wife.name, listOf(other)))
    @Test fun matchingDependentSuppliesMissingName() = assertEquals(wife, SpouseDisplayLogic.wife(wife.memberId, "", listOf(wife, other)))
    @Test fun legacyWifeDependentSuppliesDisplayOnly() = assertEquals(wife, SpouseDisplayLogic.wife("", "", listOf(wife)))
    @Test fun differentIdNeverSuppliesName() = assertEquals(SpouseDisplayLogic.WifeRow(wife.memberId, ""), SpouseDisplayLogic.wife(wife.memberId, "", listOf(other)))
    @Test fun nameOnlyDoesNotAcquireId() = assertEquals(SpouseDisplayLogic.WifeRow("", wife.name), SpouseDisplayLogic.wife("", wife.name, listOf(other)))
    @Test fun ambiguousDependentsAreNotMerged() = assertEquals(SpouseDisplayLogic.WifeRow("", ""), SpouseDisplayLogic.wife("", "", listOf(wife, other)))
    @Test fun invalidLegacyIdIsNotInferred() = assertEquals(SpouseDisplayLogic.WifeRow("", ""), SpouseDisplayLogic.wife("", "", listOf(wife.copy(memberId = "123"))))
}
