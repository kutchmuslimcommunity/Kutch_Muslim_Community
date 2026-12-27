package com.kutchmuslim.enterprise.core.authentication

import android.app.Activity
import com.google.firebase.FirebaseException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.PhoneAuthCredential
import com.google.firebase.auth.PhoneAuthOptions
import com.google.firebase.auth.PhoneAuthProvider
import com.google.firebase.functions.FirebaseFunctions
import kotlinx.coroutines.tasks.await
import java.util.concurrent.TimeUnit

/**
 * First-login phone ownership proof for an EXISTING email/password Firebase UID.
 * NEVER call signInWithCredential() here: doing so can create a second Firebase UID.
 */
class MemberPhoneActivation(
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
    private val functions: FirebaseFunctions = FirebaseFunctions.getInstance("asia-south1")
) {
    data class Challenge(
        val verificationId: String,
        val resendToken: PhoneAuthProvider.ForceResendingToken?
    )

    sealed interface Event {
        data class CodeSent(val challenge: Challenge) : Event
        data class AutomaticVerification(val credential: PhoneAuthCredential) : Event
        data class Failed(val exception: FirebaseException) : Event
    }

    fun sendOtp(
        activity: Activity,
        expectedUid: String,
        registeredMobile: String,
        onEvent: (Event) -> Unit,
        resendToken: PhoneAuthProvider.ForceResendingToken? = null
    ) {
        require(Regex("^[6-9][0-9]{9}$").matches(registeredMobile)) {
            "Invalid registered mobile."
        }
        require(auth.currentUser?.uid == expectedUid) { "Your session has changed. Please sign in again." }
        val builder = PhoneAuthOptions.newBuilder(auth)
            .setPhoneNumber("+91$registeredMobile")
            .setTimeout(60L, TimeUnit.SECONDS)
            .setActivity(activity)
            .setCallbacks(object : PhoneAuthProvider.OnVerificationStateChangedCallbacks() {
                override fun onVerificationCompleted(credential: PhoneAuthCredential) =
                    onEvent(Event.AutomaticVerification(credential))

                override fun onVerificationFailed(error: FirebaseException) =
                    onEvent(Event.Failed(error))

                override fun onCodeSent(
                    verificationId: String,
                    token: PhoneAuthProvider.ForceResendingToken
                ) = onEvent(Event.CodeSent(Challenge(verificationId, token)))
            })
        if (resendToken != null) builder.setForceResendingToken(resendToken)
        PhoneAuthProvider.verifyPhoneNumber(builder.build())
    }

    fun otpCredential(challenge: Challenge, code: String): PhoneAuthCredential {
        require(Regex("^[0-9]{6}$").matches(code)) { "Enter the six-digit OTP." }
        return PhoneAuthProvider.getCredential(challenge.verificationId, code)
    }

    suspend fun verifyAndActivate(
        expectedUid: String,
        memberId: String,
        registeredMobile: String,
        credential: PhoneAuthCredential
    ) {
        require(Regex("^[0-9]{8}$").matches(memberId)) { "Invalid Member ID." }
        val current = auth.currentUser
            ?: error("Please sign in again before entering OTP.")
        check(current.uid == expectedUid) { "Your sign-in session changed." }
        check(current.email == "$memberId@kutchmuslim.com") { "Member identity mismatch." }

        // LINK the phone provider to the already-authenticated email/password UID.
        // Collision with a different UID is intentionally not auto-merged.
        if (current.phoneNumber != "+91$registeredMobile") {
            current.linkWithCredential(credential).await()
        }
        val linkedUser = auth.currentUser
        check(linkedUser?.uid == expectedUid && linkedUser.phoneNumber == "+91$registeredMobile") {
            "Phone verification did not match this account."
        }

        val result = functions.getHttpsCallable("activateExistingMemberV2")
            .call(mapOf("memberId" to memberId)).await()
        val payload = result.data as? Map<*, *>
        check(payload?.get("activated") == true) {
            "The server could not confirm activation."
        }
    }
}
