package com.kutchmuslim.enterprise.features.registration

import com.kutchmuslim.enterprise.core.common.bilingual.BilingualText
import com.kutchmuslim.enterprise.core.common.bilingual.asciiDisplayDigits

/** Display only: never change canonical catalog IDs, original names or stored metadata. */
internal object RegistrationDisplayCatalog {
    private val education = listOf(
        RegOption("Uneducated", "No formal schooling", "ઔપચારિક શાળાકીય શિક્ષણ નથી"),
        RegOption("Pre-Primary", "Pre-primary", "પૂર્વ પ્રાથમિક"),
        RegOption("Primary", "Primary (Class 1–8)", "પ્રાથમિક (ધોરણ 1–8)"),
        RegOption("Secondary", "Secondary (Class 9–10)", "માધ્યમિક (ધોરણ 9–10)"),
        RegOption("Higher Secondary", "Higher Secondary (Class 11–12)", "ઉચ્ચતર માધ્યમિક (ધોરણ 11–12)"),
        RegOption("ITI", "ITI / Vocational Training", "આઈ.ટી.આઈ. / વ્યાવસાયિક તાલીમ"),
        RegOption("Graduation", "Graduation", "સ્નાતક"), RegOption("Graduate", "Graduate", "સ્નાતક"),
        RegOption("Masters", "Master's Degree", "અનુસ્નાતક"), RegOption("Postgraduate", "Postgraduate", "અનુસ્નાતક"),
        RegOption("Professional", "Professional Education", "વ્યાવસાયિક શિક્ષણ"),
        RegOption("Islamic Education", "Islamic Education", "દીની શિક્ષણ")
    ) + RegistrationCatalog.education
    private fun match(value: String, choices: List<RegOption>): RegOption? {
        val n = RegistrationCatalog.normalized(asciiDisplayDigits(value))
        return choices.firstOrNull { listOf(it.id, it.en, it.gu).any { label -> RegistrationCatalog.normalized(label) == n } }
    }
    fun label(key: String, value: String, language: String, taluka: String = ""): String {
        if (value.isBlank()) return ""
        val scope = match(taluka, RegistrationCatalog.taluka)?.id ?: taluka
        val options = when (key) {
            "education" -> education
            "taluka" -> RegistrationCatalog.taluka
            "samaj" -> RegistrationCatalog.samaj
            "cityVillage" -> RegistrationCatalog.villages(scope) + RegistrationCatalog.taluka
            "occupation" -> RegistrationCatalog.occupation + RegOption("Retired", "Retired", "નિવૃત્ત")
            "gender" -> RegistrationCatalog.gender
            "maritalStatus" -> (RegistrationCatalog.maleStatus + RegistrationCatalog.femaleStatus).distinctBy { it.id }
            else -> emptyList()
        }
        return asciiDisplayDigits(match(value, options)?.label(language) ?: value)
    }
    fun display(document: Map<*, *>, key: String, language: String): String {
        val raw = (document[key] as? String).orEmpty()
        if (raw.isBlank()) return ""
        val scope = (document["taluka"] as? String).orEmpty()
        val localized = label(key, raw, language, scope)
        val text = BilingualText.fromDocument(document, key)
        val translated = if (language == "gu") text.nameGu else text.nameEn
        if (translated.isNotBlank()) {
            // Same-language fallback is not a counterpart; continue to custom data if identical.
            if (translated != raw) return asciiDisplayDigits(translated)
        }
        val pending = (document["pendingCatalogOptions"] as? Map<*, *>)?.get(key) as? Map<*, *>
        val property = if (language == "gu") "nameGu" else "nameEn"
        val custom = if (pending?.get("originalText") == raw) pending?.get(property) as? String else null
        if (!custom.isNullOrBlank()) return asciiDisplayDigits(custom)
        if (document["custom_${key}_originalText"] == raw) {
            val flat = document["custom_${key}_$property"] as? String
            if (!flat.isNullOrBlank()) return asciiDisplayDigits(flat)
        }
        if (document["${key}_original"] == raw) {
            val flat = document["${key}_" + (if (language == "gu") "gujarati" else "english")] as? String
            if (!flat.isNullOrBlank()) return asciiDisplayDigits(flat)
        }
        return localized
    }
}
