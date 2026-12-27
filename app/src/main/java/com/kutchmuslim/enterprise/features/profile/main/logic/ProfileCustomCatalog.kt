package com.kutchmuslim.enterprise.features.profile

import com.kutchmuslim.enterprise.core.common.bilingual.BilingualText

internal val profileCustomCatalogKeys = setOf("samaj", "cityVillage", "education", "islamicQualification", "occupation", "disabilityType")

internal fun catalogBilingual(profile: Map<String, Any?>, key: String): BilingualText {
    val raw = profile.str(key)
    val stored = (profile["pendingCatalogOptions"] as? Map<*, *>)?.get(key) as? Map<*, *> ?: return BilingualText.fromInput(raw)
    val original = stored["originalText"] as? String ?: return BilingualText.fromInput(raw)
    if (original != raw) return BilingualText.fromInput(raw)
    val base = BilingualText.fromInput(raw)
    val counterpart = stored[if (base.sourceLanguage == "en") "nameGu" else "nameEn"] as? String ?: ""
    return base.withManualCounterpart(counterpart)
}
