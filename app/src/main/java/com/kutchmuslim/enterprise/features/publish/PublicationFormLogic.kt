package com.kutchmuslim.enterprise.features.publish

import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import com.kutchmuslim.enterprise.features.shared.bilingual

/** Pure validation; no UI, network or persistence dependencies. */
internal object PublicationFormLogic {
    fun fields(values: Map<String, String>): Map<String, String> = values.filterKeys {
        it in setOf("aadhaar", "nameOfDeceased", "title", "date", "company", "location", "type", "category", "qualification", "salary", "contact", "ageRange", "gender", "description")
    }
    fun payload(tab: Int, values: Map<String, String>, translations: Map<String, Any>, consent: Boolean): MutableMap<String, Any> =
        mutableMapOf<String, Any>("kind" to listOf("death", "job", "event")[tab], "fields" to fields(values),
            "bilingualFields" to translations).apply { if (tab == 1) put("contactConsent", consent) }

    internal fun validDate(value: String, death: Boolean): Boolean {
        if (!Regex("[0-9]{2}/[0-9]{2}/[0-9]{4}").matches(value) || value.takeLast(4).toInt() !in 1900..2100) return false
        val format = SimpleDateFormat("dd/MM/yyyy", Locale.US).apply { isLenient = false; timeZone = TimeZone.getTimeZone("Asia/Kolkata") }
        val picked = runCatching { format.parse(value)?.time }.getOrNull() ?: return false
        val today = format.parse(format.format(java.util.Date()))!!.time
        return if (death) picked <= today else picked >= today
    }
    fun validate(tab: Int, values: Map<String, String>, gu: Boolean): String? {
        fun value(key: String) = values[key].orEmpty()
        if (value("description").isBlank()) return bilingual(gu, "Description is required", "વિગતો જરૂરી છે")
        if (value("description").trim().length !in 5..1500) return bilingual(gu, "Description must contain 5 to 1500 characters", "વિગતો 5 થી 1500 અક્ષરની હોવી જોઈએ")
        if (values.any { (key, text) -> key != "description" && text.length > 200 }) return bilingual(gu, "A field is too long", "એક વિગત ખૂબ લાંબી છે")
        if (tab == 0 && (!Regex("[0-9]{8}").matches(value("aadhaar")) || value("nameOfDeceased").trim().length < 2 || !validDate(value("date"), true)))
            return bilingual(gu, "Fetch a member and select a valid death date", "સભ્ય શોધો અને અવસાનની સાચી તારીખ પસંદ કરો")
        if (tab == 1 && (listOf("title", "company", "location").any { value(it).isBlank() } || !Regex("[6-9][0-9]{9}").matches(value("contact"))))
            return bilingual(gu, "Title, company, location and 10-digit contact are required", "શીર્ષક, કંપની, સ્થળ અને 10 અંકનો સંપર્ક જરૂરી છે")
        if (tab == 2 && (value("title").isBlank() || !validDate(value("date"), false)))
            return bilingual(gu, "Enter an event title and today or a future date", "કાર્યક્રમનું શીર્ષક અને આજની કે ભવિષ્યની તારીખ દાખલ કરો")
        return null
    }
}
