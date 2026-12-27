package com.kutchmuslim.enterprise.features.profile

internal fun isSpecialVisible(
    type: String,
    key: String,
    form: Map<String, String>,
    member: Map<String, Any?>
): Boolean = when {
    type == "career" && key == "employerIndustryOther" -> form["employerIndustry"] == "Other"
    type == "career" && key == "careerTrackOther" -> form["careerTrack"] == "Other"
    type == "career" && key == "listingRequest" -> false // Save publishes automatically
    type == "matrimonial" && key == "listingRequest" -> false // ordinary owner Save publishes eligible details
        key == "industryOther" -> form["industry"] == "Other"
    type == "matrimonial" && key == "partnerEducationOther" -> form["partnerEducation"] == "Other"
    type == "matrimonial" && key == "partnerLocation" -> form["partnerLocationScope"].orEmpty() in setOf("", "Kutch")
    type == "matrimonial" && key == "partnerLocationOther" -> form["partnerLocationScope"].orEmpty() in setOf("", "Kutch") && form["partnerLocation"] == "Other"
    key == "categoryOther" -> form["category"] == "Other"
    type == "career" && key in setOf("currentSalary", "experience") ->
        form["isFresher"] != "Yes" && form["employmentStatus"] != "Fresher"
    type == "matrimonial" && key == "incomeRange" -> form["currentlyEarning"] != "No"
    type == "matrimonial" && key == "incomeOther" ->
        form["currentlyEarning"] != "No" && form["incomeRange"] == "Other"
    type == "matrimonial" && key == "heightCm" -> (form["heightUnit"].orEmpty().ifBlank { "cm" }) == "cm"
    type == "matrimonial" && key in listOf("heightFeet", "heightInches") -> form["heightUnit"] == "ft"
    type == "matrimonial" && key in setOf("selfBeard", "selfSalwarKurta", "partnerHijab", "partnerBurqa") -> member.str("gender") == "Male"
    type == "matrimonial" && key in setOf("selfHijab", "selfBurqa", "partnerBeard", "partnerSalwarKurta") -> member.str("gender") == "Female"
    type == "matrimonial" && key == "maritalDetails" -> matrimonialChildrenRelevant(member)
    type == "matrimonial" && key == "hasChildren" -> member.str("gender") in setOf("Male", "Female")
    type == "matrimonial" && key in listOf("childrenCount", "childrenLivingWith") ->
        form["hasChildren"] == "Yes"
    type == "samajik" && key in listOf("designation", "appointmentReference") ->
        form["membershipType"] !in listOf("General Member", "Volunteer")
    type == "political" && key == "designation" ->
        form["participationType"] !in listOf("Volunteer", "Party Member", "Independent")
    type == "political" && key == "organization" -> form["participationType"] != "Independent"
    type == "political" && key == "electionYear" -> form["participationType"] == "Elected Representative"
    else -> true
}

/** Clear dependent fields that no longer apply so old values cannot leak into directory views. */
internal fun sanitizedSpecialValues(
    type: String,
    member: Map<String, Any?>,
    saved: Map<String, Any?>,
    draft: Map<String, String>
): Map<String, String> {
    val values = specializedSpecs(type).associate { spec ->
        spec.key to specialValue(type, spec.key, saved, draft).trim()
    }
    return values.mapValues { (key, value) ->
        if (isSpecialVisible(type, key, values, member)) value else ""
    }
}
