package com.kutchmuslim.enterprise.features.profile

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Career CV / Matrimonial photos. Pure layout with external callbacks and image slots. */
@Composable
internal fun SpecializedMediaUi(
    type: String, gu: Boolean, editing: Boolean,
    primaryPhoto: Bitmap?, photos: List<String>, hasPrivateCv: Boolean,
    legacyCv: Boolean, busy: Boolean, notice: String?, noticeSuccess: Boolean = false, removeItem: String?,
    onUploadCv: () -> Unit, onViewCv: () -> Unit,
    onAddPhoto: () -> Unit, onAskRemove: (String) -> Unit,
    onConfirmRemove: () -> Unit, onDismissRemove: () -> Unit,
    thumbnail: @Composable (String) -> Unit
) {
    if (type == "career") {
        HorizontalDivider(color = Border)
        Text(if (gu) "રિઝ્યૂમે / CV (PDF)" else "Resume / CV (PDF)",
            fontWeight = FontWeight.Bold, color = Ink, fontSize = 13.sp)
        Text(if (hasPrivateCv) {
            if (gu) "CV અપલોડ થયું છે" else "CV uploaded"
        } else if (legacyCv) {
            if (gu) "જૂના CV ને સુરક્ષિત રીતે ફરી અપલોડ કરો" else "Re-upload legacy CV as a PDF"
        } else if (gu) "હજુ CV અપલોડ નથી" else "No CV uploaded",
            color = Muted, fontSize = 12.sp)
        if (editing) {
            OutlinedButton(enabled = !busy, onClick = onUploadCv) {
                Text(if (hasPrivateCv) {
                    if (gu) "CV બદલો" else "Replace CV"
                } else if (gu) "CV અપલોડ કરો" else "Upload CV", color = Blue)
            }
        }
        if (hasPrivateCv) {
            TextButton(enabled = !busy, onClick = onViewCv) {
                Text(if (gu) "CV જુઓ" else "View CV", color = Blue)
            }
            if (editing) TextButton(enabled = !busy, onClick = { onAskRemove("cv") }) {
                Text(if (gu) "CV દૂર કરો" else "Remove CV", color = ErrorRed)
            }
        }
    } else if (type == "matrimonial") {
        HorizontalDivider(color = Border)
        Text((if (gu) "લગ્ન પ્રોફાઇલ ફોટા" else "Matrimonial photos") + " · ${photos.size}/6",
            color = Ink, fontWeight = FontWeight.Bold, fontSize = 13.sp)
        photos.chunked(3).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                row.forEach { path ->
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        thumbnail(path)
                        if (editing) TextButton(enabled = !busy, onClick = { onAskRemove(path) }) {
                            Text(if (gu) "દૂર" else "Remove", color = ErrorRed, fontSize = 11.sp)
                        }
                    }
                }
                repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
        if (editing && photos.size < 6) {
            OutlinedButton(enabled = !busy, onClick = onAddPhoto) {
                Text(if (gu) "+ ફોટો ઉમેરો" else "+ Add photo", color = Blue)
            }
        }
        Text(if (gu) "નવા અપલોડ કરેલા ફોટા લગ્ન વિભાગમાં પાત્ર સભ્યોને દેખાશે. અગાઉના ખાનગી ફોટા સામાન્ય પ્રોફાઇલ સાચવ્યા પછી દેખાશે. શેર ન કરવા હોય તે ફોટા દૂર કરો."
            else "New uploads are shared in eligible Matrimonial listings. Earlier private photos are shared after your ordinary informed profile save. Remove photos you do not want to share.",
            color = Muted, fontSize = 11.sp)
    }
    if (busy) LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = Blue)
    if (!notice.isNullOrBlank()) Text(notice, color = if (noticeSuccess) androidx.compose.ui.graphics.Color(0xFF15803D) else ErrorRed, fontSize = 12.sp)

    if (removeItem != null) {
        AlertDialog(onDismissRequest = onDismissRemove,
            title = { Text(if (gu) "દૂર કરવાનું નક્કી કરો" else "Confirm removal") },
            text = { Text(if (gu) "પસંદ કરેલી ફાઇલ દૂર કરવી છે?" else "Remove this attachment?") },
            confirmButton = { TextButton(onClick = onConfirmRemove) {
                Text(if (gu) "દૂર કરો" else "Remove", color = ErrorRed)
            } },
            dismissButton = { TextButton(onClick = onDismissRemove) {
                Text(if (gu) "રદ કરો" else "Cancel", color = Blue)
            } },
            containerColor = White, titleContentColor = Ink, textContentColor = Ink)
    }
}
