package com.kutchmuslim.enterprise.features.home

import com.kutchmuslim.enterprise.core.common.bilingual.BilingualText

/** Only approved public announcements are mapped to the Home feed. */
internal data class HomeUpdate(
    val id: String,
    val text: String,
    val type: String,
    val publishedMillis: Long,
    val title: BilingualText = BilingualText.fromInput(""),
    val description: BilingualText = BilingualText.fromInput("")
) {
    /** Preserve legacy news text, render reviewed bilingual title/description when available. */
    fun displayText(language: String): String {
        if (title.originalText.isBlank()) return text
        return listOf(title.display(language), description.display(language))
            .filter(String::isNotBlank).joinToString(" — ").ifBlank { text }
    }
}

internal fun localizedHomeUpdateType(type: String, language: String): String {
    val gu = language == "gu"
    return when (type.lowercase()) {
        "death", "deathnews" -> if (gu) "અવસાન" else "Death"
        "job" -> if (gu) "નોકરી" else "Job"
        "event" -> if (gu) "કાર્યક્રમ" else "Event"
        "news" -> if (gu) "સમાચાર" else "News"
        else -> if (gu) "સમાચાર" else "Update"
    }
}

/** Null is an unavailable or privacy-suppressed count, NEVER zero. */
internal data class CommunityNumbers(
    val total: Long,
    val poor: Long?,
    val unemployed: Long?,
    val uneducated: Long?,
    val unmarriedWidowDivorced: Long?,
    val disabled: Long?,
    val islamicEducation: Long?,
    val details: Map<String, Long?> = emptyMap(),
    val version: Int = 1,
    val asOf: String? = null
) {
    val verifiedDefinitions: Boolean get() = version >= 2
    fun detail(key: String): Long? = details[key]
}

/**
 * Callable result parsing. Legacy getCommunityStatistics has 7 flat fields.
 * V2 additionally returns age, gender, marital, work, income and quality details.
 */
internal fun communityNumbersFrom(data: Map<*, *>): CommunityNumbers {
    fun count(value: Any?): Long? = when (value) {
        is Number -> value.toLong().takeIf { it >= 0 }
        is String -> value.toLongOrNull()?.takeIf { it >= 0 }
        else -> null
    }
    val total = count(data["total"])
        ?: throw IllegalArgumentException("Statistics response has no valid member total")
    val version = (data["version"] as? Number)?.toInt() ?: 1
    if (version >= 2 && data["ready"] != true) {
        throw IllegalArgumentException("Statistics backfill not complete")
    }
    val rawDetails = data["details"] as? Map<*, *>
    val details = rawDetails?.entries?.mapNotNull { entry ->
        val key = entry.key as? String ?: return@mapNotNull null
        key to count(entry.value)
    }?.toMap().orEmpty()
    return CommunityNumbers(
        total = total,
        poor = count(data["poor"]),
        unemployed = count(data["unemployed"]),
        uneducated = count(data["uneducated"]),
        unmarriedWidowDivorced = count(data["unmarriedWidowDivorced"]),
        disabled = count(data["disabled"]),
        islamicEducation = count(data["islamicEducation"]),
        details = details,
        version = version,
        asOf = data["asOf"]?.toString()
    )
}

internal data class CommunityFilters(
    val taluka: String = "",
    val city: String = "",
    val samaj: String = "",
    val gender: String = ""
) {
    fun callableData(): Map<String, String> = buildMap {
        if (taluka.isNotBlank()) put("taluka", taluka)
        if (city.isNotBlank() && taluka.isNotBlank()) put("city", city)
        if (samaj.isNotBlank()) put("samaj", samaj)
        if (gender.isNotBlank()) put("gender", gender)
    }
}
