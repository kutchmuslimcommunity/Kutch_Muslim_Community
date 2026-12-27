package com.kutchmuslim.enterprise.features.profile

import com.kutchmuslim.enterprise.core.common.bilingual.BilingualText

internal fun MemberProfileController.changeSpecialCounterpart(type: String, record: Map<String, Any?>, key: String, value: String) {
    val draftKey = "special.$type.$key"
    if (draftKey !in bilingualDraft) bilingualDraft[draftKey] = BilingualText.fromDocument(record, key)
    updateCounterpart(draftKey, value)
    modifiedSpecial[type] = true
}

internal fun MemberProfileController.changeSpecialRecords(type: String, key: String, records: List<Map<String, String>>) {
    structuredDraft["$type.$key"] = records
    modifiedSpecial[type] = true
}

internal fun MemberProfileController.refreshSpecialAttachment(type: String, refreshed: Map<String, Any?>) {
    val previous = MemberProfileRepository.revisionMillis(specialDocuments[type]?.get("updatedAt")) ?: -1L
    val next = MemberProfileRepository.revisionMillis(refreshed["updatedAt"]) ?: -1L
    if (next < previous) return
    specialDocuments[type] = refreshed
    if (editing && type == "career") modifiedSpecial[type] = true
}

internal fun MemberProfileController.changeSpecialField(type: String, record: Map<String, Any?>, key: String, value: String) {
    specialDraft["$type.$key"] = value
    ProfileBilingualFields.specializedSpec(type, key)?.let { spec ->
        updateBilingualDraft("special.$type.$key", value, spec.first)
    }
    if (type == "career" && key == "isFresher") updateCareerFresher(record, value)
    if (type == "career" && key == "employmentStatus" && value == "Fresher") {
        specialDraft["career.isFresher"] = "Yes"
        updateCareerFresher(record, "Yes")
    }
    if (type == "career" && key in setOf("expectedPayUnit", "currentPayUnit") && value in setOf("", "Negotiable")) {
        specialDraft["career.${key.removeSuffix("Unit")}Amount"] = ""
    }
    modifiedSpecial[type] = true
}
