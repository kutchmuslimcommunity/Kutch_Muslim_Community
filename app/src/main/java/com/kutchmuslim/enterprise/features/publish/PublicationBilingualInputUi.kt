package com.kutchmuslim.enterprise.features.publish

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kutchmuslim.enterprise.core.common.bilingual.BilingualText
import com.kutchmuslim.enterprise.features.shared.bilingual

/** Presentation-only text editor. Automatic conversion is coordinated outside this file. */
@Composable
internal fun PublicationBilingualInputUi(
    label: String,
    value: String,
    draft: BilingualText?,
    gu: Boolean,
    maxLength: Int,
    multiline: Boolean = false,
    onOriginalChange: (String) -> Unit,
    onCounterpartChange: (String) -> Unit,
    fieldTag: String = ""
) {
    val current = draft?.takeIf { it.originalText == value.trim() }
        ?: BilingualText.fromInput(value)
    Column {
        PublicationEntryField(label, value, onOriginalChange, maxLength, multiline = multiline, tag = fieldTag)
        if (value.isNotBlank()) {
            if (current.sourceLanguage in setOf("en", "gu")) {
                val target = if (current.sourceLanguage == "en") "gu" else "en"
                PublicationEntryField(
                    bilingual(gu,
                        if (target == "gu") "Gujarati version (editable)" else "English version (editable)",
                        if (target == "gu") "ગુજરાતી લખાણ (સુધારી શકો છો)" else "અંગ્રેજી લખાણ (સુધારી શકો છો)"),
                    current.counterpart, onCounterpartChange, maxLength, multiline = multiline, tag = fieldTag + "_counterpart"
                )
                val wrongScript = current.counterpart.isNotBlank() &&
                    BilingualText.detectLanguage(current.counterpart) != target
                val status = when {
                    wrongScript -> bilingual(gu, "Use the other language's script", "બીજી ભાષાની લિપિમાં લખો")
                    current.counterpartStatus == "manual" -> bilingual(gu, "Your correction is saved with the draft", "તમારો સુધારો નોંધમાં સાચવાશે")
                    current.counterpartStatus == "suggested" -> bilingual(gu, "Check suggested wording before publishing", "પ્રકાશિત કરતાં પહેલાં સૂચન તપાસો")
                    current.counterpartStatus == "unavailable" -> bilingual(gu, "Conversion unavailable; enter manually", "રૂપાંતર ઉપલબ્ધ નથી; જાતે લખો")
                    else -> bilingual(gu, "Preparing another-language suggestion", "બીજી ભાષાનું સૂચન તૈયાર થઈ રહ્યું છે")
                }
                Text(status, fontSize = 11.sp, color = PublicationMuted,
                    modifier = Modifier.padding(start = 8.dp, top = 3.dp))
            } else {
                Text(bilingual(gu, "Use one script for automatic conversion", "આપમેળે રૂપાંતર માટે એક ભાષામાં લખો"),
                    fontSize = 11.sp, color = PublicationMuted)
            }
        }
    }
}
