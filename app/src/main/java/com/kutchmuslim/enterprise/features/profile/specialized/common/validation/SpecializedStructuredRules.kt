package com.kutchmuslim.enterprise.features.profile

internal fun validateStructuredSpecial(
    type: String, member: Map<String, Any?>, values: Map<String, String>,
    saved: Map<String, Any?>, drafts: Map<String, List<Map<String, String>>>
): String? = when (type) {
    "career" -> validateCareerRecords(member, values, saved, drafts)
    "matrimonial" -> validateMatrimonialRecords(member, values, saved, drafts)
    else -> null
}
