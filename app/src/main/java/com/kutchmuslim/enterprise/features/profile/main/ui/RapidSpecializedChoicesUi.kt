package com.kutchmuslim.enterprise.features.profile

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.foundation.layout.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight

@Composable
internal fun RapidProfileOpenButton(type: String, gu: Boolean, enabled: Boolean, open: (String) -> Unit) {
    OutlinedButton(
        enabled = enabled,
        onClick = { open(type) },
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, MainProfilePalette.Line),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = MainProfilePalette.Family)
    ) {
        Text((if (gu) "ખોલો: " else "Open: ") + specializedPageTitle(type, gu),
            modifier = Modifier.weight(1f),
            fontSize = 12.sp, fontWeight = FontWeight.Medium)
        Icon(Icons.Default.ChevronRight, contentDescription = null, modifier = Modifier.size(18.dp))
    }
}

@Composable
internal fun RapidSpecializedChoicesUi(
    gu: Boolean, canSave: Boolean, saving: Boolean, eligible: Boolean,
    value: (String) -> String, displayValue: (String) -> String, pending: (String) -> Boolean, onChange: (String, String) -> Unit, open: (String) -> Unit
) {
    val choices = listOf(
        Triple("doctor", "Are you a Doctor?", "શું તમે ડૉક્ટર છો?"),
        Triple("lawyer", "Are you a Lawyer / Advocate?", "શું તમે વકીલ / એડવોકેટ છો?"),
        Triple("samajik", "Are you a Community Leader?", "શું તમે સામાજિક આગેવાન છો?"),
        Triple("political", "Are you a Politician?", "શું તમે રાજકીય આગેવાન છો?")
    )
    if (eligible || choices.any { (type, _, _) -> value(RapidProfileLogic.preferenceByType.getValue(type)) == "Yes" }) {
        Text(if (gu) "વ્યવસાય કે હોદ્દા માટે હા પસંદ કરવું એ ચકાસણી કે અધિકાર નથી."
            else "Selecting Yes for a profession or leadership role does not verify it or grant authority.",
            color = Muted, fontSize = 11.sp, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
    }
    choices.forEach { (type, en, guTitle) ->
        val key = RapidProfileLogic.preferenceByType.getValue(type)
        if (eligible || value(key) == "Yes") {
            CompactQuickPreference(if (gu) guTitle else en, "",
                displayValue(key), gu, canSave, pending(key), { onChange(key, it) }, yesAllowed = eligible)
            if (value(key) == "Yes") RapidProfileOpenButton(type, gu, !saving, open)
        }
    }
}
