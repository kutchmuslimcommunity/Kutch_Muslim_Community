package com.kutchmuslim.enterprise.features.profile

/** Self-reported interests unlock private forms only, never roles or verification. */
internal object RapidProfileLogic {
    val preferenceByType = linkedMapOf(
        "career" to "lookingForJob",
        "matrimonial" to "interestedInMarriage",
        "doctor" to "isDoctor",
        "lawyer" to "isLawyerAdvocate",
        "samajik" to "isCommunityLeader",
        "political" to "isPolitician",
        "blood" to "contactForBloodDonation"
    )

    fun enabled(type: String, value: (String) -> String): Boolean =
        type == "other" || preferenceByType[type]?.let { value(it) == "Yes" } == true
}
