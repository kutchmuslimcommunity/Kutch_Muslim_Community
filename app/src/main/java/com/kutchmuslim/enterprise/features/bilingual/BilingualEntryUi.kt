package com.kutchmuslim.enterprise.features.bilingual

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kutchmuslim.enterprise.core.common.bilingual.BilingualText
import com.kutchmuslim.enterprise.features.shared.EntryField
import com.kutchmuslim.enterprise.features.shared.KmcMuted
import com.kutchmuslim.enterprise.features.shared.bilingual

/** Reusable presentation only: network conversion and persistence are coordinated by callers. */
@Composable
internal fun BilingualEntryUi(
    label: String,
    value: String,
    draft: BilingualText?,
    gu: Boolean,
    maxLength: Int,
    multiline: Boolean = false,
    onOriginalChange: (String) -> Unit,
    onCounterpartChange: (String) -> Unit
) {
    val state = draft?.takeIf { it.originalText == value.trim() } ?: BilingualText.fromInput(value)
    Column(modifier = Modifier.fillMaxWidth()) {
        EntryField(label, value, onOriginalChange, maxLength, multiline = multiline)
        if (value.isNotBlank()) {
            if (state.sourceLanguage == "en" || state.sourceLanguage == "gu") {
                val target = if (state.sourceLanguage == "en") "gu" else "en"
                EntryField(
                    bilingual(gu, if (target == "gu") "Gujarati version (editable)" else "English version (editable)",
                        if (target == "gu") "ગુજરાતી આવૃત્તિ (સુધારી શકો છો)" else "અંગ્રેજી આવૃત્તિ (સુધારી શકો છો)"),
                    state.counterpart, onCounterpartChange, maxLength, multiline = multiline
                )
                val mismatch = state.counterpart.isNotBlank() && BilingualText.detectLanguage(state.counterpart) != target
                val status = when {
                    mismatch -> bilingual(gu, "Use the other language's script", "બીજી ભાષાની લિપિમાં લખો")
                    state.counterpartStatus == "manual" -> bilingual(gu, "Your correction will be saved", "તમારો સુધારો સાચવાશે")
                    state.counterpartStatus == "suggested" -> bilingual(gu, "Review the suggested wording", "સૂચિત લખાણ ચકાસો")
                    state.counterpartStatus == "unavailable" -> bilingual(gu, "Suggestion unavailable; enter manually", "રૂપાંતર ઉપલબ્ધ નથી; જાતે લખો")
                    else -> bilingual(gu, "Preparing a suggestion", "અન્ય ભાષાનું સૂચન તૈયાર થઈ રહ્યું છે")
                }
                Text(status, color = KmcMuted, fontSize = 11.sp,
                    modifier = Modifier.padding(start = 8.dp, top = 3.dp))
            } else {
                Text(bilingual(gu, "Use one script for automatic conversion", "રૂપાંતર માટે એક જ લિપિમાં લખો"),
                    color = KmcMuted, fontSize = 11.sp)
            }
        }
    }
}
