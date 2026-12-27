package com.kutchmuslim.enterprise.features.profile

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

internal data class Dependent(
    val memberId: String = "",
    val name: String = "",
    val relation: String = "",
    val registered: Boolean = false
)
internal fun Map<String, Any?>.str(key: String): String = this[key]?.toString().orEmpty()
internal fun parseDate(value: String): Calendar? = try {
    val result = SimpleDateFormat("dd/MM/yyyy", Locale.ROOT).apply { isLenient = false }.parse(value)
    if (result != null) Calendar.getInstance().apply { time = result } else null
} catch (_: Exception) { null }
internal fun currentAge(dob: String): Int? = parseDate(dob)?.let { 2026 - it.get(Calendar.YEAR) }
internal fun matrimonialChildrenRelevant(member: Map<String, Any?>): Boolean =
    member.str("maritalStatus") in setOf("Divorced", "Widowed", "Widower", "Married")
