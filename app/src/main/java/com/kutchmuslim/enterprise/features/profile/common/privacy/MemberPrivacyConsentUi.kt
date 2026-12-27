package com.kutchmuslim.enterprise.features.profile

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

/** Pure visual component: no Firebase calls, persistence, or ownership decisions. */
internal data class ConsentUiOption(
    val kind: String, val field: String, val title: String,
    val explanation: String, val value: String, val allowed: Boolean
)

@Composable
internal fun MemberPrivacyConsentUi(
    gu: Boolean, enabled: Boolean, pending: Boolean,
    options: List<ConsentUiOption>, onChange: (ConsentUiOption, String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
        Text(
            if (gu) "આ માહિતી ક્યારેય આપમેળે જાહેર કરવામાં આવતી નથી. તમારી સંમતિ બદલી શકો છો."
            else "These details are never published automatically. You can withdraw consent at any time.",
            style = MaterialTheme.typography.bodySmall
        )
        options.forEach { option ->
            RapidPreference(
                title = option.title,
                description = option.explanation,
                value = option.value,
                gu = gu,
                enabled = enabled && option.allowed,
                loading = pending,
                onChange = { value -> onChange(option, value) }
            )
        }
    }
}
