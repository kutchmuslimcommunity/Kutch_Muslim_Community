package com.kutchmuslim.enterprise.features.publish

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kutchmuslim.enterprise.core.common.bilingual.asciiDisplayDigits
import com.kutchmuslim.enterprise.features.registration.DobTransformation
import com.kutchmuslim.enterprise.features.registration.formatDob
import com.kutchmuslim.enterprise.features.registration.ErrorRed
import com.kutchmuslim.enterprise.features.shared.bilingual

/** Same masked input as Registration DOB, with publication-specific date limits. */
@Composable
internal fun PublicationDateEntry(state: PublishUiState, actions: PublishUiActions, label: String, enabled: Boolean) {
    val focus = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val value = state.value("date")
    val invalid = value.length == 10 && !PublicationFormLogic.validDate(value, state.tab == 0)
    OutlinedTextField(
        value = value.filter { it in '0'..'9' }.take(8),
        onValueChange = { actions.onField("date", formatDob(asciiDisplayDigits(it))) },
        enabled = enabled,
        label = { Text(label, color = if (invalid) ErrorRed else PublicationInk) },
        placeholder = { Text("DD/MM/YYYY", color = PublicationMuted) },
        trailingIcon = {
            IconButton(
                enabled = enabled,
                onClick = { focus.clearFocus(); keyboard?.hide(); actions.onDate() },
                modifier = Modifier.testTag("publish_date")
            ) {
                Icon(Icons.Filled.DateRange,
                    contentDescription = bilingual(state.gu, "Choose date", "તારીખ પસંદ કરો"),
                    tint = if (enabled) PublicationBlue else PublicationMuted)
            }
        },
        visualTransformation = remember { DobTransformation() },
        isError = invalid,
        singleLine = true,
        supportingText = {
            Text(if (invalid) bilingual(state.gu, "Enter a valid date within the allowed range", "માન્ય મર્યાદામાં સાચી તારીખ દાખલ કરો")
                else bilingual(state.gu, "Type or choose a date", "લખો અથવા તારીખ પસંદ કરો"),
                color = if (invalid) ErrorRed else PublicationMuted, fontSize = 11.sp)
        },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next),
        modifier = Modifier.fillMaxWidth().testTag("publish_field_date"),
        shape = RoundedCornerShape(13.dp), colors = publicationFieldColors()
    )
}
