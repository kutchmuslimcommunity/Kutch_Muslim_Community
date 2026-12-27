package com.kutchmuslim.enterprise.features.profile

/** Pure profile input rules, independent of Compose, data services and current UI state. */
internal data class MainProfileSaveIssue(val tab: Int, val en: String, val gu: String)

internal fun validateMainProfileDraft(
    entered: Map<String, Any?>,
    dependents: List<Dependent>,
    saved: Map<String, Any?>? = null,
    customKeys: Set<String> = emptySet()
): MainProfileSaveIssue? {
    fun field(key: String) = entered.str(key).trim()
    // Match the server's canonical/bilingual contract. Historical untouched
    // text must not block an unrelated edit or be silently truncated.
    val textLabels = linkedMapOf(
        "name" to ("First name" to "નામ"), "surname" to ("Surname" to "અટક"),
        "bio" to ("Bio" to "પરિચય"),
        "samajikPosition" to ("Samajik position" to "સામાજિક હોદ્દો"),
        "politicalPosition" to ("Political position" to "રાજકીય હોદ્દો")
    )
    for ((key, labels) in textLabels) {
        val raw = entered.str(key)
        if (saved != null && raw == saved.str(key)) continue
        val limit = requireNotNull(ProfileBilingualFields.mainSpec(key)).second
        val tab = if (key == "name" || key == "surname") 0 else 2
        if (raw.length > limit) {
            return MainProfileSaveIssue(tab,
                "${labels.first} must be $limit characters or fewer",
                "${labels.second} માં વધુમાં વધુ $limit અક્ષર હોવા જોઈએ")
        }
        if (Regex("[\\x00-\\x08\\x0b\\x0c\\x0e-\\x1f\\x7f]").containsMatchIn(raw) ||
            (tab == 0 && raw.any { it == '\r' || it == '\n' || it == '\t' })) {
            return MainProfileSaveIssue(tab,
                "Check the text in ${labels.first} before saving",
                "સાચવતાં પહેલાં ${labels.second} નું લખાણ તપાસો")
        }
    }
    fun changed(key: String) = if (saved == null) entered.containsKey(key) else field(key) != saved.str(key).trim()
    if (changed("samaj") && "samaj" !in customKeys && com.kutchmuslim.enterprise.features.registration.RegistrationCatalog.samaj.none {
            it.id == field("samaj") && it.id != "Other"
        }) {
        return MainProfileSaveIssue(1, "Select an existing Samaj option", "હાલનો માન્ય સમાજ પસંદ કરો")
    }
    if (changed("taluka") || changed("cityVillage")) {
        val catalog = com.kutchmuslim.enterprise.features.registration.RegistrationCatalog
        if (catalog.taluka.none { it.id == field("taluka") } ||
            ("cityVillage" !in customKeys && catalog.villages(field("taluka")).none { it.id == field("cityVillage") && it.id != "Other" })) {
            return MainProfileSaveIssue(0, "Select a Taluka and a City / Village within it", "તાલુકો અને તે તાલુકાનું શહેર / ગામ પસંદ કરો")
        }
    }
    if (changed("maritalStatus")) {
        val status = field("maritalStatus")
        val wife = field("gender") == "Male" && status == "Married"
        val husband = field("gender") == "Female" && status in setOf("Married", "Widowed")
        if ((!wife && (field("wifeAadhaar").isNotBlank() || dependents.any { it.relation == "Wife" })) ||
            (!husband && (field("husbandAadhaar").isNotBlank() || dependents.any { it.relation == "Husband" }))) {
            return MainProfileSaveIssue(1, "Correct or remove the incompatible spouse reference before changing marital status.", "વૈવાહિક સ્થિતિ બદલતાં પહેલાં અસંગત જીવનસાથીની કડી સુધારો અથવા દૂર કરો.")
        }
        if (field("gender") == "Female" && status == "Married" && field("interestedInMarriage") == "Yes")
            return MainProfileSaveIssue(0, "Turn off marriage interest in Quick Preferences first.", "પહેલા ઝડપી પસંદગીમાં લગ્નમાં રસ બંધ કરો.")
    }
    if (changed("bloodGroup")) {
        if (field("bloodGroup") !in setOf("A+", "A-", "B+", "B-", "AB+", "AB-", "O+", "O-", "Don't Know")) {
            return MainProfileSaveIssue(0, "Select a valid blood group", "માન્ય બ્લડ ગ્રુપ પસંદ કરો")
        }
        if (field("bloodGroup") == "Don't Know" && field("contactForBloodDonation") == "Yes") {
            return MainProfileSaveIssue(0, "Turn off blood donation in Quick Preferences before selecting an unknown blood group.", "અજ્ઞાત બ્લડ ગ્રુપ પસંદ કરતાં પહેલાં ઝડપી પસંદગીમાં રક્તદાન બંધ કરો.")
        }
    }
    if (listOf("hasDisability", "disabilityType", "disabilityPercentage").any(::changed)) {
        if (field("hasDisability") !in setOf("Yes", "No") ||
            (field("hasDisability") == "Yes" &&
                (("disabilityType" !in customKeys && field("disabilityType") !in setOf("Physical", "Visual", "Hearing", "Speech", "Mental")) ||
                 field("disabilityPercentage") !in setOf("0-20%", "21-40%", "41-60%", "61-80%", "81-100%")))) {
            return MainProfileSaveIssue(0, "Select a valid disability type and percentage. Custom types require verified catalog editing.", "માન્ય દિવ્યાંગતા પ્રકાર અને ટકાવારી પસંદ કરો. અન્ય પ્રકાર માટે ચકાસાયેલ કેટલોગ સુધારો જરૂરી છે.")
        }
    }
    val memberId = field("memberId")
    if (field("name").isBlank() || field("surname").isBlank()) {
        return MainProfileSaveIssue(0, "First name and surname are required", "નામ અને અટક ફરજિયાત છે")
    }
    if (currentAge(field("dob")) == null) {
        return MainProfileSaveIssue(0, "Invalid date of birth", "અમાન્ય જન્મતારીખ")
    }
    if (!Regex("^[0-9]{10}$").matches(field("mobile"))) {
        return MainProfileSaveIssue(0, "Enter a valid 10-digit mobile number", "માન્ય 10 અંકનો મોબાઇલ નંબર દાખલ કરો")
    }
    val donationDate = field("lastBloodDonationDate")
    if (donationDate.isNotBlank() && parseDate(donationDate) == null) {
        return MainProfileSaveIssue(0, "Enter a valid last donation date", "છેલ્લા રક્તદાનની સાચી તારીખ દાખલ કરો")
    }
    val familyIds = listOf("fatherAadhaar", "motherAadhaar", "husbandAadhaar")
        .map(::field).filter(String::isNotBlank)
    if (listOf("fatherAadhaar", "motherAadhaar", "husbandAadhaar").any(::changed) &&
        (familyIds.any { !Regex("^[0-9]{8}$").matches(it) || it == memberId } ||
        familyIds.distinct().size != familyIds.size)) {
        return MainProfileSaveIssue(1, "Check family Member IDs", "પરિવારના સભ્ય ID તપાસો")
    }
    // Historical incomplete rows must not block saving an unrelated field.
    if (saved == null || !MemberProfileDependentLogic.sameRows(dependents, getDependents(saved))) {
        if (dependents.isNotEmpty() && !MemberProfileDependentLogic.eligible(entered)) {
            return MainProfileSaveIssue(1, "Dependents are available for eligible earning adults", "આશ્રિતોની વિગતો પાત્ર કમાતા પુખ્ત સભ્યો માટે છે")
        }
        if (dependents.size > 20 || dependents.any {
                !MemberProfileDependentLogic.validReference(entered, it, dependents) || it.name.isBlank() || it.name.length > 100 ||
                    !MemberProfileDependentLogic.validDraft(it.givenDraft) || !MemberProfileDependentLogic.validDraft(it.surnameDraft)
            }) {
            return MainProfileSaveIssue(1, "Check dependent ID, name and relationship", "આશ્રિતના ID, નામ અને સંબંધ તપાસો")
        }
    }
    return null
}
