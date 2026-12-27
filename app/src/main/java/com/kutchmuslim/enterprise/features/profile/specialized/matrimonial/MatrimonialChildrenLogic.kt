package com.kutchmuslim.enterprise.features.profile

internal fun matrimonialChildrenRelevant(member: Map<String, Any?>): Boolean {
    val gender = member.str("gender")
    val status = member.str("maritalStatus")
    return when (gender) {
        "Male" -> status in setOf("Married", "Divorced", "Widower", "Widowed")
        "Female" -> status in setOf("Divorced", "Widowed", "Widow")
        else -> false
    }
}
