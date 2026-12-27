
package com.kutchmuslim.enterprise.features.emergency.ambulance

import com.kutchmuslim.enterprise.core.common.bilingual.BilingualText
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

internal data class AmbulanceListing(
    val id: String,
    val name: String,
    val location: String,
    val type: String,
    val phone: String
)

internal data class AmbulanceDraft(
    val patientName: String = "",
    val mobile: String = "",
    val pickupLocation: String = "",
    val destination: String = "",
    val requiredDateTime: String = "",
    val notes: String = ""
)

internal object AmbulancePolicy {
    private val mobilePattern = Regex("[6-9][0-9]{9}")

    val bilingualKinds = mapOf(
        "patientName" to "name",
        "pickupLocation" to "place",
        "dropLocation" to "place",
        "notes" to "description"
    )

    fun canonical(
        draft: AmbulanceDraft,
        key: String
    ): String = when (key) {
        "patientName" -> draft.patientName.trim()
        "pickupLocation" -> draft.pickupLocation.trim()
        "dropLocation" -> draft.destination.trim()
        "notes" -> draft.notes.trim()
        else -> ""
    }

    fun validTime(
        value: String,
        now: Long = System.currentTimeMillis()
    ): Boolean {
        if (
            !Regex(
                "\\d{4}-\\d{2}-\\d{2} \\d{2}:\\d{2}"
            ).matches(value)
        ) return false

        val format = SimpleDateFormat(
            "yyyy-MM-dd HH:mm",
            Locale.ROOT
        ).apply {
            isLenient = false
            timeZone = TimeZone.getTimeZone("Asia/Kolkata")
        }

        val parsed = runCatching {
            format.parse(value)
        }.getOrNull() ?: return false

        if (format.format(parsed) != value) return false

        return parsed.time >= now - 30L * 60_000L &&
                parsed.time <= now + 30L * 24L * 60L * 60_000L
    }

    fun valid(draft: AmbulanceDraft): Boolean {
        return draft.patientName.trim().isNotBlank() &&
                draft.patientName.length <= 120 &&
                mobilePattern.matches(draft.mobile) &&
                draft.pickupLocation.trim().isNotBlank() &&
                draft.pickupLocation.length <= 180 &&
                draft.destination.trim().isNotBlank() &&
                draft.destination.length <= 180 &&
                validTime(draft.requiredDateTime.trim()) &&
                draft.notes.length <= 300
    }

    fun bilingualPayload(
        draft: AmbulanceDraft,
        values: Map<String, BilingualText>
    ): Map<String, Map<String, String>>? {
        val result = mutableMapOf<String, Map<String, String>>()

        for ((key, state) in values) {
            if (key !in bilingualKinds) return null

            if (
                state.originalText != canonical(draft, key)
            ) return null

            if (
                state.originalText.isBlank() ||
                state.sourceLanguage !in setOf("en", "gu")
            ) continue

            val target =
                if (state.sourceLanguage == "en") "gu" else "en"

            if (
                state.counterpart.isNotBlank() &&
                BilingualText.detectLanguage(
                    state.counterpart
                ) != target
            ) return null

            result[key] = state.toPayload()
        }

        return result
    }
}
