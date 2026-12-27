package com.kutchmuslim.enterprise.features.profile

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kutchmuslim.enterprise.core.common.bilingual.BilingualText

/** Presentation only. Conversion, permission checks and Firebase stay outside this file. */
@Composable
internal fun BilingualProfileInput(
    label: String,
    value: String,
    text: BilingualText,
    language: String,
    multiline: Boolean,
    maxLength: Int,
    onOriginalChanged: (String) -> Unit,
    onCounterpartChanged: (String) -> Unit
) {
    val state = text.takeIf { it.originalText == value.trim() }
        ?: BilingualText.fromInput(value)
    Column(modifier = Modifier.fillMaxWidth()) {
        EditField(label, value, onOriginalChanged, multiline = multiline, limit = maxLength)
        if (value.isNotBlank()) {
            if (state.sourceLanguage in setOf("en", "gu")) {
                val targetLabel = if (state.sourceLanguage == "en") {
                    if (language == "gu") "ગુજરાતી આવૃત્તિ (સુધારી શકો છો)" else "Gujarati version (editable)"
                } else {
                    if (language == "gu") "અંગ્રેજી આવૃત્તિ (સુધારી શકો છો)" else "English version (editable)"
                }
                EditField(
                    targetLabel, state.counterpart, onCounterpartChanged,
                    multiline = multiline, limit = maxLength
                )
                val target = if (state.sourceLanguage == "en") "gu" else "en"
                val invalidScript = state.counterpart.isNotBlank() &&
                    BilingualText.detectLanguage(state.counterpart) != target
                Text(
                    if (invalidScript) {
                        if (language == "gu") "બીજી ભાષાની લિપિમાં લખો" else "Use the other language's script"
                    } else when (state.counterpartStatus) {
                        "manual" -> if (language == "gu") "તમારી સુધારેલી આવૃત્તિ" else "Manually corrected"
                        "suggested" -> if (language == "gu") "સૂચન તપાસો" else "Review the suggested version"
                        "unavailable" -> if (language == "gu") "જાતે લખી શકો છો" else "Conversion unavailable; enter manually"
                        else -> if (language == "gu") "રૂપાંતરનું સૂચન બાકી છે" else "Suggestion pending"
                    }, color = if (invalidScript) ErrorRed else Muted,
                    fontSize = 11.sp, modifier = Modifier.padding(start = 8.dp, top = 2.dp)
                )
            } else {
                Text(
                    if (language == "gu") "આપમેળે રૂપાંતર માટે એક જ લિપિમાં લખો" else "Use a single script for automatic conversion",
                    color = Muted, fontSize = 11.sp
                )
            }
        }
    }
}
