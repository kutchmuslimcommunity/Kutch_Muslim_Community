package com.kutchmuslim.enterprise.features.profile

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

internal fun parseDate(value: String): Calendar? {
    return try {
        val date = SimpleDateFormat(
            "dd/MM/yyyy", Locale.ROOT
        ).apply { isLenient = false }.parse(value)
            ?: return null

        Calendar.getInstance().apply {
            time = date
            if (get(Calendar.YEAR) < 1900 ||
                after(Calendar.getInstance())
            ) return null
        }
    } catch (_: Exception) {
        null
    }
}

internal fun currentAge(dob: String): Int? {
    val birth = parseDate(dob) ?: return null
    val now = Calendar.getInstance()

    var age = now.get(Calendar.YEAR) -
            birth.get(Calendar.YEAR)

    if (now.get(Calendar.MONTH) < birth.get(Calendar.MONTH) ||
        (now.get(Calendar.MONTH) == birth.get(Calendar.MONTH) &&
                now.get(Calendar.DAY_OF_MONTH) <
                birth.get(Calendar.DAY_OF_MONTH))
    ) age--

    return age.takeIf { it in 0..126 }
}

internal fun dateFromDigits(input: String): String {
    val digits = input.filter { it in '0'..'9' }.take(8)
    return buildString {
        digits.forEachIndexed { index, char ->
            if (index == 2 || index == 4) append('/')
            append(char)
        }
    }
}

internal fun printDate(date: Calendar): String =
    SimpleDateFormat(
        "dd/MM/yyyy", Locale.ROOT
    ).format(date.time)
