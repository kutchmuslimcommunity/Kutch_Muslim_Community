# KMC Pass 10 — Complete copy-paste-ready changed source/test files

Baseline: KMC Feature Completion Pass 9. Replace **entire** matching files, or add new files at the exact paths below.
Only source/test files are included here; handoff, logs and status are separately packaged. No production Firebase deployment.

## `app/src/main/java/com/kutchmuslim/enterprise/features/profile/SpecializedMediaContent.kt`

```kotlin
package com.kutchmuslim.enterprise.features.profile

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.google.firebase.storage.FirebaseStorage
import com.google.firebase.auth.FirebaseAuth

@Composable
internal fun SpecializedMediaContent(
    type: String, uid: String, memberId: String, gu: Boolean, editing: Boolean,
    saved: Map<String, Any?>, primaryPhoto: Bitmap?,
    onSaved: (Map<String, Any?>) -> Unit
) {
    val context = LocalContext.current
    val media = remember(context) { SpecializedPrivateMedia(context) }
    var busy by remember(uid, type) { mutableStateOf(false) }
    var notice by remember(uid, type) { mutableStateOf<String?>(null) }
    var removeItem by remember(uid, type) { mutableStateOf<String?>(null) }
    val photos = remember(uid, saved["photoUrls"]) {
        (saved["photoUrls"] as? List<*>)?.mapNotNull { it as? String }
            ?.filter { SpecializedMediaPaths.photo(uid, it) }?.distinct()?.take(3).orEmpty()
    }
    val cvPath = saved["cvUrl"]?.toString().orEmpty()
    val hasPrivateCv = SpecializedMediaPaths.cv(uid, cvPath)
    val mediaRevision = (saved["updatedAt"] as? com.google.firebase.Timestamp)?.toDate()?.time

    val cvPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null && !busy) {
            busy = true
            notice = null
            media.uploadCv(uid, uri) { path, failure ->
                if (path == null) { busy = false; notice = failure; return@uploadCv }
                media.updateDocument(uid, "career", mapOf("cvUrl" to path), mediaRevision) { error, timestamp ->
                    busy = false
                    if (error == null) {
                        onSaved(saved + ("cvUrl" to path) + ("updatedAt" to timestamp))
                        if (cvPath != path) media.deleteOwnedPath(uid, cvPath)
                        notice = if (gu) "CV ખાનગી રીતે અપલોડ થયું" else "CV uploaded privately"
                    } else {
                        media.deleteOwnedPath(uid, path)
                        notice = error
                    }
                }
            }
        }
    }
    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null && !busy && photos.size < 3) {
            busy = true
            notice = null
            media.uploadPhoto(uid, uri) { path, failure ->
                if (path == null) { busy = false; notice = failure; return@uploadPhoto }
                val next = (photos + path).take(3)
                media.updateDocument(uid, "matrimonial", mapOf("photoUrls" to next, "status" to "draft"), mediaRevision) { error, timestamp ->
                    busy = false
                    if (error == null) {
                        onSaved(saved + ("photoUrls" to next) + ("status" to "draft") + ("updatedAt" to timestamp))
                        notice = if (gu) "ફોટો ખાનગી રીતે સાચવ્યો" else "Photo saved privately"
                    } else {
                        media.deleteOwnedPath(uid, path)
                        notice = error
                    }
                }
            }
        }
    }

    if (type == "career") {
        HorizontalDivider(color = Border)
        Text(if (gu) "રિઝ્યૂમે / CV (PDF)" else "Resume / CV (PDF)",
            fontWeight = FontWeight.Bold, color = Ink, fontSize = 13.sp)
        Text(if (hasPrivateCv) {
            if (gu) "ખાનગી CV અપલોડ થયું છે" else "Private CV is uploaded"
        } else if (cvPath.isNotBlank()) {
            if (gu) "જૂના CV ને સુરક્ષિત રીતે ફરી અપલોડ કરો" else "Re-upload legacy CV as a private PDF"
        } else if (gu) "હજુ CV અપલોડ નથી" else "No CV uploaded",
            color = Muted, fontSize = 12.sp)
        if (editing) {
            OutlinedButton(enabled = !busy, onClick = { cvPicker.launch(arrayOf("application/pdf")) }) {
                Text(if (hasPrivateCv) {
                    if (gu) "CV બદલો" else "Replace CV"
                } else if (gu) "CV અપલોડ કરો" else "Upload CV", color = Blue)
            }
        }
        if (hasPrivateCv) {
            TextButton(enabled = !busy, onClick = { busy = true; media.viewCv(uid, cvPath) {
                busy = false; notice = it
            } }) { Text(if (gu) "CV જુઓ" else "View CV", color = Blue) }
            if (editing) TextButton(enabled = !busy, onClick = { removeItem = "cv" }) {
                Text(if (gu) "CV દૂર કરો" else "Remove CV", color = ErrorRed)
            }
        }
    } else if (type == "matrimonial") {
        HorizontalDivider(color = Border)
        Text(if (gu) "ફોટા (મુખ્ય + ૩ વધારાના)" else "Photos (main + 3 optional)",
            color = Ink, fontWeight = FontWeight.Bold, fontSize = 13.sp)
        if (primaryPhoto != null) {
            Image(bitmap = primaryPhoto.asImageBitmap(), contentDescription = "Main profile photo",
                contentScale = ContentScale.Crop, modifier = Modifier.size(86.dp)
                    .background(White, RoundedCornerShape(12.dp)))
        } else Text(if (gu) "મુખ્ય ફોટો Personal માંથી ઉમેરો" else "Add your main photo in Personal",
            color = Muted, fontSize = 12.sp)
        if (photos.isNotEmpty()) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                photos.forEach { path ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        PrivateProfileThumbnail(uid, path, gu)
                        if (editing) TextButton(enabled = !busy, onClick = { removeItem = path }) {
                            Text(if (gu) "દૂર" else "Remove", color = ErrorRed, fontSize = 11.sp)
                        }
                    }
                }
            }
        }
        if (editing && photos.size < 3) {
            OutlinedButton(enabled = !busy, onClick = { photoPicker.launch("image/*") }) {
                Text(if (gu) "+ ફોટો ઉમેરો" else "+ Add optional photo", color = Blue)
            }
        }
        Text(if (gu) "ફોટા જાહેર કરવા માટે નીચે Photo Consent = હા જરૂરી છે."
            else "Photos can be shown in Matrimonial only when Photo Consent is Yes.",
            color = Muted, fontSize = 11.sp)
    }
    if (busy) LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = Blue)
    if (!notice.isNullOrBlank()) Text(notice.orEmpty(), color = Muted, fontSize = 12.sp)

    if (removeItem != null) {
        AlertDialog(onDismissRequest = { removeItem = null },
            title = { Text(if (gu) "દૂર કરવાનું નક્કી કરો" else "Confirm removal") },
            text = { Text(if (gu) "પસંદ કરેલી ફાઇલ દૂર કરવી છે?" else "Remove this attachment?") },
            confirmButton = { TextButton(onClick = {
                val item = removeItem ?: return@TextButton
                removeItem = null
                busy = true
                if (item == "cv") {
                    media.updateDocument(uid, "career", mapOf("cvUrl" to ""), mediaRevision) { error, timestamp ->
                        busy = false
                        if (error == null) {
                            onSaved(saved + ("cvUrl" to "") + ("updatedAt" to timestamp))
                            media.deleteOwnedPath(uid, cvPath)
                        } else notice = error
                    }
                } else {
                    val next = photos.filterNot { it == item }
                    media.updateDocument(uid, "matrimonial", mapOf("photoUrls" to next, "status" to "draft"), mediaRevision) { error, timestamp ->
                        busy = false
                        if (error == null) {
                            onSaved(saved + ("photoUrls" to next) + ("status" to "draft") + ("updatedAt" to timestamp))
                            media.deleteOwnedPath(uid, item)
                        } else notice = error
                    }
                }
            }) { Text(if (gu) "દૂર કરો" else "Remove", color = ErrorRed) } },
            dismissButton = { TextButton(onClick = { removeItem = null }) {
                Text(if (gu) "રદ કરો" else "Cancel", color = Blue)
            } },
            containerColor = White,
            titleContentColor = Ink,
            textContentColor = Ink)
    }
}

@Composable
private fun PrivateProfileThumbnail(uid: String, path: String, gu: Boolean) {
    var bitmap by remember(uid, path) { mutableStateOf<Bitmap?>(null) }
    var large by remember(uid, path) { mutableStateOf(false) }
    DisposableEffect(uid, path) {
        var active = true
        val auth = FirebaseAuth.getInstance()
        val listener = FirebaseAuth.AuthStateListener { current ->
            // A cached thumbnail must disappear immediately on sign-out or UID switch.
            if (current.currentUser?.uid != uid) {
                bitmap = null
                large = false
            }
        }
        auth.addAuthStateListener(listener)
        if (SpecializedMediaPaths.photo(uid, path) && auth.currentUser?.uid == uid) {
            FirebaseStorage.getInstance().reference.child(path).getBytes(6L * 1024 * 1024)
                .addOnSuccessListener { bytes ->
                    if (active && auth.currentUser?.uid == uid) {
                        bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                    }
                }
        }
        onDispose {
            active = false
            auth.removeAuthStateListener(listener)
            bitmap = null
            large = false
        }
    }
    val image = bitmap
    if (image != null) {
        Image(image.asImageBitmap(), contentDescription = "Additional photo",
            contentScale = ContentScale.Crop, modifier = Modifier.size(76.dp).clickable { large = true })
    } else {
        Surface(modifier = Modifier.size(76.dp), color = Bg,
            shape = RoundedCornerShape(10.dp)) {
            Box(contentAlignment = Alignment.Center) { Text("📷", fontSize = 25.sp) }
        }
    }
    if (large && image != null) {
        Dialog(onDismissRequest = { large = false }) {
            Surface(color = White, shape = RoundedCornerShape(14.dp)) {
                Column(modifier = Modifier.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Image(image.asImageBitmap(), contentDescription = "Full photo",
                        contentScale = ContentScale.Fit, modifier = Modifier.fillMaxWidth().heightIn(max = 460.dp))
                    TextButton(onClick = { large = false }) {
                        Text(if (gu) "બંધ કરો" else "Close", color = Blue)
                    }
                }
            }
        }
    }
}
```

---

## `app/src/main/java/com/kutchmuslim/enterprise/features/profile/SpecializedMediaPaths.kt`

```kotlin
package com.kutchmuslim.enterprise.features.profile

/** Pure path validator. Private media must never be addressed by a download URL. */
internal object SpecializedMediaPaths {
    private val uidPattern = Regex("^[A-Za-z0-9_-]{8,128}$")
    private val objectPattern = Regex("^[A-Za-z0-9_-]{1,80}$")

    private fun valid(uid: String, path: String, prefix: String, suffix: String): Boolean {
        if (!uidPattern.matches(uid) || !path.startsWith(prefix) || !path.endsWith(suffix)) {
            return false
        }
        val filePart = path.substring(prefix.length, path.length - suffix.length)
        return objectPattern.matches(filePart)
    }

    fun cv(uid: String, path: String): Boolean = valid(
        uid, path, "specialized_profiles/$uid/career/resume_", ".pdf"
    )

    fun photo(uid: String, path: String): Boolean = valid(
        uid, path, "specialized_photos/$uid/photo_", ".jpg"
    )
}
```

---

## `app/src/main/java/com/kutchmuslim/enterprise/features/profile/SpecializedPrivateMedia.kt`

```kotlin
package com.kutchmuslim.enterprise.features.profile

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Handler
import android.os.Looper
import androidx.core.content.FileProvider
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.functions.FirebaseFunctions
import com.google.firebase.storage.FirebaseStorage
import com.google.firebase.storage.StorageMetadata
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.UUID
import java.util.Date

/** Store owner-only Storage paths, NEVER public download-token URLs. Requires strict Storage rules. */
internal class SpecializedPrivateMedia(private val context: Context) {
    private val storage = FirebaseStorage.getInstance()
    private val functions = FirebaseFunctions.getInstance("asia-south1")
    private val main = Handler(Looper.getMainLooper())
    private fun isCurrentOwner(uid: String): Boolean =
        FirebaseAuth.getInstance().currentUser?.uid == uid

    private fun error(callback: (String?, String?) -> Unit, description: String) {
        main.post { callback(null, description) }
    }

    fun uploadCv(uid: String, uri: Uri, callback: (String?, String?) -> Unit) {
        if (!isCurrentOwner(uid)) {
            error(callback, "Sign in with the correct member account")
            return
        }
        Thread {
            try {
                val bytes = context.contentResolver.openInputStream(uri)?.use { stream ->
                    val output = ByteArrayOutputStream()
                    val chunk = ByteArray(8192)
                    var count = 0
                    while (true) {
                        val n = stream.read(chunk)
                        if (n <= 0) break
                        count += n
                        if (count > 5 * 1024 * 1024) throw IllegalArgumentException("Maximum CV size is 5 MB")
                        output.write(chunk, 0, n)
                    }
                    output.toByteArray()
                } ?: throw IllegalArgumentException("Could not read selected PDF")
                if (bytes.size < 5 || String(bytes, 0, 5, Charsets.US_ASCII) != "%PDF-") {
                    throw IllegalArgumentException("Select a valid PDF CV")
                }
                val path = "specialized_profiles/$uid/career/resume_${UUID.randomUUID()}.pdf"
                main.post {
                    if (!isCurrentOwner(uid)) {
                        callback(null, "Account changed before CV upload")
                        return@post
                    }
                    storage.reference.child(path).putBytes(
                        bytes, StorageMetadata.Builder().setContentType("application/pdf").build()
                    ).addOnSuccessListener { callback(path, null) }
                        .addOnFailureListener { callback(null, it.localizedMessage ?: "CV upload failed") }
                }
            } catch (e: Exception) {
                error(callback, e.localizedMessage ?: "Unable to read the PDF")
            }
        }.start()
    }

    fun uploadPhoto(uid: String, uri: Uri, callback: (String?, String?) -> Unit) {
        if (!isCurrentOwner(uid)) {
            error(callback, "Sign in with the correct member account")
            return
        }
        Thread {
            try {
                val original = decodeImage(context, uri)
                    ?: throw IllegalArgumentException("Could not open photo")
                val longest = maxOf(original.width, original.height)
                val bitmap = if (longest > 1500) {
                    val scale = 1500f / longest
                    Bitmap.createScaledBitmap(original,
                        (original.width * scale).toInt().coerceAtLeast(1),
                        (original.height * scale).toInt().coerceAtLeast(1), true)
                } else original
                val buffer = ByteArrayOutputStream()
                if (!bitmap.compress(Bitmap.CompressFormat.JPEG, 85, buffer)) {
                    throw IllegalArgumentException("Photo conversion failed")
                }
                val bytes = buffer.toByteArray()
                if (bytes.size > 6 * 1024 * 1024) throw IllegalArgumentException("Photo is too large")
                val path = "specialized_photos/$uid/photo_${UUID.randomUUID()}.jpg"
                main.post {
                    if (!isCurrentOwner(uid)) {
                        callback(null, "Account changed before photo upload")
                        return@post
                    }
                    storage.reference.child(path).putBytes(
                        bytes, StorageMetadata.Builder().setContentType("image/jpeg").build()
                    ).addOnSuccessListener { callback(path, null) }
                        .addOnFailureListener { callback(null, it.localizedMessage ?: "Photo upload failed") }
                }
            } catch (e: Exception) {
                error(callback, e.localizedMessage ?: "Unable to read the photo")
            }
        }.start()
    }

    /** Only a server-authorized callable may commit private media metadata. */
    fun updateDocument(
        uid: String, type: String, updates: Map<String, Any>,
        expectedRevision: Long?, callback: (String?, Timestamp?) -> Unit
    ) {
        if (!isCurrentOwner(uid)) {
            callback("Sign in with the correct member account", null)
            return
        }
        val payload: Map<String, Any?> = when {
            type == "career" && updates.keys == setOf("cvUrl") -> mapOf(
                "type" to "career", "expectedRevision" to expectedRevision,
                "cvUrl" to updates["cvUrl"]
            )
            type == "matrimonial" && updates.keys == setOf("photoUrls", "status") -> mapOf(
                "type" to "matrimonial", "expectedRevision" to expectedRevision,
                "photoUrls" to updates["photoUrls"]
            )
            else -> {
                callback("Unsupported attachment update", null)
                return
            }
        }
        functions.getHttpsCallable("updateMyPrivateSpecializedMediaV2")
            .call(payload)
            .addOnSuccessListener { task ->
                if (!isCurrentOwner(uid)) {
                    callback("Account changed while saving attachment", null)
                    return@addOnSuccessListener
                }
                val response = task.data as? Map<*, *>
                val millis = (response?.get("updatedAtMillis") as? Number)?.toLong()
                if (response?.get("saved") == true && millis != null) {
                    callback(null, Timestamp(Date(millis)))
                } else callback("Attachment was not confirmed by the server", null)
            }
            .addOnFailureListener {
                callback("Unable to save attachment. Reload the profile and retry.", null)
            }
    }

    fun deleteOwnedPath(uid: String, path: String) {
        if (isCurrentOwner(uid) &&
            (SpecializedMediaPaths.photo(uid, path) || SpecializedMediaPaths.cv(uid, path))) {
            storage.reference.child(path).delete()
        }
    }

    fun viewCv(uid: String, path: String, callback: (String?) -> Unit) {
        if (!SpecializedMediaPaths.cv(uid, path) || !isCurrentOwner(uid)) {
            callback("Invalid CV location or account")
            return
        }
        storage.reference.child(path).getBytes(5L * 1024 * 1024)
            .addOnSuccessListener { bytes ->
                try {
                    if (!isCurrentOwner(uid)) {
                        callback("Account changed while loading CV")
                        return@addOnSuccessListener
                    }
                    // Keep each member's preview separate; never reuse another
                    // account's resume.pdf when the member switches sessions.
                    val folder = File(context.cacheDir, "specialized_private/$uid").apply { mkdirs() }
                    val file = File(folder, "resume.pdf")
                    file.writeBytes(bytes)
                    val uri = FileProvider.getUriForFile(context,
                        "${context.packageName}.fileprovider", file)
                    val intent = Intent(Intent.ACTION_VIEW).apply {
                        setDataAndType(uri, "application/pdf")
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(intent)
                    callback(null)
                } catch (e: Exception) { callback(e.localizedMessage ?: "No PDF viewer available") }
            }.addOnFailureListener { callback(it.localizedMessage ?: "Could not open CV") }
    }
}
```

---

## `security/staging/storage.rules`

```text
rules_version = '2';
service firebase.storage {
  match /b/{bucket}/o {
    function activeOwner(uid) {
      return request.auth != null && request.auth.uid == uid
        && firestore.exists(/databases/(default)/documents/users/$(uid))
        && firestore.get(/databases/(default)/documents/users/$(uid)).data.accountStatus == 'active'
        && firestore.get(/databases/(default)/documents/users/$(uid)).data.accountActivated == true
        && firestore.get(/databases/(default)/documents/users/$(uid)).data.phoneOwnershipVerified == true
        // A member whose activation was revoked must lose media access, too.
        // Older records may omit these optional flags, so first check presence.
        && (!('suspended' in firestore.get(/databases/(default)/documents/users/$(uid)).data)
            || firestore.get(/databases/(default)/documents/users/$(uid)).data.suspended != true)
        && (!('disabled' in firestore.get(/databases/(default)/documents/users/$(uid)).data)
            || firestore.get(/databases/(default)/documents/users/$(uid)).data.disabled != true)
        && (('phone_number' in request.auth.token && request.auth.token.phone_number == '+91' +
              firestore.get(/databases/(default)/documents/users/$(uid)).data.mobile)
          || ('email' in request.auth.token && request.auth.token.email ==
              firestore.get(/databases/(default)/documents/users/$(uid)).data.memberId +
              '@kutchmuslim.com'));
    }

    function jpegUnder(maxBytes) {
      return request.resource != null && request.resource.size <= maxBytes
        && request.resource.contentType == 'image/jpeg';
    }
    function pdfUnder(maxBytes) {
      return request.resource != null && request.resource.size <= maxBytes
        && request.resource.contentType == 'application/pdf';
    }

    match /member_profile_photos/{uid}/{name} {
      allow read: if activeOwner(uid) && name == 'profile.jpg';
      allow create, update: if activeOwner(uid) && name == 'profile.jpg'
        && jpegUnder(6 * 1024 * 1024);
      allow delete: if activeOwner(uid) && name == 'profile.jpg';
    }

    match /specialized_photos/{uid}/{name} {
      allow read: if activeOwner(uid) && name.matches('photo_[A-Za-z0-9_-]+\\.jpg');
      // Attachments are immutable: the server verifies metadata before saving
      // a pointer. Replacing an object after verification must not be possible.
      allow create: if activeOwner(uid)
        && name.matches('photo_[A-Za-z0-9_-]+\\.jpg')
        && jpegUnder(6 * 1024 * 1024);
      allow update: if false;
      allow delete: if activeOwner(uid) && name.matches('photo_[A-Za-z0-9_-]+\\.jpg');
    }

    match /specialized_profiles/{uid}/career/{name} {
      allow read: if activeOwner(uid) && name.matches('resume_[A-Za-z0-9_-]+\\.pdf');
      // New CV replacement generates a new UUID path. Existing bytes cannot
      // be modified after a callable verifies the original file's metadata.
      allow create: if activeOwner(uid)
        && name.matches('resume_[A-Za-z0-9_-]+\\.pdf')
        && pdfUnder(5 * 1024 * 1024);
      allow update: if false;
      allow delete: if activeOwner(uid) && name.matches('resume_[A-Za-z0-9_-]+\\.pdf');
    }

    // Submission photos are readable only by their active owner. Approval and
    // public publishing require a separately moderated server workflow.
    match /community_publication_photos/{uid}/{name} {
      allow read: if activeOwner(uid) && name.matches('draft_[A-Za-z0-9_-]{1,128}\\.jpg');
      allow create, update: if activeOwner(uid)
        && name.matches('draft_[A-Za-z0-9_-]{1,128}\\.jpg')
        && jpegUnder(3 * 1024 * 1024);
      allow delete: if activeOwner(uid);
    }

    // In particular: census-intake-private/* can be written only via Admin SDK.
    // No Storage download token is created by the census intake callable.
    match /{allPaths=**} { allow read, write: if false; }
  }
}
```

---

## `security/staging/tests/storage.rules.test.cjs`

```javascript
'use strict';
const test = require('node:test');
const fs = require('node:fs');
const path = require('node:path');
const { initializeTestEnvironment, assertFails, assertSucceeds } = require('@firebase/rules-unit-testing');
const { doc, setDoc } = require('firebase/firestore');
const { ref, uploadBytes, getMetadata, deleteObject } = require('firebase/storage');

const ROOT = path.join(__dirname, '..');
const FS_RULES = fs.readFileSync(path.join(ROOT,'firestore.rules'),'utf8');
const ST_RULES = fs.readFileSync(path.join(ROOT,'storage.rules'),'utf8');
const { PROJECT_ID, BUCKET } = require('./emulator_config.cjs');
const UID = 'verified-user-111';
const SUSPENDED = 'suspended-user-555';
const DISABLED = 'disabled-user-666';
let env;
const jpeg = new Uint8Array([0xff,0xd8,0xff,0xd9]);
const pdf = new Uint8Array(Buffer.from('%PDF-1.4\n'));
const storage = (uid, phone) => env.authenticatedContext(uid, {phone_number: phone}).storage(BUCKET);
const own = () => storage(UID,'+919876543210');
const other = () => storage('verified-user-222','+919876543211');
const phoneOnly = () => storage('phone-only-333','+919876543212');

test.before(async () => {
  env = await initializeTestEnvironment({projectId:PROJECT_ID,firestore:{
    host:'127.0.0.1',port:8080,rules:FS_RULES
  },storage:{host:'127.0.0.1',port:9199,rules:ST_RULES}});
  await env.clearFirestore();
  await env.withSecurityRulesDisabled(async context => {
    await setDoc(doc(context.firestore(),'users',UID),{
      memberId:'12345678',mobile:'9876543210',accountStatus:'active',
      accountActivated:true,phoneOwnershipVerified:true
    });
    await setDoc(doc(context.firestore(),'users','verified-user-222'),{
      memberId:'12345679',mobile:'9876543211',accountStatus:'active',
      accountActivated:true,phoneOwnershipVerified:true
    });
    for (const [uid, mobile, stateField] of [
      [SUSPENDED, '9876543215', 'suspended'],
      [DISABLED, '9876543216', 'disabled']
    ]) {
      await setDoc(doc(context.firestore(),'users',uid),{
        memberId: uid === SUSPENDED ? '12345685' : '12345686',
        mobile,
        accountStatus:'active', accountActivated:true, phoneOwnershipVerified:true,
        [stateField]:true
      });
      // Seed server-owned files so tests can verify that reads are rejected.
      await uploadBytes(ref(context.storage(BUCKET),`member_profile_photos/${uid}/profile.jpg`),jpeg,{contentType:'image/jpeg'});
    }
    await uploadBytes(ref(context.storage(BUCKET),`member_profile_photos/${UID}/profile.jpg`),jpeg,{contentType:'image/jpeg'});
  });
});
test.after(async () => { if(env) await env.cleanup(); });

test('activated owner can access own profile photo',async () =>
  assertSucceeds(getMetadata(ref(own(),`member_profile_photos/${UID}/profile.jpg`))));

for (const [uid, mobile, state] of [
  [SUSPENDED,'9876543215','suspended'],
  [DISABLED,'9876543216','disabled']
]) {
  test(`${state} member loses access to existing private media`, async () =>
    assertFails(getMetadata(ref(storage(uid,`+91${mobile}`),`member_profile_photos/${uid}/profile.jpg`))));
  test(`${state} member cannot upload new private media`, async () =>
    assertFails(uploadBytes(ref(storage(uid,`+91${mobile}`),`specialized_photos/${uid}/photo_new.jpg`),jpeg,{contentType:'image/jpeg'})));
}

test('linked email/password login can access own media without phone_number token',async () =>
  assertSucceeds(getMetadata(ref(env.authenticatedContext(UID,{email:'12345678@kutchmuslim.com'}).storage(BUCKET),
    `member_profile_photos/${UID}/profile.jpg`))));
test('incorrect email cannot access private media',async () =>
  assertFails(getMetadata(ref(env.authenticatedContext(UID,{email:'different@kutchmuslim.com'}).storage(BUCKET),
    `member_profile_photos/${UID}/profile.jpg`))));
test('other member cannot read a private profile photo',async () =>
  assertFails(getMetadata(ref(other(),`member_profile_photos/${UID}/profile.jpg`))));
test('phone-only UID cannot upload a member profile photo',async () =>
  assertFails(uploadBytes(ref(phoneOnly(),'member_profile_photos/phone-only-333/profile.jpg'),jpeg,{contentType:'image/jpeg'})));
test('activated owner can upload a JPEG photo',async () =>
  assertSucceeds(uploadBytes(ref(own(),`specialized_photos/${UID}/photo_abc-012.jpg`),jpeg,{contentType:'image/jpeg'})));
test('previously uploaded specialized JPEG is immutable after verification',async () =>
  assertFails(uploadBytes(ref(own(),`specialized_photos/${UID}/photo_abc-012.jpg`),jpeg,{contentType:'image/jpeg'})));
test('other member cannot upload into owner specialized photos',async () =>
  assertFails(uploadBytes(ref(other(),`specialized_photos/${UID}/photo_wrong.jpg`),jpeg,{contentType:'image/jpeg'})));
test('sensitive CV upload requires PDF content-type',async () =>
  assertFails(uploadBytes(ref(own(),`specialized_profiles/${UID}/career/resume_abc.pdf`),pdf,{contentType:'text/plain'})));
test('owner can upload their own PDF CV',async () =>
  assertSucceeds(uploadBytes(ref(own(),`specialized_profiles/${UID}/career/resume_abc.pdf`),pdf,{contentType:'application/pdf'})));
test('previously uploaded private CV cannot be replaced in place',async () =>
  assertFails(uploadBytes(ref(own(),`specialized_profiles/${UID}/career/resume_abc.pdf`),pdf,{contentType:'application/pdf'})));
test('other member cannot read private CV metadata',async () =>
  assertFails(getMetadata(ref(other(),`specialized_profiles/${UID}/career/resume_abc.pdf`))));
test('client cannot upload census registration photos',async () =>
  assertFails(uploadBytes(ref(own(),'census-intake-private/secret/photo.jpg'),jpeg,{contentType:'image/jpeg'})));
test('owner can delete their own specialized photo',async () =>
  assertSucceeds(deleteObject(ref(own(),`specialized_photos/${UID}/photo_abc-012.jpg`))));

// Step 20: only activated owner can upload private submission JPEGs.
test('Step 20 submission JPEG is private to the activated owner', async () => {
  const object = `community_publication_photos/${UID}/draft_test123.jpg`;
  await assertSucceeds(uploadBytes(ref(own(),object),jpeg,{contentType:'image/jpeg'}));
  await assertSucceeds(getMetadata(ref(own(),object)));
  await assertFails(getMetadata(ref(other(),object)));
  await assertFails(uploadBytes(ref(other(),object),jpeg,{contentType:'image/jpeg'}));
});
test('Step 20 rejects non-JPEG publication photos and wrong paths', async () => {
  await assertFails(uploadBytes(ref(own(),`community_publication_photos/${UID}/draft_wrong.png`),jpeg,{contentType:'image/png'}));
  await assertFails(uploadBytes(ref(own(),`community_publication_photos/${UID}/draft_other.jpg`),pdf,{contentType:'application/pdf'}));
  await assertFails(uploadBytes(ref(phoneOnly(),`community_publication_photos/phone-only-333/draft_new.jpg`),jpeg,{contentType:'image/jpeg'}));
});
```

---

## `tools/pass10_media_paths_smoke.kt`

```kotlin
package com.kutchmuslim.enterprise.features.profile

fun main() {
    val uid = "firebase-user-123"
    val cv = "specialized_profiles/$uid/career/resume_95c44e90-7157-4629-b4b7-b482fdace893.pdf"
    val photo = "specialized_photos/$uid/photo_95c44e90-7157-4629-b4b7-b482fdace893.jpg"
    check(SpecializedMediaPaths.cv(uid, cv))
    check(SpecializedMediaPaths.photo(uid, photo))
    check(!SpecializedMediaPaths.cv(uid, photo))
    check(!SpecializedMediaPaths.photo(uid, cv))
    check(!SpecializedMediaPaths.cv("another-user", cv))
    check(!SpecializedMediaPaths.photo("another-user", photo))
    check(!SpecializedMediaPaths.cv(uid, "https://example.com/file.pdf"))
    check(!SpecializedMediaPaths.photo(uid, "specialized_photos/$uid/../photo_a.jpg"))
    check(!SpecializedMediaPaths.photo(uid, "specialized_photos/$uid/photo_a.jpg?token=abc"))
    check(!SpecializedMediaPaths.cv(uid, "specialized_profiles/$uid/career/resume_.pdf"))
    println("Pass 10: 10 private media path checks passed")
}
```

---

## `tools/pass10_private_media_contract.test.cjs`

```javascript
"use strict";
const { test } = require("node:test");
const assert = require("node:assert/strict");
const fs = require("node:fs");
const path = require("node:path");
const root = path.resolve(__dirname, "..");
const read = p => fs.readFileSync(path.join(root, p), "utf8");
const base = "app/src/main/java/com/kutchmuslim/enterprise/features/profile/";
const native = read(base + "SpecializedPrivateMedia.kt");
const ui = read(base + "SpecializedMediaContent.kt");
const paths = read(base + "SpecializedMediaPaths.kt");
const rules = read("security/staging/storage.rules");
const emulatorTests = read("security/staging/tests/storage.rules.test.cjs");

test("private specialized attachments are create-only in staging Storage rules", () => {
  for (const m of [
    /match \/specialized_photos\/\{uid\}\/\{name\} \{([\s\S]*?)\n    \}/,
    /match \/specialized_profiles\/\{uid\}\/career\/\{name\} \{([\s\S]*?)\n    \}/
  ]) {
    const section = rules.match(m)?.[1];
    assert.ok(section, "private media Storage path missing");
    assert.match(section, /allow create: if activeOwner\(uid\)/);
    assert.match(section, /allow update: if false;/);
    assert.doesNotMatch(section, /allow create, update:/);
  }
});

test("emulator tests explicitly cover overwriting an existing photo and CV", () => {
  assert.match(emulatorTests, /specialized JPEG is immutable/);
  assert.match(emulatorTests, /private CV cannot be replaced in place/);
  assert.match(emulatorTests, /assertFails\(uploadBytes/);
});

test("native private paths are owner-specific file names and not URLs", () => {
  assert.match(paths, /objectPattern = Regex/);
  assert.match(paths, /fun cv\(uid: String, path: String\)/);
  assert.match(paths, /fun photo\(uid: String, path: String\)/);
  assert.match(native, /SpecializedMediaPaths\.cv\(uid, path\)/);
  assert.match(native, /SpecializedMediaPaths\.photo\(uid, path\)/);
});

test("media uploads and saving revalidate current Firebase Auth UID", () => {
  assert.match(native, /private fun isCurrentOwner/);
  assert.match(native, /Account changed before CV upload/);
  assert.match(native, /Account changed before photo upload/);
  assert.match(native, /Account changed while saving attachment/);
});

test("thumbnail fetches are owner-scoped and stale callbacks are discarded", () => {
  assert.match(ui, /DisposableEffect\(uid, path\)/);
  assert.match(ui, /if \(active && auth\.currentUser\?\.uid == uid\)/);
  assert.match(ui, /addAuthStateListener\(listener\)/);
  assert.match(ui, /removeAuthStateListener\(listener\)/);
  assert.match(ui, /if \(current\.currentUser\?\.uid != uid\)/);
  assert.match(ui, /remember\(uid, saved\["photoUrls"\]\)/);
});

test("CV cached preview is separated by member UID", () => {
  assert.match(native, /specialized_private\/\$uid/);
  assert.match(native, /Account changed while loading CV/);
});


test("legacy public CV links are not treated as private attachments", () => {
  assert.match(ui, /val hasPrivateCv = SpecializedMediaPaths\.cv\(uid, cvPath\)/);
  assert.match(ui, /Re-upload legacy CV as a private PDF/);
  assert.match(ui, /if \(hasPrivateCv\) \{/);
});
```

---
