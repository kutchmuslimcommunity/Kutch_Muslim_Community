package com.kutchmuslim.enterprise.features.profile

import java.util.Calendar

internal fun nextPossibleDonation(
    lastDate: String,
    gender: String
): Calendar? {
    val last = parseDate(lastDate) ?: return null

    val interval = when (gender) {
        "Male" -> 90
        "Female" -> 120
        else -> return null
    }

    return (last.clone() as Calendar).apply {
        add(Calendar.DAY_OF_YEAR, interval)
    }
}

internal fun marriageApplicable(
    age: Int?,
    gender: String,
    maritalStatus: String
): Boolean =
    (age ?: -1) >= 18 &&
            gender in listOf("Male", "Female") &&
            (gender == "Male" || maritalStatus != "Married")

internal fun donorApplicable(
    age: Int?,
    gender: String,
    bloodGroup: String
): Boolean =
    age != null && age in 18..65 &&
            gender in listOf("Male", "Female") &&
            Regex("^(A|B|AB|O)[+-]$").matches(bloodGroup)
