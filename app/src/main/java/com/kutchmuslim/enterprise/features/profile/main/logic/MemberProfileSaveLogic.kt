package com.kutchmuslim.enterprise.features.profile

import com.kutchmuslim.enterprise.core.common.bilingual.BilingualText
import kotlinx.coroutines.*

internal fun MemberProfileController.saveAll() {
    if (!outboxReady || !authenticated || !editing || saving || pendingMainSave != null || quickSaving || uploadingPhoto || loadingDependentId != null ||
        loading || error != null) return

    val baseline = editBaseline
    if (baseline == null || !baseline.matches(
            profile, MemberProfileRepository.revisionMillis(profile["updatedAt"])
        )) {
        message = label(
            "Profile changed elsewhere. Keep a copy of your edits, then cancel and reopen Edit.",
            "પ્રોફાઇલમાં અન્યત્ર ફેરફાર થયો છે. તમારા ફેરફારની નકલ રાખો, પછી રદ કરીને ફરી સંપાદન કરો."
        )
        return
    }

    if (selectedTab == 3 && specializedPageOpen && selectedSpecial == "matrimonial") {
        saveMatrimonialOnly(baseline)
        return
    }
    val birth = field("dob")
    val currentAge = currentAge(birth)
    val mobile = field("mobile")
    val donationDate = field("lastBloodDonationDate")
    val canDonate = donorApplicable(currentAge, field("gender"), field("bloodGroup"))

    val entered = profile.toMutableMap().apply {
        draft.forEach { (key, value) -> this[key] = value }
    }
    val catalogEdits = mutableMapOf<String, Map<String, Any>>()
    val customValues = mutableMapOf<String, String>()
    for (key in profileCustomCatalogKeys) {
        if (key == "disabilityType" && field("hasDisability") == "No") continue
        if (field(key) == "Other") {
            val raw = draft["other.$key"].orEmpty().trim()
            val text = bilingualDraft["catalog.$key"] ?: BilingualText.fromInput(raw)
            if (raw.length !in 2..80 || text.originalText != raw || text.sourceLanguage !in setOf("en", "gu") ||
                raw.any { it.isISOControl() } || text.counterpart.length > 80 || !MemberProfileDependentLogic.validDraft(text)) {
                selectedTab = if (key == "samaj") 1 else if (key in setOf("education", "islamicQualification", "occupation")) 2 else 0
                message = label("Enter a valid custom value in English or Gujarati.", "અંગ્રેજી અથવા ગુજરાતીમાં માન્ય અન્ય વિકલ્પ લખો."); return
            }
            customValues[key] = raw
            catalogEdits[key] = mapOf("mode" to "custom", "bilingual" to text.toPayload())
            entered[key] = raw
        }
    }
    validateMainProfileDraft(entered, dependentDraft.toList(), profile, customValues.keys)?.let { issue ->
        selectedTab = issue.tab
        message = label(issue.en, issue.gu)
        return
    }
    // The validator above rejects unknown/invalid ages.
    val verifiedAge = requireNotNull(currentAge)

    val marriageAllowed = marriageApplicable(
        verifiedAge,
        field("gender"),
        field("maritalStatus")
    )

    val donorStatus = if (canDonate) {
        field("contactForBloodDonation")
    } else {
        "No"
    }

    val nextDate = if (
        donorStatus == "Yes" &&
        donationDate.isNotBlank()
    ) {
        nextPossibleDonation(
            donationDate,
            field("gender")
        )?.let(::printDate).orEmpty()
    } else {
        ""
    }

    // A deliberate Save on the Career editor also applies the disclosed default
    // sharing policy to older profiles, even when no other field was changed.
    val saveOpenCareer = selectedTab == 3 && specializedPageOpen &&
        selectedSpecial == "career" && "career" in specialDocuments && (verifiedAge >= 18)
    val saveOpenMatrimonial = selectedTab == 3 && specializedPageOpen &&
        selectedSpecial == "matrimonial" && "matrimonial" in specialDocuments && field("interestedInMarriage") == "Yes"
    val modifiedTypesForSave = (modifiedSpecial.filterValues { it }.keys +
        (if (saveOpenCareer) setOf("career") else emptySet<String>()) +
        (if (saveOpenMatrimonial) setOf("matrimonial") else emptySet<String>())).toList()
    val memberForSpecial = profile.toMutableMap().apply {
        draft.forEach { (key, value) -> this[key] = value }
        if (saveOpenCareer) this["lookingForJob"] = "Yes"
    }
    for (type in modifiedTypesForSave) {
        val savedSpecial = specialDocuments[type]
        if (savedSpecial == null) {
            selectedTab = 3
            selectedSpecial = type
            specializedPageOpen = true
            message = label("Specialized profile is not loaded. Retry first.",
                "વિશિષ્ટ પ્રોફાઇલ લોડ થઈ નથી. ફરી પ્રયત્ન કરો.")
            return
        }
        val careerIssue = if (type == "career") careerV33Issue(sanitizedSpecialValues(type, memberForSpecial, savedSpecial, specialDraft)) else null
        val matrimonialTextIssue = if (type == "matrimonial" && listOf("publicAbout", "publicExpectations").any { key ->
            val translated = bilingualDraft["special.matrimonial.$key"] ?: return@any false
            val payload = translated.toPayload()
            listOf("originalText", "nameEn", "nameGu").any { !matrimonialSafeListingText(payload[it]?.toString().orEmpty()) }
        }) "MATRIMONIAL_PUBLIC_TEXT_PRIVATE" else null
        val issue = matrimonialTextIssue ?: careerIssueText(careerIssue, gu) ?: validateSpecialized(type, memberForSpecial, savedSpecial, specialDraft)
            ?: validateStructuredSpecial(
                type, memberForSpecial,
                sanitizedSpecialValues(type, memberForSpecial, savedSpecial, specialDraft),
                savedSpecial, structuredDraft
            )
        if (issue != null) {
            selectedTab = 3
            selectedSpecial = type
            specializedPageOpen = true
            message = if (type == "matrimonial") matrimonialIssueText(issue, gu) ?: issue else careerIssueText(issue, gu) ?: issue
            return
        }
    }

    val dependentIds = dependentDraft.map { it.memberId.trim() }
    val updated = mutableMapOf<String, Any>(
        "name" to field("name").trim(),
        "surname" to field("surname").trim(),
        "dob" to birth,
        "mobile" to mobile,
        "gender" to field("gender"),
        "bloodGroup" to field("bloodGroup"),
        "maritalStatus" to if (verifiedAge < 18)
            "Single" else field("maritalStatus"),
        "hasDisability" to field("hasDisability"),
        "disabilityType" to field("disabilityType"),
        "disabilityPercentage" to
                field("disabilityPercentage"),
        "interestedInMarriage" to if (
            marriageAllowed
        ) field("interestedInMarriage") else "No",
        "lookingForJob" to if (verifiedAge >= 18)
            field("lookingForJob") else "No",
        "contactForBloodDonation" to donorStatus,
        "lastBloodDonationDate" to donationDate,
        "nextWholeBloodDonationDate" to nextDate,
        "showPhotoInMatrimonial" to
                field("showPhotoInMatrimonial"),
        "fatherName" to field("fatherName").trim(),
        "fatherSurname" to
                field("fatherSurname").trim(),
        "fatherAadhaar" to field("fatherAadhaar"),
        "fatherMobile" to field("fatherMobile"),
        "isFatherAlive" to field("isFatherAlive"),
        "motherName" to field("motherName").trim(),
        "motherAadhaar" to field("motherAadhaar"),
        "isMotherAlive" to field("isMotherAlive"),
        "husbandName" to field("husbandName").trim(),
        "husbandSurname" to
                field("husbandSurname").trim(),
        "husbandAadhaar" to field("husbandAadhaar"),
        "brotherName" to field("brotherName").trim(),
        "brotherMobile" to field("brotherMobile"),
        "samaj" to field("samaj").trim(),
        "taluka" to field("taluka"),
        "cityVillage" to field("cityVillage").trim(),
        "education" to if (verifiedAge < 3)
            "Not Applicable (Under 3)"
        else field("education"),
        "islamicQualification" to if (
            verifiedAge < 3
        ) "Not Applicable (Under 3)"
        else field("islamicQualification"),
        "occupation" to when {
            verifiedAge < 3 -> "Infant"
            verifiedAge < 18 -> "Student"
            else -> field("occupation")
        },
        "monthlyIncome" to if (verifiedAge < 18)
            "No Income"
        else field("monthlyIncome"),
        "dependentDetails" to dependentDraft.map {
            mapOf(
                "memberId" to it.memberId.trim(),
                "name" to it.name.trim(),
                "relation" to it.relation.trim(),
                "registered" to it.registered,
                "linkStatus" to "pendingVerification"
            )
        },
        "dependentsPendingMemberIds" to dependentIds
    )

    // Server-owned fields, derived statistics and mobile/DOB cannot be
    // changed via ordinary Profile Save. These require verified workflows.
    if (field("mobile") != profile.str("mobile") ||
        field("dob") != profile.str("dob")) {
        selectedTab = 0
        message = label(
            "Mobile and date of birth need a separate verified change process.",
            "મોબાઇલ નંબર અને જન્મ તારીખ બદલવા અલગ ચકાસણી જરૂરી છે."
        )
        return
    }
    val editableKeys = setOf(
        "name", "surname", "gender", "bloodGroup", "maritalStatus",
        "hasDisability", "disabilityType", "disabilityPercentage",
        "interestedInMarriage", "lookingForJob", "contactForBloodDonation",
        "lastBloodDonationDate", "showPhotoInMatrimonial", "fatherName",
        "fatherSurname", "fatherAadhaar", "fatherMobile", "isFatherAlive",
        "motherName", "motherAadhaar", "isMotherAlive", "husbandName",
        "husbandSurname", "husbandAadhaar", "brotherName", "brotherMobile",
        "samaj", "taluka", "cityVillage", "education",
        "islamicQualification", "occupation", "monthlyIncome"
    )
    val changedMain = updated.filterKeys { it in editableKeys }
        .filter { (key, value) -> profile.str(key) != value.toString() }
        .toMutableMap<String, Any>()
    // Never rewrite unrelated, age-derived fields or preferences on ordinary Save.
    // Preferences have their own authorized rapid-action callable.
    for (key in listOf("interestedInMarriage", "lookingForJob", "contactForBloodDonation")) {
        changedMain.remove(key)
    }
    for (key in listOf("maritalStatus", "monthlyIncome")) {
        if (field(key) == profile.str(key)) changedMain.remove(key)
    }
    // An explicit disability opt-out clears only its dependent fields. An
    // unrelated edit must not erase old disability information.
    if (field("hasDisability") == "No" && profile.str("hasDisability") != "No") {
        for (key in listOf("disabilityType", "disabilityPercentage")) {
            if (profile.str(key).isNotEmpty()) changedMain[key] = ""
            else changedMain.remove(key)
        }
    }
    // Explicit catalog selection, not an implicit rewrite of historic data.
    for (key in profileCustomCatalogKeys) {
        if (key in customValues) changedMain[key] = customValues.getValue(key)
        else if (key in changedMain) catalogEdits[key] = mapOf("mode" to "standard")
    }
    for (key in listOf("education", "islamicQualification", "occupation")) {
        if (field(key) == profile.str(key) && key !in customValues) {
            changedMain.remove(key); catalogEdits.remove(key)
        } else if (key !in customValues && options(key, verifiedAge, field("gender")).none { it.id == field(key) }) {
            selectedTab = 2
            message = label("Select an eligible education or occupation option.", "શિક્ષણ અથવા વ્યવસાય માટે માન્ય વિકલ્પ પસંદ કરો.")
            return
        }
    }
    if (catalogEdits.isNotEmpty()) changedMain["catalogSelectionEdit"] = catalogEdits.toMap()
    // Server controls actual relationship verification and derived IDs.
    if (!MemberProfileDependentLogic.sameRows(dependentDraft.toList(), getDependents(profile))) {
        changedMain["dependentDetails"] = dependentDraft.map { row ->
            val (given, last) = MemberProfileDependentLogic.nameParts(row)
            val surname = if (MemberProfileDependentLogic.inheritsSurname(row.relation)) field("surname").trim() else last.trim()
            val full = com.kutchmuslim.enterprise.features.registration.dependentFullName(given, surname)
            val translations = mutableMapOf<String, Map<String, String>>()
            row.givenDraft?.takeIf { it.originalText == given.trim() }?.let { translations["givenName"] = it.toPayload() }
            val surnameDraft = if (MemberProfileDependentLogic.inheritsSurname(row.relation))
                BilingualText.fromDocument(dependentContext(), "surname") else row.surnameDraft
            surnameDraft?.takeIf { it.originalText == surname }?.let { translations["surname"] = it.toPayload() }
            mapOf("memberId" to row.memberId, "name" to full, "givenName" to given.trim(),
                "surname" to surname, "relation" to row.relation, "registered" to false,
                "linkStatus" to "pendingVerification", "bilingualFields" to translations)
        }
    }
    val bilingualMainChanges = ProfileBilingualFields.main.keys.filterNot { it in setOf("bio", "samajikPosition", "politicalPosition") }.mapNotNull { key ->
        val current = bilingualDraft["main.$key"] ?: return@mapNotNull null
        if (current.originalText != field(key).trim()) return@mapNotNull null
        val old = BilingualText.fromDocument(profile, key)
        if (current == old) null else key to current.toPayload()
    }.toMap()
    val invalidBilingual = bilingualDraft.any { (key, value) ->
        val parts = key.split(".")
        val target = if (parts.firstOrNull() == "main" && parts.size == 2) {
            ProfileBilingualFields.mainSpec(parts[1])
        } else if (parts.firstOrNull() == "special" && parts.size == 3) {
            ProfileBilingualFields.specializedSpec(parts[1], parts[2])
        } else null
        val previous = if (parts.firstOrNull() == "main" && parts.size == 2) {
            BilingualText.fromDocument(profile, parts[1])
        } else if (parts.firstOrNull() == "special" && parts.size == 3) {
            BilingualText.fromDocument(specialDocuments[parts[1]].orEmpty(), parts[2])
        } else null
        // Never block an unrelated Save because of historical unconverted content.
        target != null && value != previous && (value.originalText.length > target.second ||
            (value.counterpart.isNotBlank() &&
                BilingualText.detectLanguage(value.counterpart) !=
                (if (value.sourceLanguage == "en") "gu" else "en")))
    }
    if (invalidBilingual) {
        message = label("Check the translated spelling or text before saving.",
            "સાચવતા પહેલાં અનુવાદ અથવા જોડણી તપાસો.")
        return
    }
    val modifiedTypes = modifiedTypesForSave
    val specialUpdates = mutableListOf<Map<String, Any?>>()
    modifiedTypes.forEach { type ->
        val normalized = sanitizedSpecialValues(
            type, memberForSpecial,
            specialDocuments[type].orEmpty(), specialDraft
        )
        val values = mutableMapOf<String, Any>()
        normalized.forEach { (key, value) -> values[key] = value }
        val translatedSpecial = ProfileBilingualFields.specialized[type].orEmpty().keys.mapNotNull { key ->
            val current = bilingualDraft["special.$type.$key"] ?: return@mapNotNull null
            if (current.originalText != normalized[key].orEmpty().trim()) return@mapNotNull null
            val old = BilingualText.fromDocument(specialDocuments[type].orEmpty(), key)
            if (current == old) null else key to current.toPayload()
        }.toMap()
        if (translatedSpecial.isNotEmpty()) values["bilingualFields"] = translatedSpecial
        if (type == "career") {
            // Backward-compatible wire field; no separate checkbox or review.
            // Only a new owner-initiated Career save applies this default. Never
            // rewrite an already persisted outbox request or silently migrate old data.
            if (memberForSpecial.str("lookingForJob") == "Yes") values["jobsMediaConsent"] = "Yes"
            if (saveOpenCareer) values["jobsMainPhotoConsent"] = "Yes"
            careerExtraRecordKeys.forEach { key -> values[key] = recordsFor(type, key, specialDocuments[type].orEmpty(), structuredDraft) }
            values["educationRecords"] = recordsFor(
                type, "educationRecords", specialDocuments[type].orEmpty(),
                structuredDraft
            )
            values["employmentRecords"] = recordsFor(
                type, "employmentRecords", specialDocuments[type].orEmpty(),
                structuredDraft
            )
        }
        if (type == "matrimonial") {
            values["listingRequest"] = "Owner Save"
            values["childrenDetails"] = if (
                matrimonialChildrenRelevant(memberForSpecial) &&
                normalized["hasChildren"] == "Yes"
            ) recordsFor(
                type, "childrenDetails", specialDocuments[type].orEmpty(),
                structuredDraft
            ) else emptyList<Map<String, String>>()
        }
        val specialRevision = MemberProfileRepository.revisionMillis(specialDocuments[type]?.get("updatedAt"))
        specialUpdates.add(mapOf(
            "type" to type,
            "values" to values,
            "revision" to specialRevision
        ))
    }
    if (changedMain.isEmpty() && specialUpdates.isEmpty() && bilingualMainChanges.isEmpty()) {
        editing = false
        editBaseline = null
        message = label("No changes to save", "સાચવવા માટે કોઈ ફેરફાર નથી")
        return
    }
    val request = PendingMainProfileSave(baseline, changedMain.toMap(), bilingualMainChanges,
        specialUpdates.toList(), modifiedTypes.toList())
    enqueueProfileSave(request)
}

internal fun MemberProfileController.enqueueProfileSave(request: PendingMainProfileSave, accepted: (Boolean) -> Unit = {}) {
    if (!outboxReady || !authenticated || saving || pendingMainSave != null) { accepted(false); return }
    // A durable replay must always carry the original non-null server revision.
    if (request.baseline.revision == null) {
        message = label("Reload your profile online before saving; its server revision is missing.",
            "સાચવતા પહેલાં પ્રોફાઇલ ઓનલાઇન ફરી લોડ કરો; સર્વર આવૃત્તિ ઉપલબ્ધ નથી.")
        accepted(false)
        return
    }
    saving = true
    conversionScope.launch {
        try {
            withContext(Dispatchers.IO) {
                PrivateProfileSaveOutbox.put(context, verifiedUid, request)
                ProfileSaveWork.enqueuePersisted(context, verifiedUid, request.token)
            }
            if (!authenticated) return@launch
            pendingMainSave = request
            pendingSaveIssue = null
            if (!(selectedTab == 3 && specializedPageOpen && selectedSpecial in setOf("career", "matrimonial"))) specializedPageOpen = false
            editing = false
            conversionJobs.values.forEach { it.cancel() }
            conversionJobs.clear()
            message = label("Saved locally. Waiting for server confirmation.", "સ્થાનિક રીતે સાચવ્યું. સર્વરની પુષ્ટિ બાકી છે.")
            accepted(true)
        } catch (e: CancellationException) { throw e }
        catch (_: Exception) {
            outboxReady = false
            message = label("Could not store pending save safely. Reopen Profile before retrying.",
                "બાકી સાચવણી સુરક્ષિત રીતે સંગ્રહી શકાઈ નથી. ફરી પ્રયત્ન પહેલાં પ્રોફાઇલ ખોલો.")
            accepted(false)
        } finally { saving = false }
    }
}

/** WorkManager is the only network sender for this durable request. */
internal fun MemberProfileController.retryPendingMainSave() {
    val request = pendingMainSave ?: return
    if (!authenticated || saving || pendingWorkerRunning || !outboxReady) return
    pendingSaveIssue = null
    ProfileSaveWork.enqueuePersisted(context, verifiedUid, request.token)
}

internal fun MemberProfileController.cancelPendingMainSave() {
    val request = pendingMainSave ?: return
    if (!authenticated || saving || pendingWorkerRunning || !outboxReady) return
    saving = true
    conversionScope.launch {
        try {
            val removed = withContext(Dispatchers.IO) {
                ProfileSaveWork.discardIfIdle(context, verifiedUid, request.token)
            }
            if (!authenticated || pendingMainSave?.token != request.token) return@launch
            if (removed) {
                pendingMainSave = null
                pendingSaveIssue = null
                editing = editBaseline?.matches(profile, MemberProfileRepository.revisionMillis(profile["updatedAt"])) == true
                message = label("Local pending save discarded. Check server details if a previous attempt was sent.",
                    "સ્થાનિક બાકી સાચવણી રદ થઈ. અગાઉ પ્રયાસ થયો હોય તો સર્વરની વિગતો તપાસો.")
            } else {
                message = label("Save is in progress or already finished. Check sync status.", "સાચવણી ચાલુ છે અથવા પૂર્ણ થઈ છે. સિંક સ્થિતિ તપાસો.")
            }
        } catch (e: CancellationException) { throw e }
        catch (_: Exception) { pendingSaveIssue = label("Could not discard local save. Reopen Profile.", "સ્થાનિક સાચવણી રદ થઈ નથી. ફરી ખોલો.") }
        finally { saving = false }
    }
}

internal fun MemberProfileController.finishBackgroundSave(request: PendingMainProfileSave, confirmed: Boolean) {
    if (!authenticated || pendingMainSave?.token != request.token) return
    pendingMainSave = null
    pendingSaveIssue = null
    pendingWorkerRunning = false
    editing = false
    editBaseline = null
    draft.clear()
    conversionJobs.values.forEach { it.cancel() }
    conversionJobs.clear()
    bilingualDraft.clear()
    dependentDraft.clear()
    specialDraft.clear()
    modifiedSpecial.clear()
    structuredDraft.clear()
    request.modifiedTypes.forEach { specialDocuments.remove(it) }
    if (request.modifiedTypes.isNotEmpty()) specialReloadNonce++
    message = if (confirmed) label("Profile updated successfully", "પ્રોફાઇલ સફળતાપૂર્વક અપડેટ થઈ")
        else label("No pending local save. Check current profile.", "સ્થાનિક બાકી સાચવણી નથી. હાલની પ્રોફાઇલ તપાસો.")
}
