package com.kutchmuslim.enterprise.features.profile

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
internal fun CareerRecordContent(
    gu: Boolean, editing: Boolean, isFresher: Boolean,
    saved: Map<String, Any?>,
    recordDraft: Map<String, List<Map<String, String>>>,
    onRecordsChange: (String, List<Map<String, String>>) -> Unit,
    showEducation: Boolean = true, showEmployment: Boolean = true
) {
    val education = recordsFor("career", "educationRecords", saved, recordDraft)
    val jobs = recordsFor("career", "employmentRecords", saved, recordDraft)

    if (showEducation) {
    education.forEachIndexed { index, rec ->
        CareerRecordCard(if (gu) "શિક્ષણ ${index + 1}" else "Education ${index + 1}") {
        if (editing) {
            CompactSelect(if (gu) "લાયકાત" else "Qualification", rec["qualification"].orEmpty(), gu,
                listOf(Triple("No formal education", "No formal education", "ઔપચારિક શિક્ષણ નથી"), Triple("Primary", "Primary", "પ્રાથમિક"), Triple("10th", "10th", "ધોરણ 10"), Triple("12th", "12th", "ધોરણ 12"),
                    Triple("Diploma", "Diploma", "ડિપ્લોમા"), Triple("ITI", "ITI", "આઈટીઆઈ"),
                    Triple("Graduate", "Graduate", "સ્નાતક"), Triple("Postgraduate", "Postgraduate", "અનુસ્નાતક"),
                    Triple("PhD", "PhD", "પીએચડી"), Triple("Islamic Education", "Islamic education", "દીની શિક્ષણ"),
                    Triple("Other", "Other", "અન્ય"))
            ) { next -> onRecordsChange("educationRecords", education.toMutableList().apply { set(index, rec + ("qualification" to next)) }) }
            listOf(Triple("course", "Degree / course", "ડિગ્રી / અભ્યાસક્રમ"),
                Triple("institution", "Institute / school", "શાળા / સંસ્થા"),
                Triple("specialization", "Specialization", "વિશેષતા"),
                Triple("startYear", "Start year", "શરૂઆતનું વર્ષ"),
                Triple("passingYear", "Passing year", "પાસ થવાનું વર્ષ"),
                Triple("grade", "Grade / percentage / CGPA", "ગ્રેડ / ટકા / CGPA")
            ).forEach { (key, en, guLabel) ->
                val update: (String) -> Unit = { next ->
                    onRecordsChange("educationRecords", education.toMutableList().apply { set(index, rec + (key to next)) })
                }
                if (key in setOf("passingYear", "startYear")) {
                    CareerNumberDropdown(if (gu) guLabel else en, rec[key].orEmpty(), gu,
                        1900..(java.util.Calendar.getInstance().get(java.util.Calendar.YEAR) + 1), update)
                } else if (key == "course") CareerSuggestedInput(if (gu) guLabel else en, rec[key].orEmpty(), gu, careerCourseChoices, false, 140, onChange = update)
                else EditField(if (gu) guLabel else en, rec[key].orEmpty(), update, limit = 140)
            }
            CompactSelect(if (gu) "અભ્યાસ પ્રકાર" else "Course type", rec["courseType"].orEmpty(), gu,
                opts(choice("Full-time", "પૂર્ણ સમય"), choice("Part-time", "અર્ધ સમય"), choice("Distance", "દૂરશિક્ષણ"), choice("Apprenticeship", "તાલીમ"))
                    .map { Triple(it.id, it.en, it.gu) }) { next ->
                onRecordsChange("educationRecords", education.toMutableList().apply { set(index, rec + ("courseType" to next)) })
            }
            TextButton(onClick = { onRecordsChange("educationRecords", education.filterIndexed { i, _ -> i != index }) }) {
                Text(if (gu) "દૂર કરો" else "Remove education", color = ErrorRed)
            }
        } else {
            Text(listOf(rec["qualification"], rec["course"]).filterNot { it.isNullOrBlank() }
                .joinToString(" · ").ifBlank { "—" }, color = Ink)
            Text(listOf(rec["institution"], rec["passingYear"]).filterNot { it.isNullOrBlank() }
                .joinToString(" · "), fontSize = 12.sp, color = Muted)
            listOf(Triple("specialization", "Specialization", "વિશેષતા"), Triple("startYear", "Start year", "શરૂઆતનું વર્ષ"),
                Triple("grade", "Grade / percentage / CGPA", "ગ્રેડ / ટકા / CGPA"), Triple("courseType", "Course type", "અભ્યાસ પ્રકાર")).forEach { (key, en, gj) ->
                if (!rec[key].isNullOrBlank()) ReadLine(if (gu) gj else en, rec[key].orEmpty())
            }
        }
        }
    }
    if (editing && education.size < 12) {
        OutlinedButton(modifier = Modifier.fillMaxWidth(), onClick = { onRecordsChange("educationRecords", education + mapOf("qualification" to "")) }) {
            Text(if (gu) "+ શિક્ષણ ઉમેરો" else "+ Add education", color = Blue)
        }
    }

    }
    if (showEmployment && isFresher) Text(if (gu) "નવા ઉમેદવાર — અનુભવ જરૂરી નથી" else "Fresher — no employment history required", color = Muted)
    if (showEmployment && !isFresher) {
        jobs.forEachIndexed { index, job ->
            CareerRecordCard(if (gu) "નોકરી ${index + 1}" else "Employment ${index + 1}") {
            if (editing) {
                listOf(Triple("employer", "Company / employer", "કંપની / એમ્પ્લોયર"),
                    Triple("role", "Designation / role", "હોદ્દો / કામગીરી")
                ).forEach { (key, en, guLabel) ->
                    val update: (String) -> Unit = { next ->
                        onRecordsChange("employmentRecords", jobs.toMutableList().apply { set(index, job + (key to next)) })
                    }
                    if (key == "role") CareerSuggestedInput(if (gu) guLabel else en, job[key].orEmpty(), gu, careerRoles, false, 160, onChange = update)
                    else EditField(if (gu) guLabel else en, job[key].orEmpty(), update, limit = 160)
                }
                CareerMonthYear(if (gu) "શરૂઆત" else "Joining", job["startDate"].orEmpty(), gu) { date ->
                    onRecordsChange("employmentRecords", jobs.toMutableList().apply { set(index, job + ("startDate" to date)) })
                }
                CompactSelect(if (gu) "હાલ અહીં કામ કરો છો?" else "Currently working here?",
                    job["currentlyWorkingHere"].orEmpty(), gu,
                    listOf(Triple("Yes", "Yes", "હા"), Triple("No", "No", "ના"))
                ) { next ->
                    onRecordsChange("employmentRecords", jobs.toMutableList().apply { set(index, (job + ("currentlyWorkingHere" to next)).let { if (next == "Yes") it + ("endDate" to "") else it }) })
                }
                if (job["currentlyWorkingHere"] != "Yes") {
                    CareerMonthYear(if (gu) "અંત" else "Leaving", job["endDate"].orEmpty(), gu) { date ->
                        onRecordsChange("employmentRecords", jobs.toMutableList().apply { set(index, job + ("endDate" to date)) })
                    }
                }
                EditField(if (gu) "જવાબદારીઓ" else "Responsibilities (optional)",
                    job["responsibilities"].orEmpty(), { next ->
                        onRecordsChange("employmentRecords", jobs.toMutableList().apply { set(index, job + ("responsibilities" to next)) })
                    }, multiline = true, limit = 500)
                TextButton(onClick = { onRecordsChange("employmentRecords", jobs.filterIndexed { i, _ -> i != index }) }) {
                    Text(if (gu) "નોકરી દૂર કરો" else "Remove employment", color = ErrorRed)
                }
            } else {
                Text(listOf(job["role"], job["employer"]).filterNot { it.isNullOrBlank() }.joinToString(" · "), color = Ink)
                val endLabel = if (job["currentlyWorkingHere"] == "Yes") {
                    if (gu) "હાલ કાર્યરત" else "Present"
                } else careerMonthYearLabel(job["endDate"].orEmpty(), gu)
                Text("${careerMonthYearLabel(job["startDate"].orEmpty(), gu)} – $endLabel", color = Muted, fontSize = 12.sp)
                if (!job["responsibilities"].isNullOrBlank()) ReadLine(if (gu) "જવાબદારીઓ" else "Responsibilities", job["responsibilities"].orEmpty())
            }
            }
        }
        if (editing && jobs.size < 20) {
            OutlinedButton(modifier = Modifier.fillMaxWidth(), onClick = { onRecordsChange("employmentRecords", jobs + mapOf("currentlyWorkingHere" to "No")) }) {
                Text(if (gu) "+ નોકરીનો અનુભવ ઉમેરો" else "+ Add employment", color = Blue)
            }
        }
        if (jobs.isNotEmpty()) ReadLine(if (gu) "કુલ અનુભવ" else "Total experience",
            durationLabel(totalExperienceMonths(jobs), gu))
    }
}
