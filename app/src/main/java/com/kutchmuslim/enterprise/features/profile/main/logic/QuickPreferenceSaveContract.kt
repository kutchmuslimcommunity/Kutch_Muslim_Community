package com.kutchmuslim.enterprise.features.profile

/** Wire contract only; saved profile values still come from the existing listener. */
internal object QuickPreferenceSaveContract {
    fun payload(key: String, value: String, revision: Long?): Map<String, Any?>? {
        if (key !in RapidProfileLogic.preferenceByType.values || value !in listOf("Yes", "No") ||
            (revision != null && revision !in 0L..9_007_199_254_740_991L)) return null
        return mapOf("key" to key, "value" to value, "revision" to revision)
    }

    fun acknowledges(data: Any?, key: String, value: String): Boolean {
        val response = data as? Map<*, *> ?: return false
        return response["saved"] == true && response["key"] == key && response["value"] == value
    }
}
