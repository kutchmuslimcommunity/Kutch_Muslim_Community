package com.kutchmuslim.enterprise.features.profile

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kutchmuslim.enterprise.features.registration.RegOption

@Composable
internal fun Section(
    title: String,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = White,
        shape = RoundedCornerShape(16.dp),
        shadowElevation = 1.dp
    ) {
        Column(
            modifier = Modifier.padding(13.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                title,
                color = Blue,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp
            )
            content()
        }
    }
}

@Composable
internal fun ReadLine(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth()
            .padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            label,
            color = Muted,
            fontSize = 12.sp,
            modifier = Modifier.weight(1f)
        )
        Text(
            value.ifBlank { "—" },
            color = Ink,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(1.25f)
        )
    }
}

@Composable
internal fun EditField(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    numeric: Boolean = false,
    multiline: Boolean = false,
    limit: Int = 160
) {
    OutlinedTextField(
        value = value,
        onValueChange = { raw ->
            onChange(
                (if (numeric) {
                    raw.filter { it in '0'..'9' }
                } else raw).take(limit)
            )
        },
        label = { Text(label, color = Ink) },
        singleLine = !multiline,
        minLines = if (multiline) 3 else 1,
        maxLines = if (multiline) 7 else 1,
        keyboardOptions = KeyboardOptions(
            keyboardType = if (numeric) {
                KeyboardType.Number
            } else KeyboardType.Text
        ),
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = Ink,
            unfocusedTextColor = Ink,
            focusedLabelColor = Ink,
            unfocusedLabelColor = Ink,
            focusedBorderColor = Blue,
            unfocusedBorderColor = Border,
            focusedContainerColor = White,
            unfocusedContainerColor = White
        )
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SelectField(
    label: String,
    selected: String,
    items: List<RegOption>,
    language: String,
    onChange: (String) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val selectedLabel = items.firstOrNull {
        it.id == selected || it.en == selected
    }?.label(language) ?: selected

    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = !expanded }
    ) {
        OutlinedTextField(
            value = selectedLabel,
            onValueChange = {},
            label = { Text(label, color = Ink) },
            readOnly = true,
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyMedium.copy(color = Ink),
            trailingIcon = {
                ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded)
            },
            modifier = Modifier.fillMaxWidth().menuAnchor(
                ExposedDropdownMenuAnchorType.PrimaryNotEditable
            ),
            shape = RoundedCornerShape(12.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = Ink,
                unfocusedTextColor = Ink,
                focusedLabelColor = Ink,
                unfocusedLabelColor = Ink,
                focusedTrailingIconColor = Blue,
                unfocusedTrailingIconColor = Muted,
                focusedBorderColor = Blue,
                unfocusedBorderColor = Border,
                focusedContainerColor = White,
                unfocusedContainerColor = White
            )
        )

        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier.heightIn(max = 340.dp),
            containerColor = White,
            tonalElevation = 0.dp,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, Border)
        ) {
            items.forEach { item ->
                val isSelected = selected == item.id
                DropdownMenuItem(
                    text = {
                        Text(
                            item.label(language),
                            color = Ink,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    },
                    onClick = {
                        expanded = false
                        onChange(item.id)
                    },
                    modifier = Modifier.background(
                        if (isSelected) Color(0xFFEAF0FF) else White
                    ),
                    trailingIcon = if (isSelected) {
                        { Text("✓", color = Blue) }
                    } else null
                )
            }
        }
    }
}

@Composable
internal fun DateEntry(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    onPicker: () -> Unit
) {
    val digits = value.filter {
        it in '0'..'9'
    }.take(8)

    val invalid = digits.length == 8 &&
            parseDate(value) == null

    OutlinedTextField(
        value = digits,
        onValueChange = {
            onChange(dateFromDigits(it))
        },
        label = { Text(label, color = Ink) },
        placeholder = {
            Text("DD/MM/YYYY", color = Muted)
        },
        visualTransformation = remember { DateMask() },
        isError = invalid,
        trailingIcon = {
            IconButton(onClick = onPicker) {
                Text("📅", fontSize = 21.sp)
            }
        },
        singleLine = true,
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.Number
        ),
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = Ink,
            unfocusedTextColor = Ink,
            focusedBorderColor = Blue,
            unfocusedBorderColor = Border,
            errorBorderColor = ErrorRed,
            focusedContainerColor = White,
            unfocusedContainerColor = White
        )
    )

    if (invalid) {
        Text(
            "Enter a valid date (DD/MM/YYYY)",
            color = ErrorRed,
            fontSize = 12.sp
        )
    }
}

