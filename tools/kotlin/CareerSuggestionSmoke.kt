package com.kutchmuslim.enterprise.features.profile
fun main() {
    var n = 0
    fun verify(ok: Boolean) { check(ok) { "Check ${n+1} failed" }; n++ }
    val driver = careerRoles.first { it.id == "Driver" }
    verify(careerMatchingChoices(careerRoles, "driver").contains(driver))
    verify(careerMatchingChoices(careerRoles, "ડ્રાઇવર").contains(driver))
    verify(careerMatchingChoices(careerRoles, "  DRIVER  ").contains(driver))
    verify(careerMatchingChoices(careerRoles, "unknownxyz").isEmpty())
    verify(careerMatchingChoices(listOf(driver, driver), "").size == 1)
    verify(careerSelection("Driver, Custom role, Driver", true) == listOf("Driver", "Custom role"))
    verify(careerSelection("a,b", false) == listOf("a,b"))
    verify(careerSelection("", true).isEmpty())
    verify(careerChoiceSelected(listOf("driver"), driver))
    verify(careerChoiceSelected(listOf("ડ્રાઇવર"), driver))
    verify(careerToggleChoice(listOf("Custom role"), driver, true) == listOf("Custom role", "Driver"))
    verify(careerToggleChoice(listOf("ડ્રાઇવર", "Custom role"), driver, true) == listOf("Custom role"))
    verify(careerToggleChoice(listOf("Custom role"), driver, false) == listOf("Driver"))
    verify(careerMatchingChoices(careerLanguageChoices, "કચ્છી").single().id == "Kutchi")
    verify(careerMatchingChoices(careerComputerChoices, "excel").single().id == "MS Excel")
    verify(careerMatchingChoices(careerCourseChoices, "mba").single().id == "MBA")
    verify(careerMatchingChoices(careerDepartmentChoices, "વેચાણ").single().id == "Sales")
    println("$n Career suggestion logic checks passed")
}
