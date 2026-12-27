package com.kutchmuslim.enterprise.features.publish

import com.google.firebase.functions.FirebaseFunctions

/** Submission/review Firebase operations. Authorization and revision checks are server-side. */
internal object PublicationReviewRepository {
    private val functions by lazy { FirebaseFunctions.getInstance("asia-south1") }

    fun decide(
        id: String, revision: Int, kind: String, action: String,
        identityConfirmed: Boolean, rejectionReason: String,
        completed: (Boolean) -> Unit
    ) {
        if (id.isBlank() || revision <= 0 || action !in setOf("approve", "reject") ||
            (kind == "death" && action == "approve" && !identityConfirmed)) {
            completed(false)
            return
        }
        val args = mutableMapOf<String, Any>(
            "id" to id, "revision" to revision, "action" to action
        )
        if (action == "reject") args["reason"] = rejectionReason
        if (kind == "death" && action == "approve") args["identityConfirmed"] = true
        functions.getHttpsCallable("reviewCommunityPublicationV2")
            .call(args)
            .addOnSuccessListener { completed(true) }
            .addOnFailureListener { completed(false) }
    }
}
