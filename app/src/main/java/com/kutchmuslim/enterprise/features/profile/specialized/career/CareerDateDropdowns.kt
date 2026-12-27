package com.kutchmuslim.enterprise.features.profile

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import java.util.Calendar

@Composable
internal fun CareerNumberDropdown(title: String, value: String, gu: Boolean, range: IntRange, change: (String) -> Unit) {
    val options = remember(range) {
        listOf(Triple("", "Not specified", "દર્શાવેલ નથી")) + (if (range.first >= 1900) range.reversed() else range.toList()).map { n ->
            Triple(n.toString(), n.toString(), n.toString())
        }
    }
    CompactSelect(title, value, gu, options, change)
}

/** Keep the existing dd/MM/yyyy storage format; month selections use day 01.
 * Existing exact dates are retained until the member changes a month or year. */
@Composable
internal fun CareerMonthYear(title: String, value: String, gu: Boolean, change: (String) -> Unit) {
    val now = Calendar.getInstance()
    val thisYear = now.get(Calendar.YEAR)
    val thisMonth = now.get(Calendar.MONTH) + 1
    val parsed = parseDate(value)
    val year = parsed?.get(Calendar.YEAR)
    val month = parsed?.let { it.get(Calendar.MONTH) + 1 }
    fun store(y: Int, m: Int) {
        val safeMonth = m.coerceIn(1, if (y == thisYear) thisMonth else 12)
        change("01/" + safeMonth.toString().padStart(2, '0') + "/" + y)
    }
    CareerNumberDropdown("$title · " + (if (gu) "વર્ષ" else "Year"), year?.toString().orEmpty(), gu, 1900..thisYear) { next ->
        if (next.isBlank()) change("") else next.toIntOrNull()?.let { store(it, month ?: 1) }
    }
    val en = listOf("January", "February", "March", "April", "May", "June", "July", "August", "September", "October", "November", "December")
    val gj = listOf("જાન્યુઆરી", "ફેબ્રુઆરી", "માર્ચ", "એપ્રિલ", "મે", "જૂન", "જુલાઈ", "ઓગસ્ટ", "સપ્ટેમ્બર", "ઓક્ટોબર", "નવેમ્બર", "ડિસેમ્બર")
    val maxMonth = if ((year ?: thisYear) == thisYear) thisMonth else 12
    val options = (1..maxMonth).map { Triple(it.toString(), en[it - 1], gj[it - 1]) }
    CompactSelect("$title · " + (if (gu) "મહિનો" else "Month"), month?.toString().orEmpty(), gu, options) { next ->
        next.toIntOrNull()?.let { store(year ?: thisYear, it) }
    }
}

internal fun careerMonthYearLabel(value: String, gu: Boolean): String {
    val date = parseDate(value) ?: return value
    val months = if (gu) listOf("જાન્યુઆરી", "ફેબ્રુઆરી", "માર્ચ", "એપ્રિલ", "મે", "જૂન", "જુલાઈ", "ઓગસ્ટ", "સપ્ટેમ્બર", "ઓક્ટોબર", "નવેમ્બર", "ડિસેમ્બર")
        else listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
    return months[date.get(Calendar.MONTH)] + " " + date.get(Calendar.YEAR)
}
