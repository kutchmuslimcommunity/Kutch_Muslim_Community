package com.kutchmuslim.enterprise.features.profile

/** Existing document/field names are retained where possible. */
internal fun specializedSpecs(type: String): List<SpecialSpec> = when (type) {
    "career" -> careerProfileSpecs()
    "matrimonial" -> matrimonialProfileSpecs()
    "doctor" -> doctorProfileSpecs()
    "lawyer" -> lawyerProfileSpecs()
    "political" -> politicalLeaderProfileSpecs()
    "samajik" -> samajikLeaderProfileSpecs()
    "other" -> otherProfileSpecs()
    else -> emptyList()
}

internal fun specialValue(
    type: String,
    key: String,
    saved: Map<String, Any?>,
    draft: Map<String, String>
): String = draft["$type.$key"] ?: saved[key]?.toString().orEmpty()
