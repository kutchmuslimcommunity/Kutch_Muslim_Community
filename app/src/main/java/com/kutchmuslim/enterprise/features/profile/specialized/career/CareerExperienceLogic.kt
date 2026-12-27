package com.kutchmuslim.enterprise.features.profile

import java.util.Calendar

internal fun careerEmployerDuration(start: String, end: String, current: Boolean): Int? {
    val a = parseDate(start) ?: return null
    val now = Calendar.getInstance()
    val b = if (current) now else parseDate(end) ?: return null
    val first = monthIndex(a)
    val last = monthIndex(b)
    return if (last < first || last > monthIndex(now)) null else last - first
}

private fun monthIndex(c: Calendar): Int =
    c.get(Calendar.YEAR) * 12 + c.get(Calendar.MONTH)

/** Count calendar months once even if two employment records overlap. */
internal fun totalExperienceMonths(records: List<Map<String, String>>): Int {
    val today = Calendar.getInstance()
    val intervals = records.mapNotNull { record ->
        val start = parseDate(record["startDate"].orEmpty()) ?: return@mapNotNull null
        val current = record["currentlyWorkingHere"] == "Yes"
        val end = if (current) today else
            (parseDate(record["endDate"].orEmpty()) ?: return@mapNotNull null)
        if (monthIndex(start) > monthIndex(end)) return@mapNotNull null
        monthIndex(start) to monthIndex(end) + 1
    }.sortedBy { it.first }
    if (intervals.isEmpty()) return 0
    var first = intervals.first().first
    var last = intervals.first().second
    var total = 0
    for (i in 1 until intervals.size) {
        val (from, until) = intervals[i]
        if (from > last) {
            total += last - first
            first = from
            last = until
        } else {
            last = maxOf(last, until)
        }
    }
    return total + last - first
}

internal fun durationLabel(months: Int, gu: Boolean): String {
    val years = months / 12
    val remainder = months % 12
    return if (gu) "$years વર્ષ $remainder મહિના"
        else "$years ${if (years == 1) "year" else "years"} " +
            "$remainder ${if (remainder == 1) "month" else "months"}"
}
