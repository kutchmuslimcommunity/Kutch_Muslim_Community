package com.kutchmuslim.enterprise.features.religious

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.functions.FirebaseFunctions

/** Firebase-only identity, reviewer claim, and institution submission operations. */
internal object InstitutionSubmissionRepository {
    private val auth get() = FirebaseAuth.getInstance()
    private val functions by lazy { FirebaseFunctions.getInstance("asia-south1") }

    fun isCurrentMember(uid: String): Boolean =
        uid.isNotBlank() && auth.currentUser?.uid == uid

    fun reviewerClaim(uid: String, result: (Boolean) -> Unit) {
        val user = auth.currentUser
        if (user?.uid != uid) { result(false); return }
        user.getIdToken(true)
            .addOnSuccessListener { token ->
                result(auth.currentUser?.uid == uid && token.claims["communityInstitutionReviewer"] == true)
            }
            .addOnFailureListener { result(false) }
    }

    fun submit(uid: String, payload: Map<String, Any>, result: (String?) -> Unit) {
        if (!isCurrentMember(uid)) {
            result("Sign in with the current account")
            return
        }
        functions.getHttpsCallable("submitInstitutionChangeV2")
            .call(payload)
             .addOnSuccessListener { response ->
                val status = (response.data as? Map<*, *>)?.get("status")
                if (!isCurrentMember(uid)) result("Sign in with the current account")
                else if (status == "Published") result(null)
                else result("Direct institution saving is not enabled. [INSTITUTION_DIRECT_DISABLED]")
            }
            .addOnFailureListener { result(it.localizedMessage ?: "Unable to save") }
    }
}
