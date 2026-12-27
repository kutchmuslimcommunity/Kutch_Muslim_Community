package com.kutchmuslim.enterprise.features.bilingual

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kutchmuslim.enterprise.core.common.bilingual.BilingualText

/** Visual-only and reusable: no Firebase calls, no business validation. */
@Composable
internal fun BilingualNameInput(
    label: String,
    value: String,
    draft: BilingualText?,
    language: String,
    onOriginalChanged: (String) -> Unit,
    onCounterpartChanged: (String) -> Unit,
    modifier: Modifier = Modifier,
    invalid: Boolean = false,
    readOnlyOriginal: Boolean = false,
    readOnlyCounterpart: Boolean = false
) {
    val ink = Color(0xFF111827)
    val hint = Color(0xFF374151)
    val blue = Color(0xFF3F51B5)
    val errorInk = Color(0xFF7B1113)
    val current = draft?.takeIf { it.originalText == value.trim() }
        ?: BilingualText.fromInput(value)

    Column(modifier = modifier.fillMaxWidth()) {
        OutlinedTextField(
            isError = invalid,
            value = value,
            readOnly = readOnlyOriginal,
            onValueChange = { onOriginalChanged(it.take(100)) },
            label = { Text(label, color = ink, fontWeight = FontWeight.Medium) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(13.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = ink,
                unfocusedTextColor = ink,
                errorTextColor = ink,
                focusedLabelColor = ink,
                unfocusedLabelColor = ink,
                errorLabelColor = errorInk,
                focusedPlaceholderColor = hint,
                unfocusedPlaceholderColor = hint,
                focusedBorderColor = blue,
                unfocusedBorderColor = Color(0xFFDDE3F2),
                errorBorderColor = errorInk,
                cursorColor = blue,
                focusedContainerColor = Color.White,
                unfocusedContainerColor = Color.White
            )
        )
        if (value.isNotBlank()) {
            val otherLabel = when (current.sourceLanguage) {
                "en" -> when {
                    readOnlyCounterpart -> if (language == "gu") "ગુજરાતી જોડણી (આપમેળે)" else "Gujarati spelling (automatic)"
                    language == "gu" -> "ગુજરાતી નામ (સુધારી શકો છો)"
                    else -> "Gujarati spelling (editable)"
                }
                "gu" -> when {
                    readOnlyCounterpart -> if (language == "gu") "અંગ્રેજી જોડણી (આપમેળે)" else "English spelling (automatic)"
                    language == "gu" -> "અંગ્રેજી નામ (સુધારી શકો છો)"
                    else -> "English spelling (editable)"
                }
                else -> if (language == "gu") "મિશ્ર ભાષા: કૃપા કરીને એક ભાષામાં લખો" else "Use one script for automatic conversion"
            }
            if (current.sourceLanguage in setOf("en", "gu")) {
                val invalidOther = current.counterpart.isNotBlank() &&
                    BilingualText.detectLanguage(current.counterpart) !=
                    (if (current.sourceLanguage == "en") "gu" else "en")
                OutlinedTextField(
                    value = current.counterpart,
                    isError = invalidOther,
                    readOnly = readOnlyCounterpart,
                    onValueChange = { onCounterpartChanged(it.take(100)) },
                    label = { Text(otherLabel, color = if (invalidOther) errorInk else ink, fontSize = 12.sp) },
                    placeholder = {
                        Text(
                            if (language == "gu") "રૂપાંતર માટે રાહ જુઓ અથવા જાતે લખો" else "Auto-suggesting… or enter manually",
                            color = hint,
                            fontSize = 12.sp
                        )
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().padding(top = 5.dp),
                    shape = RoundedCornerShape(10.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = ink,
                        unfocusedTextColor = ink,
                        errorTextColor = ink,
                        focusedLabelColor = ink,
                        unfocusedLabelColor = ink,
                        errorLabelColor = errorInk,
                        focusedPlaceholderColor = hint,
                        unfocusedPlaceholderColor = hint,
                        errorPlaceholderColor = hint,
                        focusedBorderColor = blue,
                        unfocusedBorderColor = Color(0xFFDDE3F2),
                        errorBorderColor = errorInk,
                        cursorColor = blue,
                        errorCursorColor = errorInk,
                        focusedContainerColor = Color.White,
                        unfocusedContainerColor = Color.White,
                        errorContainerColor = Color.White
                    )
                )
                Text(
                    if (invalidOther) {
                        if (language == "gu") "અન્ય ભાષાની સાચી લિપિમાં લખો" else "Enter text using the other language's script"
                    } else when (current.counterpartStatus) {
                        "manual" -> if (language == "gu") "તમારા દ્વારા સુધારેલું" else "Manually corrected"
                        "suggested" -> if (language == "gu") "સૂચિત જોડણી — કૃપા કરીને ચકાસો" else "Suggested spelling — please review"
                        "unavailable" -> if (language == "gu") "રૂપાંતર ઉપલબ્ધ નથી; જાતે લખી શકો છો" else "Conversion unavailable; you can enter it manually"
                        else -> if (language == "gu") "જોડણીનું સૂચન તૈયાર થઈ રહ્યું છે" else "Preparing a spelling suggestion"
                    },
                    color = hint,
                    fontSize = 11.sp,
                    modifier = Modifier.padding(start = 8.dp, top = 2.dp)
                )
            } else {
                Text(otherLabel, color = errorInk, fontSize = 11.sp)
            }
        }
    }
}
