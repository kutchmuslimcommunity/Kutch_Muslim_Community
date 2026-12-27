package com.kutchmuslim.enterprise.core.common.bilingual

/**
 * Canonical bilingual field contract. Always retain what the member actually typed.
 * A generated counterpart is a suggestion, NOT a verified translation.
 * Empty counterpart means conversion is still unavailable; never invent an equivalent.
 */
data class BilingualText(
    val originalText: String,
    val nameEn: String,
    val nameGu: String,
    val sourceLanguage: String,
    val counterpartStatus: String = "pending"
) {
    companion object {
        private val gujarati = Regex("[\\u0A80-\\u0AFF]")
        private val latin = Regex("[A-Za-z]")

        fun detectLanguage(text: String): String {
            val hasGujarati = gujarati.containsMatchIn(text)
            val hasLatin = latin.containsMatchIn(text)
            return when {
                hasGujarati && hasLatin -> "mixed"
                hasGujarati -> "gu"
                hasLatin -> "en"
                else -> "undetermined"
            }
        }

        /** Read approved bilingual values from Firestore or retain legacy raw fields. */
        fun fromDocument(document: Map<*, *>, field: String): BilingualText {
            val raw = (document[field] as? String).orEmpty().trim()
            val fallback = fromInput(raw)
            val map = (document["bilingualFields"] as? Map<*, *>)?.get(field) as? Map<*, *>
                ?: return fallback
            val original = (map["originalText"] as? String).orEmpty().trim()
            if (original.isEmpty() || original != raw) return fallback
            val language = detectLanguage(original)
            val english = (map["nameEn"] as? String).orEmpty().trim()
            val gujarati = (map["nameGu"] as? String).orEmpty().trim()
            if (english.length > 2000 || gujarati.length > 2000) return fallback
            if (language == "en" && english != original ||
                language == "gu" && gujarati != original) return fallback
            return BilingualText(original, english, gujarati, language,
                (map["counterpartStatus"] as? String).orEmpty().ifBlank { "pending" })
        }

        fun fromInput(raw: String): BilingualText {
            val original = raw.trim()
            val source = detectLanguage(original)
            return BilingualText(
                originalText = original,
                nameEn = if (source == "en") original else "",
                nameGu = if (source == "gu") original else "",
                sourceLanguage = source
            )
        }
    }

    val counterpart: String
        get() = when (sourceLanguage) {
            "en" -> nameGu
            "gu" -> nameEn
            else -> ""
        }

    fun withSuggestion(suggestion: String): BilingualText {
        if (counterpartStatus == "manual" || sourceLanguage !in setOf("en", "gu")) return this
        val candidate = suggestion.trim()
        if (candidate.isEmpty() || candidate == originalText) return copy(counterpartStatus = "unavailable")
        val target = if (sourceLanguage == "en") "gu" else "en"
        if (detectLanguage(candidate) != target) return copy(counterpartStatus = "unavailable")
        return if (sourceLanguage == "en") copy(nameGu = candidate, counterpartStatus = "suggested")
        else copy(nameEn = candidate, counterpartStatus = "suggested")
    }

    fun withManualCounterpart(text: String): BilingualText {
        val value = text.trim()
        return when (sourceLanguage) {
            "en" -> copy(nameGu = value, counterpartStatus = if (value.isEmpty()) "pending" else "manual")
            "gu" -> copy(nameEn = value, counterpartStatus = if (value.isEmpty()) "pending" else "manual")
            else -> this
        }
    }

    /** Use for display only. Missing translations fall back to the original. */
    fun display(language: String): String = asciiDisplayDigits(when (language) {
        "gu" -> nameGu.ifBlank { originalText }
        else -> nameEn.ifBlank { originalText }
    })

    fun toPayload(): Map<String, String> = mapOf(
        "originalText" to originalText,
        "nameEn" to nameEn,
        "nameGu" to nameGu,
        "sourceLanguage" to sourceLanguage,
        "counterpartStatus" to counterpartStatus
    )
}

/** Presentation only: retain stored values and normalize decimal numerals to ASCII. */
fun asciiDisplayDigits(value: String): String = value.map { ch ->
    val digit = Character.digit(ch, 10)
    if (Character.isDigit(ch) && digit in 0..9) ('0' + digit) else ch
}.joinToString("")
