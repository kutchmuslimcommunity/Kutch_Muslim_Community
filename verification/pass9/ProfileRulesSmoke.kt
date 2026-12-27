package com.kutchmuslim.enterprise.features.profile

fun main() {
    val member = mapOf<String, Any?>("memberId" to "12345678", "name" to "Test", "surname" to "User",
        "dob" to "01/01/1992", "mobile" to "9876543210")
    check(validateMainProfileDraft(member, emptyList()) == null)
    check(validateMainProfileDraft(member + ("mobile" to "123"), emptyList())?.tab == 0)
    check(validateMainProfileDraft(member + ("fatherAadhaar" to "12345678"), emptyList())?.tab == 1)
    check(validateMainProfileDraft(member, listOf(Dependent("76543210", "A", "Child"), Dependent("76543210", "B", "Child")))?.tab == 1)
    val eligible = member + mapOf("lookingForJob" to "Yes", "maritalStatus" to "Divorced")
    val saved = mapOf<String, Any?>("educationRecords" to listOf(mapOf("qualification" to "Graduate")))
    check(validateStructuredSpecial("career", eligible,
        mapOf("isFresher" to "Maybe", "jobTitle" to "Analyst", "industry" to "IT", "employmentType" to "Full-time", "locationScope" to "Bhuj"),
        saved, emptyMap()) != null)
    check(validateStructuredSpecial("matrimonial", eligible, mapOf("hasChildren" to "Yes"), emptyMap(),
        mapOf("matrimonial.childrenDetails" to listOf(mapOf("age" to "12", "gender" to "Unknown")))) != null)
    println("6 pure Kotlin rule smoke cases passed")
}
