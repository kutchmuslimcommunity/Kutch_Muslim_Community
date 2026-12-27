package com.kutchmuslim.enterprise.features.profile

import com.kutchmuslim.enterprise.core.common.bilingual.BilingualText

/** Only specialized values enter the outbox; census/registration stays read-only. */
internal fun MemberProfileController.saveMatrimonialOnly(baseline: MainProfileEditBaseline) {
    val type = "matrimonial"
    val saved = specialDocuments[type] ?: return
    val defaulted = matrimonialIncomeDefaults(profile, saved)
    val values = sanitizedSpecialValues(type, profile, defaulted, specialDraft)
    val issue = validateSpecialized(type, profile, defaulted, specialDraft)
        ?: validateStructuredSpecial(type, profile, values, saved, structuredDraft)
    if (issue != null) { message = matrimonialIssueText(issue, gu) ?: issue; return }
    val translated = mutableMapOf<String, Map<String, String>>()
    for ((key, spec) in ProfileBilingualFields.specialized[type].orEmpty()) {
        val text = bilingualDraft["special.$type.$key"] ?: continue
        if (text.originalText != values[key].orEmpty().trim() || text == BilingualText.fromDocument(saved, key)) continue
        if (text.originalText.length > spec.second || (text.counterpart.isNotBlank() &&
                BilingualText.detectLanguage(text.counterpart) != (if (text.sourceLanguage == "en") "gu" else "en"))) {
            message = label("Check the translated text. [MATRIMONIAL_TRANSLATION]", "અનુવાદ તપાસો. [MATRIMONIAL_TRANSLATION]"); return
        }
        val payload = text.toPayload()
        if (key in setOf("publicAbout", "publicExpectations") && listOf("originalText", "nameEn", "nameGu").any { !matrimonialSafeListingText(payload[it].orEmpty()) }) {
            message = matrimonialIssueText("MATRIMONIAL_PUBLIC_TEXT_PRIVATE", gu); return
        }
        translated[key] = payload
    }
    val payload = mutableMapOf<String, Any>().apply { putAll(values) }
    if (translated.isNotEmpty()) payload["bilingualFields"] = translated
    payload["listingRequest"] = "Owner Save"
    payload["directSharingVersion"] = "V36"
    payload["incomeDefaultInitialized"] = "Yes"
    payload["faithListingVersion"] = "V34.4"
    payload["childrenDetails"] = if (values["hasChildren"] == "Yes")
        recordsFor(type, "childrenDetails", saved, structuredDraft) else emptyList<Map<String, String>>()
    val revision = MemberProfileRepository.revisionMillis(saved["updatedAt"])
    enqueueProfileSave(PendingMainProfileSave(baseline, emptyMap(), emptyMap(),
        listOf(mapOf("type" to type, "values" to payload, "revision" to revision)), listOf(type)))
}
