package com.kutchmuslim.enterprise.features.profile

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext

@Composable
internal fun SpecializedMediaContent(
    type: String, uid: String, memberId: String, gu: Boolean, editing: Boolean,
    saved: Map<String, Any?>, primaryPhoto: Bitmap?,
    onSaved: (Map<String, Any?>) -> Unit
) {
    if (LocalOfflineOwnerRead.current) {
        androidx.compose.material3.Text(if (gu) "મિડિયા માટે ઇન્ટરનેટ જોડો." else "Connect to open attachments and additional photos.")
        return
    }
    val context = LocalContext.current
    val media = remember(context) { SpecializedPrivateMedia(context) }
    var busy by remember(uid, type) { mutableStateOf(false) }
    var notice by remember(uid, type) { mutableStateOf<String?>(null) }
    var noticeSuccess by remember(uid, type) { mutableStateOf(false) }
    var removeItem by remember(uid, type) { mutableStateOf<String?>(null) }
    val photos = remember(uid, saved["photoUrls"]) {
        (saved["photoUrls"] as? List<*>)?.mapNotNull { it as? String }
            ?.filter { SpecializedMediaPaths.photo(uid, it) }?.distinct()?.take(6).orEmpty()
    }
    val cvPath = saved["cvUrl"]?.toString().orEmpty()
    val hasPrivateCv = SpecializedMediaPaths.cv(uid, cvPath)
    val mediaRevision = SpecializedPrivateMedia.revisionMillis(saved["updatedAt"])

    val cvPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null && !busy) {
            busy = true
            notice = null
            noticeSuccess = false
            media.uploadCv(uid, uri) { path, failure ->
                if (path == null) { busy = false; notice = failure; return@uploadCv }
                media.updateDocument(uid, "career", mapOf("cvUrl" to path), mediaRevision) { error, timestamp ->
                    busy = false
                    if (error == null) {
                        onSaved(saved + ("cvUrl" to path) + ("updatedAt" to timestamp))
                        noticeSuccess = true
                        notice = if (gu) "CV અપલોડ થયું" else "CV uploaded"
                        if (cvPath != path && hasPrivateCv) {
                            busy = true
                            media.deleteOwnedPath(uid, cvPath) { cleanupError ->
                                busy = false
                                if (cleanupError != null) {
                                    noticeSuccess = false
                                    notice = (if (gu) "નવું CV સાચવ્યું, પરંતુ જૂની ફાઇલ દૂર થઈ નથી." else "New CV saved, but the old private file could not be deleted. Contact support.") + " [$cleanupError]"
                                }
                            }
                        }
                    } else {
                        // A lost acknowledgement may have committed the new pointer. Never delete it here.
                        notice = error
                    }
                }
            }
        }
    }
    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null && !busy && photos.size < 6) {
            busy = true
            notice = null
            noticeSuccess = false
            media.uploadPhoto(uid, uri) { path, failure ->
                if (path == null) { busy = false; notice = failure; return@uploadPhoto }
                val next = (photos + path).take(6)
                media.updateDocument(uid, "matrimonial", mapOf("photoUrls" to next, "status" to "draft"), mediaRevision) { error, timestamp ->
                    busy = false
                    if (error == null) {
                        onSaved(saved + ("photoUrls" to next) + ("status" to if (saved["publicationMode"] == "ownerSaveV34") (saved["status"] ?: "hidden") else "draft") + ("updatedAt" to timestamp))
                        noticeSuccess = true
                        notice = if (gu) "ફોટો સાચવ્યો. લગ્ન પ્રોફાઇલ સાચવવાથી શેર થશે." else "Photo saved. Sharing follows your Matrimonial Profile save."
                    } else {
                        // A lost acknowledgement may have committed the private pointer.
                        // Retain the object until ownership/reference can be reconciled.
                        notice = if (error.contains("MATRIMONIAL_MEDIA_DISABLED")) {
                            if (gu) "લગ્ન ફોટા સર્વર પર સક્રિય નથી. [MATRIMONIAL_MEDIA_DISABLED]" else "Matrimonial photo uploads are disabled on the server. [MATRIMONIAL_MEDIA_DISABLED]"
                        } else error
                    }
                }
            }
        }
    }

    SpecializedMediaUi(
        type = type, gu = gu, editing = editing, primaryPhoto = primaryPhoto,
        photos = photos, hasPrivateCv = hasPrivateCv, legacyCv = cvPath.isNotBlank(),
        busy = busy, notice = notice, noticeSuccess = noticeSuccess, removeItem = removeItem,
        onUploadCv = { cvPicker.launch(arrayOf("application/pdf")) },
        onViewCv = {
            busy = true
            noticeSuccess = false
            media.viewCv(uid, cvPath) { busy = false; notice = it }
        },
        onAddPhoto = {
            if (type == "matrimonial" && mediaRevision == null) {
                noticeSuccess = false
                notice = if (gu) "પહેલા લગ્ન પ્રોફાઇલ સાચવો. [MATRIMONIAL_SAVE_FIRST]" else "Save Matrimonial Profile first. [MATRIMONIAL_SAVE_FIRST]"
            } else photoPicker.launch("image/*")
        },
        onAskRemove = { removeItem = it },
        onDismissRemove = { if (!busy) removeItem = null },
        onConfirmRemove = {
            val item = removeItem
            if (!busy && item != null) {
                removeItem = null
                noticeSuccess = false
                busy = true
                if (item == "cv") {
                    media.updateDocument(uid, "career", mapOf("cvUrl" to ""), mediaRevision) { error, timestamp ->
                        busy = false
                        if (error == null) {
                            onSaved(saved + ("cvUrl" to "") + ("updatedAt" to timestamp))
                            busy = true
                            media.deleteOwnedPath(uid, cvPath) { cleanupError ->
                                busy = false
                                noticeSuccess = cleanupError == null
                                notice = if (cleanupError == null) {
                                    if (gu) "CV દૂર થયું" else "CV deleted successfully"
                                } else (if (gu) "CV પ્રોફાઇલમાંથી દૂર થયું, પરંતુ ફાઇલ દૂર થઈ નથી. સહાય મેળવો." else "CV removed from your profile, but the private file could not be deleted. Contact support.") + " [$cleanupError]"
                            }
                        } else notice = error
                    }
                } else {
                    val next = photos.filterNot { it == item }
                    media.updateDocument(uid, "matrimonial", mapOf("photoUrls" to next, "status" to "draft"), mediaRevision) { error, timestamp ->
                        busy = false
                        if (error == null) {
                            onSaved(saved + ("photoUrls" to next) + ("status" to if (saved["publicationMode"] == "ownerSaveV34") (saved["status"] ?: "hidden") else "draft") + ("updatedAt" to timestamp))
                            media.deleteOwnedPath(uid, item)
                        } else notice = error
                    }
                }
            }
        },
        thumbnail = { path -> PrivateProfileThumbnail(uid, path, gu) }
    )
}
