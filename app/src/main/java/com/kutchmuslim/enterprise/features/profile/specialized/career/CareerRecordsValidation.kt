package com.kutchmuslim.enterprise.features.profile

import java.util.Calendar

internal fun validateCareerRecords(
    member: Map<String, Any?>, values: Map<String, String>,
    saved: Map<String, Any?>, drafts: Map<String, List<Map<String, String>>>
): String? {
    if ((currentAge(member.str("dob")) ?: -1) < 18) return "Career requires age 18 or above"
    if (member.str("lookingForJob") != "Yes") return "Enable Looking for Job in Personal first"
    val education = recordsFor("career", "educationRecords", saved, drafts)
    // Optional history does not block publication of valid saved Career fields.
    if (education.size > 30) return "Maximum 30 education records"
    val year = Calendar.getInstance().get(Calendar.YEAR)
    for ((index, item) in education.withIndex()) {
        val name = item["qualification"].orEmpty()
        val passingYear = item["passingYear"].orEmpty()
        // A partially completed education row remains private until ready.
        if (name.length > 140) return "Education ${index + 1}: qualification too long"
        if (passingYear.isNotBlank() &&
            (passingYear.length != 4 || (passingYear.toIntOrNull() ?: -1) !in 1900..(year + 1))) {
            return "Education ${index + 1}: invalid passing year"
        }
    }
    val fresher = values["isFresher"] == "Yes" ||
        (values["isFresher"].isNullOrBlank() && values["employmentStatus"] == "Fresher")
    if (!values["isFresher"].isNullOrBlank() && values["isFresher"] !in listOf("Yes", "No")) {
        return "Choose Fresher: Yes or No"
    }
    if (!fresher) {
        val jobs = recordsFor("career", "employmentRecords", saved, drafts)
        if (jobs.size > 20) return "Maximum 20 employment records"
        if (jobs.count { it["currentlyWorkingHere"] == "Yes" } > 1) {
            return "Only one job can be marked current"
        }
        for ((index, job) in jobs.withIndex()) {
            // Incomplete rows are valid private drafts; malformed dates are not.
            if (job["employer"].orEmpty().length > 500 ||
                job["role"].orEmpty().length > 500 ||
                job["responsibilities"].orEmpty().length > 500) {
                return "Employment ${index + 1}: too many characters"
            }
            if (!job["currentlyWorkingHere"].isNullOrBlank() &&
                job["currentlyWorkingHere"] !in listOf("Yes", "No")) {
                return "Employment ${index + 1}: select if currently working here"
            }
            val startRaw = job["startDate"].orEmpty()
            val endRaw = job["endDate"].orEmpty()
            val start = if (startRaw.isBlank()) null else (parseDate(startRaw)
                ?: return "Employment ${index + 1}: enter valid start date")
            val end = if (endRaw.isBlank()) null else (parseDate(endRaw)
                ?: return "Employment ${index + 1}: enter valid end date")
            if (start != null && end != null && (start.get(Calendar.YEAR) * 12 + start.get(Calendar.MONTH) > end.get(Calendar.YEAR) * 12 + end.get(Calendar.MONTH)) &&
                job["currentlyWorkingHere"] != "Yes") {
                return "Employment ${index + 1}: end must follow start"
            }
        }
    }
    return null
}
