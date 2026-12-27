package com.kutchmuslim.enterprise.features.religious

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.kutchmuslim.enterprise.features.shared.bilingual

/** Flutter course choices, plus existing custom values so edits never discard them. */
@Composable
internal fun InstitutionCoursePicker(value: String, gu: Boolean, blocked: Boolean, onChange: (String) -> Unit) {
    val labels = linkedMapOf("Hifz-ul-Quran" to "હિફ્ઝ-ઉલ-કુરઆન", "Alim Course" to "આલિમ અભ્યાસક્રમ", "Diniyat" to "દીનિયાત", "Tajweed" to "તજવીદ", "Qirat" to "કિરાઅત", "Arabic Language" to "અરબી ભાષા", "Islamic Studies" to "ઇસ્લામી અભ્યાસ", "Fiqh" to "ફિક્હ", "Hadith" to "હદીસ", "Tafseer" to "તફસીર", "Other" to "અન્ય")
    var open by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf<Set<String>>(emptySet()) }
    OutlinedButton(onClick = { selected = value.split(',').map { it.trim() }.filter { it.isNotEmpty() }.toSet(); open = true }, enabled = !blocked, modifier = Modifier.fillMaxWidth()) {
        Text(value.ifBlank { bilingual(gu,"Select Courses","અભ્યાસક્રમ પસંદ કરો") }.split(',').joinToString(", ") { if (gu) labels[it.trim()] ?: it.trim() else it.trim() })
    }
    if (open) AlertDialog(onDismissRequest = { open = false }, title = { Text(bilingual(gu,"Select Courses","અભ્યાસક્રમ પસંદ કરો")) }, text = {
        Column(Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState())) {
            (labels.keys + selected).distinct().forEach { item ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = item in selected, onCheckedChange = { selected = if (it) selected + item else selected - item })
                    Text(if (gu) labels[item] ?: item else item)
                }
            }
        }
    }, confirmButton = { TextButton(onClick = { onChange(selected.joinToString(", ")); open = false }) { Text(bilingual(gu,"Apply","લાગુ કરો")) } }, dismissButton = { TextButton(onClick = { open = false }) { Text(bilingual(gu,"Cancel","રદ કરો")) } })
}
