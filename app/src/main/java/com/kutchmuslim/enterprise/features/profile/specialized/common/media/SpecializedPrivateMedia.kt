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
import com.kutchmuslim.enterprise.features.shared.kmcFirebaseCode

/** Store owner-only Storage paths, NEVER public download-token URLs. Requires strict Storage rules. */
internal class SpecializedPrivateMedia(private val context: Context) {
    companion object {
        fun revisionMillis(value: Any?): Long? = (value as? com.google.firebase.Timestamp)?.toDate()?.time
    }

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
                        .addOnFailureListener { callback(null, "CV upload rejected. Check connection or storage access. [${kmcFirebaseCode(it)}]") }
                }
            } catch (e: Exception) {
                error(callback, if (e is IllegalArgumentException) e.message ?: "Invalid PDF [CV_INVALID_PDF]" else "Cannot read selected PDF. Choose a readable file. [CV_READ_FAILED]")
            }
        }.start()
    }

    fun uploadPhoto(uid: String, uri: Uri, career: Boolean = false, callback: (String?, String?) -> Unit) {
        if (!isCurrentOwner(uid)) {
            error(callback, "Sign in with the correct member account")
            return
        }
        Thread {
            try {
                val original = decodeImage(context, uri)
                    ?: throw IllegalArgumentException("Could not open photo")
                val longest = maxOf(original.width, original.height)
                // Matrimonial gallery images are bounded for fast mobile transfer; Career stays unchanged.
                val edge = if (career) 1500 else 1024
                val bitmap = if (longest > edge) {
                    val scale = edge.toFloat() / longest
                    Bitmap.createScaledBitmap(original,
                        (original.width * scale).toInt().coerceAtLeast(1),
                        (original.height * scale).toInt().coerceAtLeast(1), true)
                } else original
                val buffer = ByteArrayOutputStream()
                val bytes = if (career) {
                    if (!bitmap.compress(Bitmap.CompressFormat.JPEG, 85, buffer)) throw IllegalArgumentException("Photo conversion failed")
                    buffer.toByteArray()
                } else {
                    var prepared: ByteArray? = null
                    for (quality in listOf(85, 70, 55, 40, 25, 10)) {
                        buffer.reset()
                        if (bitmap.compress(Bitmap.CompressFormat.JPEG, quality, buffer) && buffer.size() <= 256 * 1024) {
                            prepared = buffer.toByteArray(); break
                        }
                    }
                    prepared ?: throw IllegalArgumentException("Photo cannot be reduced to the gallery limit")
                }
                if (bytes.size > 6 * 1024 * 1024) throw IllegalArgumentException("Photo is too large")
                val path = "specialized_photos/$uid/photo_${if (career) "career_" else ""}${UUID.randomUUID()}.jpg"
                main.post {
                    if (!isCurrentOwner(uid)) {
                        callback(null, "Account changed before photo upload")
                        return@post
                    }
                    storage.reference.child(path).putBytes(
                        bytes, StorageMetadata.Builder().setContentType("image/jpeg").build()
                    ).addOnSuccessListener { callback(path, null) }
                        .addOnFailureListener { callback(null, "Photo upload failed. Check network or storage permission. [${kmcFirebaseCode(it)}]") }
                }
            } catch (e: Exception) {
                error(callback, "Unable to read or resize the selected photo. [CAREER_PHOTO_READ_FAILED]")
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
            type == "career" && updates.keys == setOf("careerPhotoPath") -> mapOf(
                "type" to "career", "expectedRevision" to expectedRevision, "careerPhotoPath" to updates["careerPhotoPath"]
            )
            type == "matrimonial" && updates.keys == setOf("photoUrls", "status") -> mapOf(
                "type" to "matrimonial", "expectedRevision" to expectedRevision,
                "photoUrls" to updates["photoUrls"], "directPhotoDisclosureVersion" to 1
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
            .addOnFailureListener { failure ->
                val safe = (failure as? com.google.firebase.functions.FirebaseFunctionsException)?.message
                    ?.takeIf { it in setOf("MATRIMONIAL_MEDIA_DISABLED", "Matrimonial profile is not enabled.", "Specialized editing is not enabled.", "Save your specialized profile before uploading attachments.", "This profile changed. Reload and try again.", "Career profile is not enabled.", "Upload the attachment before saving.", "The attachment type or size is not allowed.", "Verified census ownership is required.") }
                callback((safe ?: "Attachment confirmation unavailable. Reload profile before retrying.") + " [${kmcFirebaseCode(failure)}]", null)
            }
    }

    fun deleteOwnedPath(uid: String, path: String, onComplete: ((String?) -> Unit)? = null) {
        if (isCurrentOwner(uid) &&
            (SpecializedMediaPaths.photo(uid, path) || SpecializedMediaPaths.careerPhoto(uid, path) || SpecializedMediaPaths.cv(uid, path))) {
            storage.reference.child(path).delete()
                .addOnSuccessListener { onComplete?.invoke(null) }
                .addOnFailureListener { failure ->
                    val missing = (failure as? com.google.firebase.storage.StorageException)?.errorCode == com.google.firebase.storage.StorageException.ERROR_OBJECT_NOT_FOUND
                    onComplete?.invoke(if (missing) null else kmcFirebaseCode(failure))
                }
        } else onComplete?.invoke("CV_OWNER_OR_PATH_INVALID")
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
                } catch (_: Exception) { callback("Cannot open PDF viewer. Install a PDF reader. [CV_VIEWER_UNAVAILABLE]") }
            }.addOnFailureListener { callback("Cannot download CV. Check connection and file access. [${kmcFirebaseCode(it)}]") }
    }
}
