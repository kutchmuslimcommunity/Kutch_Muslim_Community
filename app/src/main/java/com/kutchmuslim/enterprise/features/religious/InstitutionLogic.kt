package com.kutchmuslim.enterprise.features.religious

import com.kutchmuslim.enterprise.features.shared.*
import java.util.Calendar
import java.util.Locale
import kotlin.math.*

internal fun coordinates(record: PublicRecord): Pair<Double, Double>? {
    val lat = record.text("latitude").toDoubleOrNull() ?: return null
    val lon = record.text("longitude").toDoubleOrNull() ?: return null
    return if (lat.isFinite() && lon.isFinite() && lat in -90.0..90.0 && lon in -180.0..180.0)
        lat to lon else null
}

internal fun distanceMeters(a: Double, b: Double, c: Double, d: Double): Double {
    val x = Math.toRadians(c - a)
    val y = Math.toRadians(d - b)
    val h = sin(x / 2).pow(2) + cos(Math.toRadians(a)) * cos(Math.toRadians(c)) * sin(y / 2).pow(2)
    return 6371000 * 2 * atan2(sqrt(h.coerceIn(0.0, 1.0)), sqrt((1 - h).coerceIn(0.0, 1.0)))
}

internal fun prayerMinute(raw: String): Int? {
    val match = Regex("^(\\d{1,2}):(\\d{2})\\s*(AM|PM)?$", RegexOption.IGNORE_CASE)
        .matchEntire(raw.trim()) ?: return null
    var hour = match.groupValues[1].toInt()
    val minute = match.groupValues[2].toInt()
    val suffix = match.groupValues[3].uppercase(Locale.ROOT)
    if (minute !in 0..59 || (suffix.isEmpty() && hour !in 0..23) ||
        (suffix.isNotEmpty() && hour !in 1..12)) return null
    if (suffix.isNotEmpty()) hour = hour % 12 + if (suffix == "PM") 12 else 0
    return hour * 60 + minute
}

internal fun nextPrayer(record: PublicRecord, now: Calendar = Calendar.getInstance()): Pair<String, String>? {
    val current = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE)
    for (offset in 0..1) {
        val day = (now.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, offset) }
        val keys = listOf("fajr", if (day.get(Calendar.DAY_OF_WEEK) == Calendar.FRIDAY) "juma" else "zuhr",
            "asr", "maghrib", "isha")
        val next = keys.mapNotNull { key ->
            prayerMinute(record.text("${key}Jamat"))?.let {
                Triple(key, it, record.text("${key}Jamat"))
            }
        }.filter { offset > 0 || it.second > current }.minByOrNull { it.second }
        if (next != null) return next.first to next.third
    }
    return null
}

internal fun prayerLabel(key: String, gu: Boolean) = if (!gu) key.replaceFirstChar(Char::uppercase) else when (key) {
    "fajr" -> "ફજર"; "zuhr" -> "ઝુહર"; "asr" -> "અસર"
    "maghrib" -> "મગરિબ"; "isha" -> "ઇશા"; else -> "જુમા"
}

internal val institutionCategories = listOf("masjids", "madresas", "trusts")

internal data class InstitutionDirectoryPage(
    val rows: List<PublicRecord> = emptyList(),
    val cursor: String? = null,
    val loading: Boolean = false,
    val loaded: Boolean = false,
    val error: String? = null
) {
    val countLabel: String
        get() = if (!loaded || error != null) "—" else rows.size.toString() + if (cursor != null) "+" else ""
}

internal fun filterInstitutions(rows: List<PublicRecord>, taluka: String, village: String, search: String) = rows.filter {
    (taluka.isBlank() || it.text("taluka") == taluka) &&
        (village.isBlank() || it.text("cityVillage") == village) &&
        it.matchesAnyLanguage(search, "name", "area", "address", "services")
}
