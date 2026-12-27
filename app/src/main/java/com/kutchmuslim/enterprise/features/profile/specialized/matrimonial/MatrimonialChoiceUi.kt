package com.kutchmuslim.enterprise.features.profile

import com.kutchmuslim.enterprise.core.common.bilingual.asciiDisplayDigits
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.kutchmuslim.enterprise.features.registration.RegOption

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MatrimonialChoiceField(title: String, value: String, gu: Boolean, options: List<SpecialChoice>, onChange: (String) -> Unit) {
    val language = if (gu) "gu" else "en"
    if (options.size <= 8) {
        val choices = listOf(RegOption("", "—", "—")) + options.map { RegOption(it.id, it.en, it.gu) }
        SelectField(title, value, choices, language, onChange)
        return
    }
    var open by remember { mutableStateOf(false) }
    val dark = Ink
    val selected = options.firstOrNull { it.id == value }?.let { if (gu) it.gu else it.en } ?: value
    // Same outlined field, palette, typography and anchor as Personal tab SelectField.
    ExposedDropdownMenuBox(expanded = open, onExpandedChange = { open = !open }) {
        OutlinedTextField(
            value = asciiDisplayDigits(selected), onValueChange = {}, label = { Text(title, color = Ink) },
            readOnly = true, singleLine = true,
            textStyle = MaterialTheme.typography.bodyMedium.copy(color = Ink),
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = open) },
            modifier = Modifier.fillMaxWidth().menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
            shape = RoundedCornerShape(12.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = Ink, unfocusedTextColor = Ink,
                focusedLabelColor = Ink, unfocusedLabelColor = Ink,
                focusedTrailingIconColor = Blue, unfocusedTrailingIconColor = Muted,
                focusedBorderColor = Blue, unfocusedBorderColor = Border,
                focusedContainerColor = White, unfocusedContainerColor = White
            )
        )
    }
    if (open) {
        var query by remember { mutableStateOf("") }
        val matches = remember(query, options) { options.filter { o -> listOf(o.id,o.en,o.gu).any { it.contains(query.trim(), ignoreCase = true) } } }
        AlertDialog(onDismissRequest = { open = false }, containerColor = White, titleContentColor = Ink, textContentColor = Ink, title = { Text(title, color = dark) },
            text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (options.size > 8) EditField(if (gu) "શોધો" else "Search", query, { query = it }, limit = 80)
                LazyColumn(Modifier.fillMaxWidth().heightIn(max = 320.dp)) {
                    items(matches, key = { it.id }) { option ->
                        TextButton(onClick = { onChange(option.id); open = false }, modifier = Modifier.fillMaxWidth()) {
                            Text((if (option.id == value) "✓  " else "") + asciiDisplayDigits(if (gu) option.gu else option.en), modifier = Modifier.weight(1f), color = dark)
                        }
                    }
                }
                if (matches.isEmpty()) Text(if (gu) "વિકલ્પ મળ્યો નથી" else "No matching options", color = dark)
            } },
            confirmButton = { TextButton(onClick = { onChange(""); open = false }) { Text(if (gu) "પસંદગી દૂર કરો" else "Clear selection", color = Blue) } },
            dismissButton = { TextButton(onClick = { open = false }) { Text(if (gu) "રદ કરો" else "Cancel", color = Blue) } })
    }
}
