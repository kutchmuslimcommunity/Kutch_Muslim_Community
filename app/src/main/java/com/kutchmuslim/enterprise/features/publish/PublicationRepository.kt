package com.kutchmuslim.enterprise.features.publish

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.functions.FirebaseFunctions
import com.google.firebase.storage.FirebaseStorage
import com.google.firebase.storage.StorageMetadata

/** Firebase-only operations for Publish. UI/coordinators never access Firestore or Storage. */
internal object PublicationRepository {
    private val functions by lazy { FirebaseFunctions.getInstance("asia-south1") }
    private val storage by lazy { FirebaseStorage.getInstance() }
    private val auth get() = FirebaseAuth.getInstance()

    enum class Submission { FAILED, INVALID_RESPONSE, SUBMITTED, JOB_PUBLISHED, JOB_PENDING, PHOTO_UNAVAILABLE, PHOTO_PENDING, WITH_PHOTO, PHOTO_FAILED }

    fun isOwner(uid: String): Boolean = uid.isNotBlank() && auth.currentUser?.uid == uid

    fun reviewerClaim(uid: String, callback: (Boolean) -> Unit) {
        val member = auth.currentUser
        if (member?.uid != uid) { callback(false); return }
        member.getIdToken(false)
            .addOnSuccessListener { token ->
                callback(isOwner(uid) && token.claims["communityPublicationReviewer"] == true)
            }
            .addOnFailureListener { callback(false) }
    }

    fun submit(uid: String, payload: Map<String, Any>, photo: ByteArray?, callback: (Submission) -> Unit) {
        if (!isOwner(uid)) { callback(Submission.FAILED); return }
        functions.getHttpsCallable("submitCommunityPublicationV2")
            .call(payload + ("expectedOwnerUid" to uid))
            .addOnSuccessListener { response ->
                if (!isOwner(uid)) { callback(Submission.FAILED); return@addOnSuccessListener }
                val result = response.data as? Map<*, *>
                val id = result?.get("id") as? String
                val path = result?.get("photoPath") as? String
                if (id.isNullOrBlank()) { callback(Submission.INVALID_RESPONSE); return@addOnSuccessListener }
                if (payload["kind"] == "job") {
                    callback(when (result?.get("status")) {
                        "Approved" -> Submission.JOB_PUBLISHED
                        "Pending" -> Submission.JOB_PENDING
                        else -> Submission.INVALID_RESPONSE
                    }); return@addOnSuccessListener
                }
                if (photo == null) { callback(Submission.SUBMITTED); return@addOnSuccessListener }
                if (path.isNullOrBlank() || !path.startsWith("community_publication_photos/$uid/")) {
                    callback(Submission.PHOTO_UNAVAILABLE)
                    return@addOnSuccessListener
                }
                storage.reference.child(path)
                    .putBytes(photo, StorageMetadata.Builder().setContentType("image/jpeg").build())
                    .addOnSuccessListener {
                        if (!isOwner(uid)) {
                            callback(Submission.PHOTO_PENDING)
                        } else {
                            functions.getHttpsCallable("attachCommunityPublicationPhotoV2")
                                .call(mapOf("id" to id, "expectedOwnerUid" to uid))
                                .addOnSuccessListener { callback(Submission.WITH_PHOTO) }
                                .addOnFailureListener { callback(Submission.PHOTO_PENDING) }
                        }
                    }
                    .addOnFailureListener { callback(Submission.PHOTO_FAILED) }
            }
            .addOnFailureListener { callback(Submission.FAILED) }
    }

    fun lookupMember(memberId: String, callback: (String?) -> Unit) {
        functions.getHttpsCallable("lookupCommunityMemberV2")
            .call(mapOf("memberId" to memberId))
            .addOnSuccessListener { response ->
                val record = (response.data as? Map<*, *>)?.get("member") as? Map<*, *>
                callback(record?.get("fullName") as? String)
            }
            .addOnFailureListener { callback(null) }
    }

    fun delete(uid: String, id: String, callback: (Boolean) -> Unit) {
        if (!isOwner(uid)) { callback(false); return }
        functions.getHttpsCallable("deleteCommunityPublicationV2")
            .call(mapOf("id" to id, "expectedOwnerUid" to uid))
            .addOnSuccessListener { callback(isOwner(uid)) }
            .addOnFailureListener { callback(false) }
    }
}
