package com.kutchmuslim.enterprise.features.shared

import com.kutchmuslim.enterprise.core.common.bilingual.BilingualText

/**
 * A single display adapter for approved/public and owner-authorized records.
 * Values continue to use their original field keys for querying and editing.
 * Translation metadata is used only when its originalText matches the stored value.
 * Absent, stale or invalid metadata falls back to the exact source text.
 * This helper never translates identifiers, phones, dates, or permission fields.
 */
internal fun PublicRecord.localizedText(key: String, language: String): String =
    if (fields[key] is String) BilingualText.fromDocument(fields, key).display(language)
    else text(key)

/** Uses the first populated *canonical* field, not a possibly missing translation. */
internal fun PublicRecord.localizedFirst(language: String, vararg keys: String): String {
    for (key in keys) {
        if (text(key).isNotBlank()) return localizedText(key, language)
    }
    return ""
}

/** Search both approved language variants without changing server-side filter keys. */
internal fun PublicRecord.matchesAnyLanguage(query: String, vararg keys: String): Boolean {
    val term = query.trim()
    if (term.isBlank()) return true
    return keys.any { key ->
        val value = BilingualText.fromDocument(fields, key)
        sequenceOf(value.originalText, value.nameEn, value.nameGu)
            .any { it.contains(term, ignoreCase = true) }
    }
}
