package com.kutchmuslim.enterprise.features.profile

internal fun MemberProfileController.setMatrimonialVisibility(publish: Boolean) {
    if (!authenticated || publishingMatrimonial || editing) return
    val saved = specialDocuments["matrimonial"] ?: return
    if (publish) {
        if (!marriageApplicable(currentAge(profile.str("dob")), profile.str("gender"),
                profile.str("maritalStatus")) || profile.str("interestedInMarriage") != "Yes") {
            message = label("Enable Interested in Marriage in Personal first",
                "સૌપ્રથમ Personal માં લગ્નની પસંદગી ચાલુ કરો")
            return
        }
        val consent = saved["photoConsent"]?.toString().orEmpty()
        if (consent !in listOf("Yes", "No")) {
            message = label("Choose Photo Consent: Yes or No, then save",
                "ફોટાની સંમતિ હા અથવા ના પસંદ કરીને સાચવો")
            return
        }
        val issue = validateSpecialized("matrimonial", profile, saved,
            mapOf("matrimonial.listingRequest" to "Request Review"))
            ?: validateStructuredSpecial("matrimonial", profile,
                sanitizedSpecialValues("matrimonial", profile, saved, emptyMap()),
                saved, emptyMap())
        if (issue != null) {
            message = issue
            return
        }
    }
    publishingMatrimonial = true
    message = null
    val existingRevision = MemberProfileRepository.revisionMillis(saved["updatedAt"])
    // The server validates ownership, one-time activation, eligibility,
    // privacy consent and revision before changing directory visibility.
    MemberProfileRepository.changeMatrimonialVisibility(publish, existingRevision) { result ->
        if (MemberProfileRepository.currentUid() != verifiedUid) return@changeMatrimonialVisibility
        publishingMatrimonial = false
        if (result == null) {
            message = label("Unable to change visibility. Reload and retry.",
                "સ્થિતિ બદલી શકાઈ નથી. ફરી લોડ કરીને પ્રયાસ કરો.")
        } else {
            val status = result["status"] as? String
            val millis = (result["updatedAtMillis"] as? Number)?.toLong()
            if (status in listOf("published", "hidden") && millis != null) {
                specialDocuments["matrimonial"] = saved +
                    ("status" to status) +
                    ("updatedAt" to MemberProfileRepository.timestampFromMillis(millis))
                message = if (status == "published")
                    label("Matrimonial profile published", "લગ્ન પ્રોફાઇલ પ્રકાશિત થઈ")
                else label("Matrimonial profile hidden", "લગ્ન પ્રોફાઇલ છુપાવાઈ")
            } else {
                message = label("Please reload your profile", "કૃપા કરીને પ્રોફાઇલ ફરી લોડ કરો")
                specialDocuments.remove("matrimonial")
                specialReloadNonce++
            }
        }
    }
}

