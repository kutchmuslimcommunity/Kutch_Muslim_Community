package com.kutchmuslim.enterprise.features.religious

import com.kutchmuslim.enterprise.features.shared.PublicRecord
import java.util.Locale

internal data class InstitutionListItem(val record: PublicRecord, val distance: Double?)

/** Compute distances once per snapshot; unknown locations are last, ties deterministic. */
internal fun rankInstitutions(rows: List<PublicRecord>, origin: Pair<Double, Double>?): List<InstitutionListItem> =
    rows.map { row ->
        val point = coordinates(row)
        InstitutionListItem(row, if (origin != null && point != null)
            distanceMeters(origin.first, origin.second, point.first, point.second) else null)
    }.sortedWith(compareBy<InstitutionListItem> { it.distance ?: Double.POSITIVE_INFINITY }
        .thenBy { it.record.text("name").lowercase(Locale.ROOT) }.thenBy { it.record.id })

internal fun institutionDistanceLabel(meters: Double): String = String.format(Locale.ROOT, "%.1f", meters / 1000.0)
