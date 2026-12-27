package com.kutchmuslim.enterprise.features.profile

/** UI-independent allowlist; only human-entered descriptions/names are converted. */
internal object ProfileBilingualFields {
    val main: Map<String, Pair<String, Int>> = mapOf(
        "name" to ("name" to 100), "surname" to ("name" to 100),
        "fatherName" to ("name" to 100), "fatherSurname" to ("name" to 100),
        "motherName" to ("name" to 100), "husbandName" to ("name" to 100),
        "husbandSurname" to ("name" to 100), "brotherName" to ("name" to 100),
        "bio" to ("description" to 500),
        "samajikPosition" to ("description" to 160),
        "politicalPosition" to ("description" to 160)
    )
    val specialized: Map<String, Map<String, Pair<String, Int>>> = mapOf(
        "career" to mapOf(
            "highestQualification" to ("description" to 160), "employerIndustry" to ("description" to 160),
            "employerLocation" to ("description" to 160), "employerIndustryOther" to ("description" to 160),
            "currentEmployer" to ("description" to 160), "department" to ("description" to 160),
            "designation" to ("description" to 160), "currentRole" to ("description" to 160),
            "preferredLocation" to ("description" to 500),
            "jobTitle" to ("description" to 500),
            "skills" to ("description" to 800),
            "careerObjective" to ("description" to 800),
            "professionalIntroduction" to ("description" to 800)
        ),
        "samajik" to mapOf("responsibilities" to ("description" to 800),
            "contribution" to ("description" to 800), "publicIntroduction" to ("description" to 800)),
        "political" to mapOf("responsibilities" to ("description" to 800),
            "publicIntroduction" to ("description" to 800)),
        "other" to mapOf("profileTitle" to ("description" to 100),
            "description" to ("description" to 800), "services" to ("description" to 800)),
        "matrimonial" to mapOf(
            "familyIntroduction" to ("description" to 800),
            "about" to ("description" to 800),
            "expectations" to ("description" to 800),
            "maritalDetails" to ("description" to 800),
            "publicAbout" to ("description" to 400), "publicExpectations" to ("description" to 400)
        ),
        "doctor" to mapOf("clinicName" to ("name" to 100),
            "clinicAddress" to ("description" to 800)),
        "lawyer" to mapOf("officeAddress" to ("description" to 800),
            "services" to ("description" to 800))
    )
    fun mainSpec(key: String) = main[key]
    fun specializedSpec(type: String, key: String) = specialized[type]?.get(key)
}
