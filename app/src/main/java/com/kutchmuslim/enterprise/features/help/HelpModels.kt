package com.kutchmuslim.enterprise.features.help

import com.kutchmuslim.enterprise.core.common.bilingual.BilingualText
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

/** Firebase-independent, privacy-reviewed Help directory presentation record. */
internal data class HelpDirectoryItem(
    val id: String,
    val name: String = "",
    val bloodGroup: String = "",
    val gender: String = "",
    val age: String = "",
    val location: String = "",
    val phone: String = "",
    val service: String = "",
    val specialization: String = "",
    val organisation: String = "",
    val timings: String = "",
    val verified: Boolean = false
)

/** Input validation and UI state shared by Help without any Firebase dependency. */
internal data class AmbulanceRequestDraft(
    val patientName: String = "",
    val mobile: String = "",
    val pickupLocation: String = "",
    val destination: String = "",
    val requiredDateTime: String = "",
    val notes: String = ""
)

internal object HelpRequestPolicy {
    private val mobilePattern = Regex("[6-9][0-9]{9}")

    /** Same India-local date rule as the Firebase callable, without Android API-26-only java.time. */
    fun validRequiredDateTime(value: String, nowMillis: Long = System.currentTimeMillis()): Boolean {
        if (!Regex("\\d{4}-\\d{2}-\\d{2} \\d{2}:\\d{2}").matches(value)) return false
        val format = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.ROOT).apply {
            isLenient = false
            timeZone = TimeZone.getTimeZone("Asia/Kolkata")
        }
        val parsed = runCatching { format.parse(value) }.getOrNull() ?: return false
        if (format.format(parsed) != value) return false
        val millis = parsed.time
        return millis >= nowMillis - 30L * 60_000L &&
            millis <= nowMillis + 30L * 24L * 60L * 60_000L
    }

    fun valid(draft: AmbulanceRequestDraft): Boolean =
        draft.patientName.trim().isNotEmpty() && draft.patientName.length <= 120 &&
        mobilePattern.matches(draft.mobile) &&
        draft.pickupLocation.trim().isNotEmpty() && draft.pickupLocation.length <= 180 &&
        draft.destination.trim().isNotEmpty() && draft.destination.length <= 180 &&
        validRequiredDateTime(draft.requiredDateTime.trim()) &&
        draft.notes.length <= 300
}


/** UI grouping: existing server categories and ambulance booking logic are unchanged. */
enum class KmcHelpSection { ALL, EMERGENCY, ASSISTANCE }

internal enum class HelpCategory(val serverTab: Int, val en: String, val gu: String) {
    BLOOD(0, "Blood", "રક્ત"),
    AMBULANCE(1, "Ambulance", "એમ્બ્યુલન્સ"),
    DOCTORS(2, "Doctors", "ડૉક્ટરો"),
    LAWYERS(3, "Lawyers", "વકીલો"),
    LEGAL(4, "Legal", "કાનૂની સેવા")
}

internal fun KmcHelpSection.categories(): List<HelpCategory> = when (this) {
    KmcHelpSection.ALL -> listOf(HelpCategory.BLOOD, HelpCategory.AMBULANCE,
        HelpCategory.DOCTORS, HelpCategory.LAWYERS, HelpCategory.LEGAL)
    KmcHelpSection.EMERGENCY -> listOf(HelpCategory.BLOOD, HelpCategory.AMBULANCE)
    KmcHelpSection.ASSISTANCE -> listOf(HelpCategory.DOCTORS, HelpCategory.LAWYERS,
        HelpCategory.LEGAL)
}

/** Only user-entered descriptive fields are bilingual; phone and time remain canonical. */
internal object AmbulanceBilingualPolicy {
    val kinds = mapOf("patientName" to "name", "pickupLocation" to "place",
        "dropLocation" to "place", "notes" to "description")

    fun canonical(draft: AmbulanceRequestDraft, key: String): String = when (key) {
        "patientName" -> draft.patientName.trim()
        "pickupLocation" -> draft.pickupLocation.trim()
        "dropLocation" -> draft.destination.trim()
        "notes" -> draft.notes.trim()
        else -> ""
    }

    fun payload(draft: AmbulanceRequestDraft, states: Map<String, BilingualText>): Map<String, Map<String, String>>? {
        val result = mutableMapOf<String, Map<String, String>>()
        for ((key, state) in states) {
            if (key !in kinds || state.originalText != canonical(draft, key)) return null
            if (state.originalText.isBlank() || state.sourceLanguage !in setOf("en", "gu")) continue
            val target = if (state.sourceLanguage == "en") "gu" else "en"
            if (state.counterpart.isNotBlank() && BilingualText.detectLanguage(state.counterpart) != target) return null
            result[key] = state.toPayload()
        }
        return result
    }
}
