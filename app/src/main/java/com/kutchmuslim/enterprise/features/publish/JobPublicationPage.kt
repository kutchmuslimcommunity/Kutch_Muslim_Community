package com.kutchmuslim.enterprise.features.publish

import androidx.compose.runtime.*
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.material3.*
import androidx.compose.foundation.layout.Row
import androidx.compose.ui.Alignment
import com.kutchmuslim.enterprise.features.shared.*

@Composable
internal fun JobPublicationPage(state: PublishUiState, actions: PublishUiActions, onHome: () -> Unit) {
    val gu = state.gu
    PublicationEditorPage(state, actions, "job", "Job Vacancy", "નોકરીની જાહેરાત", onHome) {
        PublicationSection(bilingual(gu, "Job details", "નોકરીની વિગતો")) {
            PublicationTextField(state, actions, "job", "title", "Job title *", "નોકરીનું શીર્ષક *", 120)
            PublicationTextField(state, actions, "job", "company", "Company *", "કંપની *", PublicationBilingualFields.spec("company")?.second ?: 180)
            PublicationTextField(state, actions, "job", "location", "Job location *", "નોકરીનું સ્થળ *", PublicationBilingualFields.spec("location")?.second ?: 180)
            PublicationTextField(state, actions, "job", "qualification", "Qualification", "લાયકાત", PublicationBilingualFields.spec("qualification")?.second ?: 180)
            PublicationTextField(state, actions, "job", "salary", "Salary", "પગાર", PublicationBilingualFields.spec("salary")?.second ?: 180)
        }
        PublicationSection(bilingual(gu, "Candidate preferences", "ઉમેદવારની પસંદગી")) {
        PublicationChoice(gu, bilingual(gu, "Work type", "કામનો પ્રકાર"),
            state.value("type").ifBlank { "Full-time" },
            listOf("Full-time" to "પૂર્ણ સમય", "Part-time" to "અંશ સમય", "Contract" to "કરાર", "Internship" to "ઇન્ટર્નશિપ")) { actions.onField("type", it) }
        PublicationChoice(gu, bilingual(gu, "Age range", "ઉંમર"),
            state.value("ageRange").ifBlank { "Any" },
            listOf("Any" to "કોઈપણ", "18-25" to "18-25", "26-35" to "26-35", "36-45" to "36-45", "45+" to "45+")) { actions.onField("ageRange", it) }
        PublicationChoice(gu, bilingual(gu, "Gender", "લિંગ"),
            state.value("gender").ifBlank { "Any" },
            listOf("Any" to "કોઈપણ", "Male" to "પુરુષ", "Female" to "સ્ત્રી", "Other" to "અન્ય")) { actions.onField("gender", it) }
        }
        PublicationSection(bilingual(gu, "Contact details", "સંપર્ક વિગતો")) {
            PublicationEntryField(bilingual(gu, "Contact number *", "સંપર્ક નંબર *"), state.value("contact"),
                { actions.onField("contact", it) }, 10, number = true, tag = "publish_field_contact")
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(modifier = Modifier.testTag("publish_contact_consent"), checked = state.contactConsent, enabled = !state.busy, onCheckedChange = actions.onContactConsent)
                Text(bilingual(gu, "Show my contact number in the published job",
                    "પ્રકાશિત નોકરીની જાહેરાતમાં મારો સંપર્ક નંબર બતાવો"), color = PublicationInk)
            }
        }
    }
}

/** Display translations only; canonical backend values remain exactly the same. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PublicationChoice(gu: Boolean, label: String, selected: String,
                              choices: List<Pair<String, String>>, onPick: (String) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    val display = choices.firstOrNull { it.first == selected }?.let { bilingual(gu, it.first, it.second) } ?: selected
    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = !expanded }) {
        OutlinedTextField(value = display, onValueChange = {}, readOnly = true, singleLine = true,
            modifier = Modifier.fillMaxWidth().menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
            label = { Text(label, color = PublicationInk) }, trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
            shape = RoundedCornerShape(13.dp), colors = publicationFieldColors())
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            choices.forEach { (key, translated) ->
                DropdownMenuItem(text = { Text(bilingual(gu, key, translated), color = PublicationInk) }, onClick = { expanded = false; onPick(key) })
            }
        }
    }
}
