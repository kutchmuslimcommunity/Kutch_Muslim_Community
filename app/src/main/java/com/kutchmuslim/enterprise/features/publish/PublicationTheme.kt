package com.kutchmuslim.enterprise.features.publish

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.kutchmuslim.enterprise.features.registration.Blue
import com.kutchmuslim.enterprise.features.registration.Ink
import com.kutchmuslim.enterprise.features.registration.Muted
import com.kutchmuslim.enterprise.features.registration.Border
import com.kutchmuslim.enterprise.features.registration.White
import com.kutchmuslim.enterprise.features.registration.ErrorRed
import com.kutchmuslim.enterprise.core.common.bilingual.asciiDisplayDigits

internal val PublicationTints = listOf(Color(0xFFE4EEE8), Color(0xFFE3EDFC), Color(0xFFE4F3EA))
internal val PublicationInk = Ink
internal val PublicationMuted = Muted
internal val PublicationBlue = Blue

@Composable
internal fun publicationFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = Ink, unfocusedTextColor = Ink, errorTextColor = Ink,
    focusedLabelColor = Ink, unfocusedLabelColor = Ink,
    focusedBorderColor = Blue, unfocusedBorderColor = Border,
    errorBorderColor = ErrorRed, errorLabelColor = ErrorRed,
    focusedContainerColor = White, unfocusedContainerColor = White)

@Composable
internal fun PublicationEntryField(label: String, value: String, onChange: (String) -> Unit,
                                   maxLength: Int, multiline: Boolean = false, number: Boolean = false,
                                   tag: String = "") {
    OutlinedTextField(value = value, onValueChange = { raw ->
        onChange((if (number) asciiDisplayDigits(raw).filter { it in '0'..'9' } else raw).take(maxLength))
    }, label = { Text(label, color = Ink, fontWeight = FontWeight.Medium) },
        modifier = Modifier.fillMaxWidth().then(if (tag.isEmpty()) Modifier else Modifier.testTag(tag)),
        singleLine = !multiline, minLines = if (multiline) 3 else 1, maxLines = if (multiline) 6 else 1,
        shape = RoundedCornerShape(13.dp), colors = publicationFieldColors(),
        keyboardOptions = KeyboardOptions(keyboardType = if (number) KeyboardType.Number else KeyboardType.Text,
            imeAction = if (multiline) ImeAction.Default else ImeAction.Next))
}

/** Registration-style primary action color; disabled controls retain Material disabled state. */
@Composable
internal fun publicationActionColors() = ButtonDefaults.buttonColors(
    containerColor = PublicationBlue, contentColor = Color.White)
