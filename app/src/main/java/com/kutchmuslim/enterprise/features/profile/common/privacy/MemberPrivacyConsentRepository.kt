package com.kutchmuslim.enterprise.features.profile

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.functions.FirebaseFunctions

/** Firebase-only boundary. The server remains authoritative for consent dependencies. */
internal object MemberPrivacyConsentRepository {
    private val functions by lazy { FirebaseFunctions.getInstance("asia-south1") }

    fun update(uid: String, kind: String, allowed: Boolean, done: (Boolean) -> Unit) {
        if (uid.isBlank() || FirebaseAuth.getInstance().currentUser?.uid != uid) {
            done(false)
            return
        }
        functions.getHttpsCallable("setMemberPrivacyConsentV2")
            .call(mapOf("kind" to kind, "enabled" to allowed))
            .addOnSuccessListener { done(true) }
            .addOnFailureListener { done(false) }
    }
}
