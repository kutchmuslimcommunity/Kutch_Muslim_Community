package com.kutchmuslim.enterprise.features.religious

import com.google.firebase.functions.FirebaseFunctions

/** Network operations only. No Compose/UI dependencies or direct Firestore reads. */
internal object InstitutionReviewRepository {
    private val functions by lazy { FirebaseFunctions.getInstance("asia-south1") }

    fun decide(
        id: String,
        revision: Int,
        action: String,
        reason: String?,
        finished: (Boolean) -> Unit
    ) {
        if (id.isBlank() || revision != 1 || action !in setOf("approve", "reject") ||
            (action == "reject" && reason !in setOf("DUPLICATE", "INVALID", "UNVERIFIED", "INAPPROPRIATE"))) {
            finished(false)
            return
        }
        val args = mutableMapOf<String, Any>(
            "id" to id, "revision" to revision, "action" to action
        )
        if (action == "reject") args["reason"] = requireNotNull(reason)
        functions.getHttpsCallable("reviewInstitutionChangeV2").call(args)
            .addOnSuccessListener { finished(true) }
            .addOnFailureListener { finished(false) }
    }
}
