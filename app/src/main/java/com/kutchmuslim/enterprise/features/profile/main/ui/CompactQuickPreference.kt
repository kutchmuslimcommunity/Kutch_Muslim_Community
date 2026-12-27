package com.kutchmuslim.enterprise.features.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val PreferenceTeal = Color(0xFF176A5A)
private val PreferenceSlate = Color(0xFF52647B)
private val PreferenceLine = Color(0xFFE1E8F0)

/** Main Profile only. No preference mutation or Firebase calls in this component. */
@Composable
internal fun QuickPreferencesSection(title: String, content: @Composable ColumnScope.() -> Unit) {
    MainProfileSection(title, MainProfileTone.Preferences, content)
}

/** Each choice has a small visible circle but a full-size accessible touch target. */
@Composable
internal fun CompactQuickPreference(
    title: String,
    description: String,
    value: String,
    gu: Boolean,
    enabled: Boolean,
    loading: Boolean,
    onChange: (String) -> Unit,
    yesAllowed: Boolean = true,
    allowReselectYes: Boolean = false
) {
    Column(Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).selectableGroup(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(title, modifier = Modifier.weight(1f), color = Ink,
                fontSize = 13.sp, fontWeight = FontWeight.Medium)
            QuickPreferenceChoice(
                label = if (gu) "હા" else "Yes", selected = value == "Yes",
                enabled = enabled && !loading && yesAllowed,
                accent = PreferenceTeal, onSelect = { if (value != "Yes" || allowReselectYes) onChange("Yes") }
            )
            QuickPreferenceChoice(
                label = if (gu) "ના" else "No", selected = value == "No",
                enabled = enabled && !loading,
                accent = PreferenceSlate, onSelect = { if (value != "No") onChange("No") }
            )
        }
        if (description.isNotBlank()) {
            Text(description, color = Muted, fontSize = 11.sp,
                modifier = Modifier.padding(bottom = 8.dp))
        }
        HorizontalDivider(color = PreferenceLine)
    }
}

@Composable
private fun QuickPreferenceChoice(
    label: String,
    selected: Boolean,
    enabled: Boolean,
    accent: Color,
    onSelect: () -> Unit
) {
    val outline = if (enabled || selected) accent else Color(0xFF9AA7B7)
    Row(
        modifier = Modifier
            .widthIn(min = 55.dp)
            .heightIn(min = 48.dp)
            .selectable(selected = selected, enabled = enabled, role = Role.RadioButton, onClick = onSelect)
            .padding(horizontal = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier.size(17.dp)
                .background(if (selected) accent else White, CircleShape)
                .border(1.dp, outline, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            if (selected) Icon(Icons.Default.Check, contentDescription = null,
                tint = White, modifier = Modifier.size(12.dp))
        }
        Text(label, color = if (selected) accent else if (enabled) Ink else Muted,
            fontSize = 12.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal)
    }
}
