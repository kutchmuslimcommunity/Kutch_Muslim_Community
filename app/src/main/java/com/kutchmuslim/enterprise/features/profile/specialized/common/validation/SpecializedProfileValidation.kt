package com.kutchmuslim.enterprise.features.profile

import java.util.Calendar

/** Validation for requests, not evidence of medical/role/matrimonial verification. */
internal fun validateSpecialized(
    type: String,
    member: Map<String, Any?>,
    saved: Map<String, Any?>,
    draft: Map<String, String>
): String? {
    val all = specializedSpecs(type)
    val values = all.associate { it.key to specialValue(type, it.key, saved, draft).trim() }
    val requested = type !in setOf("career", "matrimonial") && values["listingRequest"] == "Request Review"
    val year = Calendar.getInstance().get(Calendar.YEAR)
    if (type == "career") {
        val next = values["preferredLocation"].orEmpty()
        val old = saved["preferredLocation"]?.toString().orEmpty()
        if (next.isNotBlank() && next != old) {
            val entries = next.split(',').map { it.trim() }
            if (entries.distinct().size != entries.size || entries.any { entry -> careerPreferredLocations.none { it.id == entry } })
                return "CAREER_INVALID_PREFERRED_LOCATION"
        }
    }

    if (type == "matrimonial" && values["weightKg"].orEmpty().isNotBlank() && (values["weightKg"].orEmpty().any { it !in '0'..'9' } || values["weightKg"]?.toIntOrNull() !in 25..250)) return "MATRIMONIAL_WEIGHT_RANGE"
    for (spec in all) {
        if ((type == "career" && spec.key in setOf("listingRequest", "contactVisibility")) ||
            (type == "matrimonial" && spec.key == "listingRequest")) continue
        val value = values[spec.key].orEmpty()
        if (value.length > spec.maxLength) return "${spec.en}: too many characters"
        if (spec.input == SpecialInput.NUMBER && value.isNotEmpty() && !value.all(Char::isDigit)) {
            return "${spec.en}: numbers only"
        }
        if (spec.input == SpecialInput.DROPDOWN && value.isNotEmpty() &&
            spec.choices.none { it.id == value } &&
            !(type == "career" && spec.key in setOf("highestQualification", "employerIndustry") && value.startsWith("Custom: ")) &&
            (requested || value != saved[spec.key]?.toString())
        ) return "${spec.en}: select a valid option"
        if (requested && spec.requiredForReview && isSpecialVisible(type, spec.key, values, member) && value.isBlank()) {
            return "${spec.en} is required to request review"
        }
    }
    if (values["industry"] == "Other" && requested && values["industryOther"].isNullOrBlank()) {
        return "Please specify the industry"
    }
    if (values["category"] == "Other" && requested && values["categoryOther"].isNullOrBlank()) {
        return "Please specify the category"
    }
    for (key in listOf("servingSince", "memberSince", "electionYear")) {
        val value = values[key].orEmpty()
        if (value.isNotBlank() && (value.length != 4 || value.toIntOrNull() !in 1900..year)) {
            return "${key}: enter a valid year"
        }
    }
    if (type == "matrimonial") {
        if (listOf("publicAbout", "publicExpectations").any { !matrimonialSafeListingText(values[it].orEmpty()) }) return "MATRIMONIAL_PUBLIC_TEXT_PRIVATE"
        if ((currentAge(member.str("dob")) ?: -1) < 18 ||
            !marriageApplicable(currentAge(member.str("dob")), member.str("gender"), member.str("maritalStatus"))
        ) return "Matrimonial profile is not applicable to this member"
        val a = values["partnerAgeMin"].orEmpty().toIntOrNull()
        val b = values["partnerAgeMax"].orEmpty().toIntOrNull()
        if ((values["partnerAgeMin"].orEmpty().isNotBlank() && a == null) ||
            (values["partnerAgeMax"].orEmpty().isNotBlank() && b == null) ||
            (a != null && a !in 18..85) || (b != null && b !in 18..85) ||
            (a != null && b != null && a > b) ||
            (requested && (a == null || b == null))
        ) return "Partner age range must be 18–85 and minimum ≤ maximum"
        // childrenCount is derived from the structured childrenDetails list on Save.
        // It is not edited manually, and is checked by validateStructuredSpecial().
        if (values["currentlyEarning"] != "No" && values["incomeRange"] == "Other" &&
            values["incomeOther"].isNullOrBlank()) return "Specify your income range"
        if (values["partnerEducation"] == "Other" && values["partnerEducationOther"].isNullOrBlank()) {
            return "Specify preferred partner education"
        }
        if (isSpecialVisible(type, "partnerLocationOther", values, member) && values["partnerLocationOther"].isNullOrBlank()) {
            return "Specify preferred partner location"
        }
        val cm = values["heightCm"].orEmpty().toIntOrNull()
        val ft = values["heightFeet"].orEmpty().toIntOrNull()
        val inch = values["heightInches"].orEmpty().toIntOrNull()
        if (values["heightUnit"].orEmpty().ifBlank { "cm" } == "cm" && values["heightCm"].orEmpty().isNotEmpty() && cm !in 90..250) {
            return "Height must be 90–250 cm"
        }
        if (values["heightUnit"] == "ft" &&
            ((ft != null && ft !in 3..8) || (inch != null && inch !in 0..11) ||
                (ft == null && inch != null))
        ) return "Enter a valid height in feet and inches"
    }
    if (type == "career" && values["industry"] == "Other" && values["industryOther"].isNullOrBlank()) {
        return "Specify your preferred industry"
    }
    if (type == "other") {
        val phone = values["contact"].orEmpty()
        if (phone.isNotBlank() && !Regex("^[0-9]{10}$").matches(phone)) return "Enter a 10-digit contact number"
    }
    if (requested && type in listOf("career", "political", "other", "doctor", "lawyer") &&
        (currentAge(member.str("dob")) ?: -1) < 18
    ) return "Community listing requests require an adult member"
    if (type == "career" && requested && member.str("lookingForJob") != "Yes") {
        return "Enable Looking for Job in Personal before requesting a career listing"
    }
    return null
}
