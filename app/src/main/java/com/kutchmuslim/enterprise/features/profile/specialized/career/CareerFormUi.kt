package com.kutchmuslim.enterprise.features.profile

import androidx.compose.foundation.background
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kutchmuslim.enterprise.core.common.bilingual.BilingualText

@Composable
internal fun CareerSection(number: String, title: String, summary: String, gu: Boolean, editing: Boolean,
    expanded: Boolean, onToggle: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Surface(modifier = Modifier.fillMaxWidth(), color = White, shape = RoundedCornerShape(14.dp), shadowElevation = 1.dp) {
        Column {
            Surface(onClick = onToggle, modifier = Modifier.fillMaxWidth().semantics { stateDescription = if (expanded) (if (gu) "ખુલ્લું" else "Expanded") else (if (gu) "બંધ" else "Collapsed") }, color = White, shape = RoundedCornerShape(14.dp)) {
                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(Modifier.size(34.dp).background(Color(0xFFEAF0FF), RoundedCornerShape(9.dp)), contentAlignment = Alignment.Center) {
                        Text(if (editing) number else "•", color = Blue, fontWeight = FontWeight.Bold)
                    }
                    Column(Modifier.weight(1f)) {
                        Text(title, color = Ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                        if (editing || summary.isNotBlank()) Text(summary.ifBlank { if (gu) "વિગતો ઉમેરો" else "Add details" }, color = Muted,
                            fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Text(if (expanded) "⌃" else "⌄", color = Blue, fontSize = 24.sp,
                        modifier = Modifier.padding(horizontal = 4.dp))
                }
            }
            if (expanded) {
                HorizontalDivider(color = Border)
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    content()
                }
            }
        }
    }
}

@Composable
internal fun CareerSubheading(title: String) {
    Text(title, color = Blue, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, modifier = Modifier.padding(top = 5.dp))
}

@Composable
internal fun CareerRecordCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    Surface(Modifier.fillMaxWidth(), color = Color(0xFFF6F8FC), shape = RoundedCornerShape(12.dp)) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Text(title, fontWeight = FontWeight.SemiBold, color = Blue, fontSize = 13.sp)
            content()
        }
    }
}

/** Single selections commit immediately; multiple selections commit on Apply. */
@Composable
internal fun CareerSuggestedInput(title: String, value: String, gu: Boolean, options: List<SpecialChoice>,
    multiple: Boolean, limit: Int, shared: CareerSharedCatalog? = null, group: String? = null,
    allowCustom: Boolean = true, onChange: (String) -> Unit) {
    var show by remember { mutableStateOf(false) }
    fun display(entry: String): String = options.firstOrNull { careerChoiceSelected(listOf(entry), it) }
        ?.let { if (gu) it.gu else it.en } ?: entry.removePrefix("Custom: ")
    val selectedLabel = remember(value, multiple, options, gu) { careerSelection(value, multiple).joinToString(", ") { display(it) } }
    Surface(onClick = { show = true }, modifier = Modifier.fillMaxWidth(), color = White,
        shape = RoundedCornerShape(12.dp), border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF9CA3AF))) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(title, color = Color(0xFF111827), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Text(selectedLabel.ifBlank { if (gu) "પસંદ કરો" else "Select" }, color = Color(0xFF111827), maxLines = 3, overflow = TextOverflow.Ellipsis)
            }
            Icon(Icons.Filled.ArrowDropDown, contentDescription = if (gu) "વિકલ્પો ખોલો" else "Open options", tint = Blue)
        }
    }
    if (show) {
        var query by remember { mutableStateOf("") }
        val initial = remember(value, multiple) { careerSelection(value, multiple) }
        var selected by remember(value, multiple) { mutableStateOf(initial) }
        var adding by remember { mutableStateOf(false) }
        var en by remember { mutableStateOf("") }
        var gj by remember { mutableStateOf("") }
        var busy by remember { mutableStateOf(false) }
        var issue by remember { mutableStateOf<String?>(null) }
        val matches = remember(options, query) { careerMatchingChoices(options, query) }
        val result = if (selected == initial) value else selected.joinToString(", ")
        val custom = query.trim()
        val canAdd = allowCustom && custom.isNotBlank() && !custom.contains(',') && !options.any { careerChoiceSelected(listOf(custom), it) } && custom !in selected
        fun choose(option: SpecialChoice) {
            if (multiple) {
                val next = careerToggleChoice(selected, option, true)
                if (next.joinToString(", ").length <= limit) selected = next
            } else if (option.id.length <= limit) { onChange(option.id); show = false }
        }
        AlertDialog(onDismissRequest = { if (!busy) show = false }, title = { Text(title, color = Color(0xFF111827)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    EditField(if (gu) "શોધો" else "Search", query, { query = it; adding = false; issue = null }, limit = minOf(limit, 80))
                    if (shared?.loading == true) LinearProgressIndicator(Modifier.fillMaxWidth())
                    if (shared != null && shared.issue != null) TextButton(onClick = { shared.refresh() }) {
                        Text((if (gu) "વહેંચાયેલ વિકલ્પો ફરી મેળવો" else "Retry shared options") + " [${shared.issue}]", color = ErrorRed)
                    }
                    if (canAdd && !adding) TextButton(enabled = !busy, onClick = {
                        if (shared != null && group != null) {
                            adding = true
                            if (custom.any { it in '\u0A80'..'\u0AFF' }) gj = custom else en = custom
                        } else choose(SpecialChoice(custom, custom, custom))
                    }) { Text(if (gu) "+ ઉમેરો: $custom" else "+ Add: $custom", color = Blue) }
                    if (adding && shared != null && group != null) {
                        EditField("English", en, { en = it }, limit = 80)
                        EditField("ગુજરાતી", gj, { gj = it }, limit = 80)
                        Text(if (gu) "આ વિકલ્પ અન્ય સભ્યોને પણ દેખાશે. વ્યક્તિગત માહિતી ન લખો." else "Other members will see this option. Do not enter personal information.", color = Color(0xFF111827), fontSize = 12.sp)
                        TextButton(enabled = !busy && en.isNotBlank() && gj.isNotBlank(), onClick = {
                            busy = true; issue = null
                            shared.add(group, en, gj) { entry, error ->
                                busy = false; issue = error
                                if (entry != null) { choose(entry); adding = false; query = ""; en = ""; gj = "" }
                            }
                        }) { Text(if (gu) (if (busy) "ઉમેરાઈ રહ્યું છે" else "વિકલ્પ ઉમેરો") else if (busy) "Adding…" else "Add shared option", color = Blue) }
                        if (issue != null) Text((if (gu) "વિકલ્પ ઉમેરી શકાયો નથી. ફરી પ્રયત્ન કરો." else "Could not add option. Retry or check the two labels.") + " [$issue]", color = ErrorRed, fontSize = 12.sp)
                    }
                    if (multiple) Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(if (gu) "${selected.size} પસંદ કરેલ" else "${selected.size} selected", color = Color(0xFF111827), fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                        TextButton(enabled = !busy && selected.isNotEmpty(), onClick = { selected = emptyList() }) { Text(if (gu) "બધું દૂર કરો" else "Clear all", color = Blue) }
                    }
                    if (!adding) LazyColumn(Modifier.fillMaxWidth().heightIn(max = 260.dp)) {
                        if (!multiple && value.isNotBlank()) item {
                            TextButton(enabled = !busy, onClick = { onChange(""); show = false }) { Text(if (gu) "પસંદગી દૂર કરો" else "Clear selection", color = Blue) }
                        }
                        if (multiple) items(selected, key = { "selected:$it" }) { entry ->
                            TextButton(enabled = !busy, onClick = { selected = selected.filterNot { it == entry } }, modifier = Modifier.fillMaxWidth()) {
                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                    Text(display(entry), color = Color(0xFF111827), modifier = Modifier.weight(1f)); Text("×", color = ErrorRed)
                                }
                            }
                        }
                        items(matches.filterNot { multiple && careerChoiceSelected(selected, it) }, key = { "option:${it.id}" }) { option ->
                            TextButton(enabled = !busy, onClick = { choose(option) }, modifier = Modifier.fillMaxWidth()) {
                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(if (careerChoiceSelected(selected, option)) "✓" else "○", color = Blue)
                                    Text(if (gu) option.gu else option.en, color = Color(0xFF111827), modifier = Modifier.weight(1f))
                                }
                            }
                        }
                        if (matches.isEmpty() && !canAdd) item { Text(if (gu) "કોઈ સૂચન નથી" else "No matching suggestions", color = Color(0xFF111827)) }
                    }
                }
            }, confirmButton = { if (multiple) TextButton(enabled = !busy && result.length <= limit, onClick = { if (result != value) onChange(result); show = false }) { Text(if (gu) "લાગુ કરો" else "Apply", color = Blue) } },
            dismissButton = { if (multiple) TextButton(enabled = !busy, onClick = { show = false }) { Text(if (gu) "રદ કરો" else "Cancel", color = Color(0xFF111827)) } }, containerColor = White)
    }
}

@Composable
internal fun CareerTranslationOption(value: String, text: BilingualText, gu: Boolean, multiline: Boolean,
    limit: Int, onChange: (String) -> Unit) {
    if (value.isBlank()) return
    val state = text.takeIf { it.originalText == value.trim() } ?: BilingualText.fromInput(value)
    if (state.sourceLanguage !in setOf("en", "gu")) {
        Text(if (gu) "આપમેળે રૂપાંતર માટે એક જ લિપિમાં લખો" else "Use a single script for automatic conversion", color = Muted, fontSize = 11.sp)
        return
    }
    val target = if (state.sourceLanguage == "en") "gu" else "en"
    val title = if (target == "gu") (if (gu) "ગુજરાતી આવૃત્તિ" else "Gujarati version") else (if (gu) "અંગ્રેજી આવૃત્તિ" else "English version")
    var expanded by remember { mutableStateOf(false) }
    val invalid = state.counterpart.isNotBlank() && BilingualText.detectLanguage(state.counterpart) != target
    TextButton(onClick = { expanded = !expanded }, contentPadding = PaddingValues(horizontal = 4.dp)) {
        Text((if (expanded) "− " else "+ ") + title, color = if (invalid) ErrorRed else Blue, fontSize = 12.sp)
    }
    if (expanded || invalid) {
        EditField(title, state.counterpart, onChange, multiline = multiline, limit = limit)
        val status = when {
            invalid -> if (gu) "બીજી ભાષાની લિપિમાં લખો" else "Use the other language's script"
            state.counterpartStatus == "manual" -> if (gu) "તમારી સુધારેલી આવૃત્તિ" else "Manually corrected"
            state.counterpartStatus == "suggested" -> if (gu) "સૂચન તપાસો" else "Review the suggested version"
            state.counterpartStatus == "unavailable" -> if (gu) "જાતે લખી શકો છો" else "Conversion unavailable; enter manually"
            else -> if (gu) "રૂપાંતરનું સૂચન બાકી છે" else "Suggestion pending"
        }
        Text(status, color = if (invalid) ErrorRed else Muted, fontSize = 11.sp)
    }
}
