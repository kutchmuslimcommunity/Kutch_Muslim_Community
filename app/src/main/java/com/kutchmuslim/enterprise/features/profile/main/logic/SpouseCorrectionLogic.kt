package com.kutchmuslim.enterprise.features.profile

import com.kutchmuslim.enterprise.core.common.bilingual.BilingualText

/** Self-service, owner-only reference edit. The server never edits the target member. */
internal fun MemberProfileController.saveFamilyReference(
    role: String, memberId: String, given: BilingualText, surname: BilingualText,
    alive: String, fatherMobile: String, finished: (Boolean) -> Unit
) {
    val parent = role in setOf("Father", "Mother")
    val baseline = editBaseline
    val roleAllowed = parent ||
        (role == "Wife" && gender == "Male" && maritalStatus == "Married") ||
        (role == "Husband" && gender == "Female" && maritalStatus in setOf("Married", "Widowed"))
    if (!outboxReady || !authenticated || !editing || saving || pendingMainSave != null || quickSaving || uploadingPhoto || loading || error != null ||
        loadingDependentId != null || !roleAllowed || (parent && alive !in setOf("Yes", "No")) ||
        (memberId.isNotEmpty() && (!memberId.matches(Regex("^[0-9]{8}$")) || memberId == profile.str("memberId"))) ||
        given.originalText.isBlank() || !MemberProfileDependentLogic.validDraft(given) ||
        !MemberProfileDependentLogic.validDraft(surname) ||
        (role == "Father" && fatherMobile.isNotEmpty() && !fatherMobile.matches(Regex("^[6-9][0-9]{9}$"))) ||
        baseline == null || !baseline.matches(profile, MemberProfileRepository.revisionMillis(profile["updatedAt"]))) {
        message = label("Check family details or reload Profile and try again.", "પરિવારની વિગતો તપાસો અથવા પ્રોફાઇલ ફરી લોડ કરો.")
        finished(false); return
    }
    val otherEdits = draft.any { (key, value) -> value != profile.str(key) } ||
        !MemberProfileDependentLogic.sameRows(dependentDraft, getDependents(profile)) ||
        modifiedSpecial.values.any { it } || ProfileBilingualFields.main.keys.any { key ->
            bilingualDraft["main.$key"]?.let { it != BilingualText.fromDocument(profile, key) } == true
        }
    if (otherEdits) {
        message = label("Save or cancel your other edits, then reopen Edit to save this family member.", "અન્ય ફેરફારો સાચવો અથવા રદ કરો અને ફરી સંપાદન ખોલો.")
        finished(false); return
    }
    val edit = mapOf(
        "role" to role, "memberId" to memberId, "givenName" to given.originalText,
        "surname" to surname.originalText, "alive" to if (parent) alive else "",
        "fatherMobile" to if (role == "Father" && alive == "Yes") fatherMobile else "",
        "bilingualFields" to mapOf("givenName" to given.toPayload(), "surname" to surname.toPayload())
    )
    enqueueProfileSave(PendingMainProfileSave(baseline, mapOf("familyReferenceEdit" to edit),
        emptyMap(), emptyList(), emptyList()), finished)
}
