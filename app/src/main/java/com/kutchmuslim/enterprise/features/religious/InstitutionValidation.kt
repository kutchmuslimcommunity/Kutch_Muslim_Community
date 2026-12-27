package com.kutchmuslim.enterprise.features.religious

import com.kutchmuslim.enterprise.features.shared.*

/** Form validation independent of the editor and Firebase. */
internal fun institutionValidationError(values: Map<String, String>, gu: Boolean): String? {
    fun value(key: String) = values[key].orEmpty().trim()
        if (listOf("name", "taluka", "cityVillage").any { value(it).isBlank() }) {
            return bilingual(gu, "Name, Taluka and Village are required", "નામ, તાલુકો અને ગામ જરૂરી છે")
        }
        if ((value("latitude").isNotBlank() || value("longitude").isNotBlank()) &&
            coordinates(PublicRecord("", mapOf("latitude" to value("latitude"),
                "longitude" to value("longitude")))) == null) {
            return bilingual(gu, "Enter valid coordinates", "સાચા અક્ષાંશ અને રેખાંશ દાખલ કરો")
        }
        if (value("contactNo").isNotBlank() && !Regex("[6-9][0-9]{9}").matches(value("contactNo"))) {
            return bilingual(gu, "Enter a 10-digit contact number", "10 અંકનો સંપર્ક નંબર દાખલ કરો")
        }
        for (key in listOf("capacity", "totalStudents")) {
            val number = value(key)
            if (number.isNotBlank() && (number.any { it !in '0'..'9' } || (number.toIntOrNull() ?: 0) !in 1..1000000)) {
                return bilingual(gu, "Enter a valid positive capacity or student count (1–1000000).", "1 થી 1000000 વચ્ચે માન્ય ક્ષમતા અથવા વિદ્યાર્થી સંખ્યા દાખલ કરો.")
            }
        }
        if (value("name").trim().length < 2) {
            return bilingual(gu, "Enter an institution name of at least 2 characters.", "ઓછામાં ઓછા 2 અક્ષરનું સંસ્થાનું નામ દાખલ કરો.")
        }
    return null
}
