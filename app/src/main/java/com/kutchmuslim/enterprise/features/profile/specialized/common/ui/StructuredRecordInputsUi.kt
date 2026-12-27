package com.kutchmuslim.enterprise.features.profile

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kutchmuslim.enterprise.features.registration.RegOption

@Composable
internal fun CompactSelect(
    label: String, value: String, gu: Boolean, choices: List<Triple<String, String, String>>,
    change: (String) -> Unit
) {
    SelectField(label, value, choices.map { RegOption(it.first, it.second, it.third) },
        if (gu) "gu" else "en", change)
}

@Composable
internal fun RecordDate(
    title: String, value: String, gu: Boolean, editing: Boolean,
    change: (String) -> Unit
) {
    var wheel by remember { mutableStateOf(false) }
    if (editing) {
        DateEntry(title, value, change) { wheel = true }
    } else {
        ReadLine(title, value)
    }
    if (wheel) {
        DateWheel(value, gu, onCancel = { wheel = false }, onConfirm = {
            change(it)
            wheel = false
        })
    }
}
