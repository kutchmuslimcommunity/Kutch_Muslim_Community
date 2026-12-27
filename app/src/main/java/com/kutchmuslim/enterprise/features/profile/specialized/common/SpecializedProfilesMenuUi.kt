package com.kutchmuslim.enterprise.features.profile

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.font.FontWeight

/** Uses existing eligibility rules and colors; no Firebase calls. */
@Composable
internal fun SpecializedProfilesMenuUi(gu: Boolean, categories: List<SpecialCategory>, onSelect: (String) -> Unit) {
    Section(if (gu) "વિશિષ્ટ પ્રોફાઇલ" else "Specialized Profiles") {
        categories.forEach { category ->
            OutlinedButton(onClick = { onSelect(category.id) }, modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(specialTabIcon(category.id))
                    Spacer(Modifier.width(12.dp))
                    Text(specializedPageTitle(category.id, gu), color = Ink, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    Text("›", color = Blue)
                }
            }
        }
    }
}
