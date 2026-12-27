package com.kutchmuslim.enterprise.features.profile

/** Never feed optimistic values to eligibility checks, writes or published directories. */
internal fun pendingProfileDisplay(saved: Map<String, Any?>, pending: PendingMainProfileSave?): Map<String, Any?> {
    val request = pending ?: return saved
    val result = saved.toMutableMap()
    val names = (saved["bilingualFields"] as? Map<*, *>)?.entries?.associate { it.key.toString() to it.value }?.toMutableMap() ?: mutableMapOf<String, Any?>()
    val visible = setOf("name", "surname", "bloodGroup", "hasDisability", "disabilityType", "disabilityPercentage", "samaj", "taluka", "cityVillage", "education", "islamicQualification", "occupation", "monthlyIncome", "maritalStatus")
    request.main.forEach { (key, value) -> if (key in visible && value is String) result[key] = value }
    request.bilingual.forEach { (key, text) -> if (key in visible) names[key] = text }
    result["bilingualFields"] = names
    val catalog = (saved["pendingCatalogOptions"] as? Map<*, *>)?.entries?.associate { it.key.toString() to it.value }?.toMutableMap() ?: mutableMapOf<String, Any?>()
    (request.main["catalogSelectionEdit"] as? Map<*, *>)?.forEach { (raw, item) ->
        val key = raw as? String ?: return@forEach
        val edit = item as? Map<*, *> ?: return@forEach
        if (key in profileCustomCatalogKeys) {
            if (edit["mode"] == "custom") catalog[key] = edit["bilingual"]
            else catalog.remove(key)
        }
    }
    result["pendingCatalogOptions"] = catalog
    return result
}

/** Presentation only: the durable request remains separate from server documents. */
internal fun pendingCareerDisplay(saved: Map<String, Any?>, pending: PendingMainProfileSave?): Map<String, Any?> {
    val values = pending?.specialized?.firstOrNull { it["type"] == "career" }?.get("values") as? Map<*, *> ?: return saved
    val result = saved.toMutableMap()
    values.forEach { (key, value) -> if (key is String && key != "bilingualFields") result[key] = value }
    val translations = (saved["bilingualFields"] as? Map<*, *>)?.entries?.associate { it.key.toString() to it.value }?.toMutableMap() ?: mutableMapOf<String, Any?>()
    (values["bilingualFields"] as? Map<*, *>)?.forEach { (key, value) -> if (key is String) translations[key] = value }
    result["bilingualFields"] = translations
    return result
}
