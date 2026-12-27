package com.kutchmuslim.enterprise.features.admin

import android.app.Activity
import com.kutchmuslim.enterprise.KmcApplication
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.PhoneAuthCredential
import com.google.firebase.auth.PhoneAuthOptions
import com.google.firebase.auth.PhoneAuthProvider
import com.google.firebase.functions.FirebaseFunctions
import java.util.concurrent.TimeUnit

/** Separate FirebaseAuth for SMS OTP. Never sign the main app out or replace its UID. */
internal const val ADMIN_OTP_FIREBASE_APP_NAME = "kmc-admin-stepup-isolated"

internal object AdminOtpStepUpRepository {
    data class Challenge(val id: String, val action: String)
    data class Proof(val challengeId: String, val phoneIdToken: String) {
        fun payload() = mapOf("challengeId" to challengeId, "phoneIdToken" to phoneIdToken)
    }

    private val primaryAuth by lazy { FirebaseAuth.getInstance() }
    private val auth by lazy { FirebaseAuth.getInstance(KmcApplication.ensureAdminOtpApp()) }
    private val functions by lazy { FirebaseFunctions.getInstance("asia-south1") }

    fun begin(uid: String, action: String, onResult: (Challenge?) -> Unit) {
        if (primaryAuth.currentUser?.uid != uid || action !in setOf("propose", "decide")) {
            onResult(null); return
        }
        // The owner mobile must be a real linked Auth provider, not an editable UI field.
        if (!Regex("^\\+91[0-9]{10}$").matches(primaryAuth.currentUser?.phoneNumber.orEmpty())) {
            onResult(null); return
        }
        auth.signOut()
        functions.getHttpsCallable("beginAdminOtpStepUpV2").call(mapOf("action" to action))
            .addOnSuccessListener { result ->
                val value = result.data as? Map<*, *>
                val id = value?.get("challengeId") as? String
                onResult(if (primaryAuth.currentUser?.uid == uid && id != null &&
                    Regex("^[0-9a-f]{48}$").matches(id)) Challenge(id, action) else null)
            }.addOnFailureListener { onResult(null) }
    }

    fun sendCode(activity: Activity, uid: String,
        callbacks: PhoneAuthProvider.OnVerificationStateChangedCallbacks
    ): Boolean {
        val account = primaryAuth.currentUser ?: return false
        if (account.uid != uid || !Regex("^\\+91[0-9]{10}$").matches(account.phoneNumber.orEmpty()))
            return false
        auth.signOut()
        val options = PhoneAuthOptions.newBuilder(auth)
            .setPhoneNumber(account.phoneNumber!!)
            .setTimeout(60L, TimeUnit.SECONDS)
            .setActivity(activity)
            .setCallbacks(callbacks)
            .build()
        PhoneAuthProvider.verifyPhoneNumber(options)
        return true
    }

    fun verify(uid: String, challenge: Challenge, credential: PhoneAuthCredential,
        onResult: (Proof?) -> Unit
    ) {
        val expected = primaryAuth.currentUser?.phoneNumber
        if (primaryAuth.currentUser?.uid != uid || expected == null) {
            cancel(); onResult(null); return
        }
        auth.signInWithCredential(credential)
            .addOnSuccessListener { signedIn ->
                val phoneUser = signedIn.user
                if (phoneUser?.uid != uid || phoneUser.phoneNumber != expected) {
                    cancel(); onResult(null)
                } else {
                    phoneUser.getIdToken(true)
                        .addOnSuccessListener { result ->
                            val token = result.token
                            val ok = primaryAuth.currentUser?.uid == uid &&
                                auth.currentUser?.uid == uid && token != null
                            onResult(if (ok) Proof(challenge.id, token!!) else null)
                            if (!ok) cancel()
                        }.addOnFailureListener { cancel(); onResult(null) }
                }
            }.addOnFailureListener { cancel(); onResult(null) }
    }

    fun cancel() { auth.signOut() }
}
