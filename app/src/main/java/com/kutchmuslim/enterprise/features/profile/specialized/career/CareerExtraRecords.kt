package com.kutchmuslim.enterprise.features.profile

import androidx.compose.material3.*
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.Modifier
import androidx.compose.runtime.Composable

internal val careerExtraRecordKeys = listOf("projectRecords", "itSkillRecords", "languageRecords")
private fun careerRecordFields(key: String): List<Triple<String, String, String>> = when (key) {
    "projectRecords" -> listOf(Triple("name", "Project name", "પ્રોજેક્ટનું નામ"), Triple("client", "Client / organization", "ગ્રાહક / સંસ્થા"), Triple("role", "Role", "ભૂમિકા"), Triple("description", "Description", "વર્ણન"), Triple("skillsUsed", "Skills used", "વાપરેલી કુશળતા"))
    "itSkillRecords" -> listOf(Triple("name", "Software / skill", "સોફ્ટવેર / કુશળતા"), Triple("version", "Version", "વર્ઝન"), Triple("lastUsedYear", "Last used year", "છેલ્લે વાપરેલું વર્ષ"), Triple("years", "Experience years", "અનુભવનાં વર્ષ"), Triple("months", "Experience months", "અનુભવનાં મહિના"))
    else -> listOf(Triple("name", "Language", "ભાષા"))
}
@Composable
internal fun CareerExtraRecords(key: String, gu: Boolean, editing: Boolean, saved: Map<String, Any?>,
    draft: Map<String, List<Map<String, String>>>, onChange: (String, List<Map<String, String>>) -> Unit) {
    val rows = recordsFor("career", key, saved, draft)
    if (rows.isEmpty() && !editing) Text(if (gu) "વૈકલ્પિક — ઉમેર્યું નથી" else "Optional — not added", color = Muted)
    rows.forEachIndexed { index, row ->
        val title = when (key) {
            "projectRecords" -> if (gu) "પ્રોજેક્ટ" else "Project"
            "itSkillRecords" -> if (gu) "આઈટી કુશળતા" else "IT skill"
            else -> if (gu) "ભાષા" else "Language"
        }
        CareerRecordCard("$title ${index + 1}") {
        fun update(field: String, value: String) = onChange(key, rows.toMutableList().apply { set(index, row + (field to value)) })
        careerRecordFields(key).forEach { (field, en, gj) ->
            val value = row[field].orEmpty()
            if (editing && field in setOf("lastUsedYear", "years", "months")) {
                val range = when (field) {
                    "lastUsedYear" -> 1900..java.util.Calendar.getInstance().get(java.util.Calendar.YEAR)
                    "years" -> 0..70
                    else -> 0..11
                }
                CareerNumberDropdown(if (gu) gj else en, value, gu, range) { update(field, it) }
            } else if (editing && (field == "name" && key in setOf("itSkillRecords", "languageRecords") || key == "projectRecords" && field in setOf("role", "skillsUsed"))) {
                val catalog = when {
                    key == "languageRecords" -> careerLanguageChoices
                    key == "itSkillRecords" -> careerComputerChoices
                    field == "role" -> careerRoles
                    else -> careerSkills
                }
                CareerSuggestedInput(if (gu) gj else en, value, gu, catalog, field == "skillsUsed", 140) { update(field, it) }
            } else if (editing) EditField(if (gu) gj else en, value, { update(field, it) },
                multiline = field == "description", limit = if (field == "description") 500 else 140)
            else if (value.isNotBlank()) ReadLine(if (gu) gj else en, value)
        }
        if (key == "projectRecords") {
            val options = opts(choice("Completed", "પૂર્ણ"), choice("In Progress", "ચાલુ"))
            if (editing) CompactSelect(if (gu) "સ્થિતિ" else "Status", row["status"].orEmpty(), gu, options.map { Triple(it.id, it.en, it.gu) }) { next -> onChange(key, rows.toMutableList().apply { set(index, (row + ("status" to next)).let { if (next == "In Progress") it + ("endDate" to "") else it }) }) }
            else ReadLine(if (gu) "સ્થિતિ" else "Status", row["status"].orEmpty())
            if (editing) {
                CareerMonthYear(if (gu) "શરૂઆત" else "Start", row["startDate"].orEmpty(), gu) { update("startDate", it) }
                if (row["status"] != "In Progress") CareerMonthYear(if (gu) "અંત" else "End", row["endDate"].orEmpty(), gu) { update("endDate", it) }
            } else ReadLine(if (gu) "સમયગાળો" else "Duration", listOf(row["startDate"], row["endDate"]).filterNot { it.isNullOrBlank() }.joinToString(" – ") { careerMonthYearLabel(it.orEmpty(), gu) })
        }
        if (key == "itSkillRecords" || key == "languageRecords") {
            val options = opts(choice("Basic", "મૂળભૂત"), choice("Intermediate", "મધ્યમ"), choice("Advanced", "અદ્યતન"), choice("Expert", "નિષ્ણાત"))
            if (editing) CompactSelect(if (gu) "કુશળતા સ્તર" else "Proficiency", row["proficiency"].orEmpty(), gu, options.map { Triple(it.id, it.en, it.gu) }) { update("proficiency", it) }
            else ReadLine(if (gu) "કુશળતા સ્તર" else "Proficiency", options.firstOrNull { it.id == row["proficiency"] }?.let { if (gu) it.gu else it.en }.orEmpty())
        }
        if (key == "languageRecords") listOf(Triple("read", "Read", "વાંચી શકે"), Triple("write", "Write", "લખી શકે"), Triple("speak", "Speak", "બોલી શકે")).forEach { (field, en, gj) ->
            if (editing) CompactSelect(if (gu) gj else en, row[field].orEmpty(), gu, yesNo.map { Triple(it.id, it.en, it.gu) }) { update(field, it) }
            else ReadLine(if (gu) gj else en, if (gu) yesNo.firstOrNull { it.id == row[field] }?.gu.orEmpty() else row[field].orEmpty())
        }
        if (editing) TextButton(onClick = { onChange(key, rows.filterIndexed { i, _ -> i != index }) }) { Text(if (gu) "દૂર કરો" else "Remove", color = ErrorRed) }
        }
    }
    if (editing && rows.size < 12) OutlinedButton(modifier = Modifier.fillMaxWidth(), onClick = { onChange(key, rows + mapOf("name" to "")) }) {
        Text(when (key) {
            "projectRecords" -> if (gu) "+ પ્રોજેક્ટ ઉમેરો" else "+ Add project"
            "itSkillRecords" -> if (gu) "+ આઈટી કુશળતા ઉમેરો" else "+ Add IT skill"
            else -> if (gu) "+ ભાષા ઉમેરો" else "+ Add language"
        }, color = Blue)
    }
}
