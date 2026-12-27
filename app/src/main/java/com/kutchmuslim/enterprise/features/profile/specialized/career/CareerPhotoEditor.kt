package com.kutchmuslim.enterprise.features.profile

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.sp

/** Independent immutable photo object; no Main Profile writes. */
@Composable
internal fun CareerPhotoEditor(uid: String, gu: Boolean, saved: Map<String, Any?>, onSaved: (Map<String, Any?>) -> Unit) {
    val context = LocalContext.current
    val media = remember(context) { SpecializedPrivateMedia(context) }
    val path = saved["careerPhotoPath"]?.toString().orEmpty()
    val revision = SpecializedPrivateMedia.revisionMillis(saved["updatedAt"])
    var busy by remember(uid) { mutableStateOf(false) }
    var notice by remember(uid) { mutableStateOf("") }
    var success by remember(uid) { mutableStateOf(false) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null && !busy) {
            busy = true; success = false; notice = ""
            media.uploadPhoto(uid, uri, career = true) { next, error ->
                if (next == null) {
                    busy = false
                    notice = if (gu) "ફોટો અપલોડ થયો નથી. જોડાણ અથવા ફાઇલ તપાસો. " + (error?.substringAfterLast('[', "CAREER_PHOTO_UPLOAD")?.removeSuffix("]")?.let { "[$it]" } ?: "[CAREER_PHOTO_UPLOAD]") else error ?: "Photo upload failed. Check connection or file. [CAREER_PHOTO_UPLOAD]"
                } else media.updateDocument(uid, "career", mapOf("careerPhotoPath" to next), revision) { failure, time ->
                    busy = false
                    if (failure == null) {
                        onSaved(saved + ("careerPhotoPath" to next) + ("updatedAt" to time))
                        success = true
                        notice = if (gu) "ફોટો સાચવ્યો" else "Career photo saved"
                        if (SpecializedMediaPaths.careerPhoto(uid, path) && path != next) media.deleteOwnedPath(uid, path)
                    } else notice = if (gu) "ફોટો સાચવવાની પુષ્ટિ નથી. ફરી પ્રોફાઇલ ખોલો. [CAREER_PHOTO_SAVE]" else failure
                }
            }
        }
    }
    OutlinedButton(enabled = !busy && saved["ownerUid"] == uid, onClick = { picker.launch("image/*") }) { Text(if (gu) "કારકિર્દીનો ફોટો બદલો" else "Change Career Photo") }
    if (saved["ownerUid"] != uid) Text(if (gu) "ફોટો ઉમેરતાં પહેલાં પ્રોફાઇલ સાચવો." else "Save your Career Profile before adding a photo.", color = Muted, fontSize = 12.sp)
    if (busy) LinearProgressIndicator()
    if (notice.isNotBlank()) Text(notice, color = if (success) Color(0xFF16A34A) else ErrorRed, fontSize = 12.sp)
}
