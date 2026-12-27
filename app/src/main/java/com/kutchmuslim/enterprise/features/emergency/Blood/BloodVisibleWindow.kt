package com.kutchmuslim.enterprise.features.emergency.blood

/** Snapshot-local index: same first matching row and ten-row window as the previous scan. */
internal class BloodVisibleWindow(private val rows: List<BloodDonor>) {
    private val positions = HashMap<String, Int>().apply {
        rows.forEachIndexed { index, row -> putIfAbsent(row.id, index) }
    }
    fun ids(keys: List<Any>): List<String> {
        val start = keys.mapNotNull { (it as? String)?.let(positions::get) }.minOrNull() ?: 0
        val from = (start - 2).coerceAtLeast(0)
        return rows.subList(from, minOf(from + 10, rows.size)).map { it.uid }.distinct()
    }
}
