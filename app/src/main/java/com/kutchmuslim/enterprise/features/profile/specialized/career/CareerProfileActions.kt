package com.kutchmuslim.enterprise.features.profile

internal fun MemberProfileController.updateCareerFresher(record: Map<String, Any?>, value: String) {
    if (value == "Yes") {
        specialDraft["career.employmentStatus"] = "Fresher"
        specialDraft["career.experienceYears"] = "0"
        specialDraft["career.experienceMonths"] = "0"
    }
    else if (specialValue("career", "employmentStatus", record, specialDraft) == "Fresher") {
        specialDraft["career.employmentStatus"] = ""
    }
}
