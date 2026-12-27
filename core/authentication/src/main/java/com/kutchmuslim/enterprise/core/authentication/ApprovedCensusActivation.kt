package com.kutchmuslim.enterprise.core.authentication

import android.app.Activity
import android.util.Log
import com.google.firebase.FirebaseException
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.PhoneAuthCredential
import com.google.firebase.auth.PhoneAuthOptions
import com.google.firebase.auth.PhoneAuthProvider
import com.google.firebase.functions.FirebaseFunctions
import com.google.firebase.functions.FirebaseFunctionsException
import kotlinx.coroutines.tasks.await
import java.util.concurrent.TimeUnit

/**
 * First-login OTP for an APPROVED CENSUS-ONLY MEMBER (no pre-existing email UID).
 * The Firebase Phone Authentication UID verifies the SHARED family phone only.
 * The server creates an independent email/password Firebase UID for each Member ID.
 * Initial password is exactly the registered 10-digit mobile; no reset on retry.
 * The client signs into the resulting member account before opening Home.
 */
class ApprovedCensusActivation(
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
    private val functions: FirebaseFunctions = FirebaseFunctions.getInstance("asia-south1")
) {
    /** A diagnostic-only stage and SDK code. Never includes member data or tokens. */
    class ActivationFailure(
        val stage: String,
        val code: String,
        cause: Throwable
    ) : Exception("Activation failed at $stage ($code)", cause)

    data class Challenge(
        val verificationId: String,
        val resendToken: PhoneAuthProvider.ForceResendingToken?
    )

    sealed interface Event {
        data class CodeSent(val challenge: Challenge) : Event
        data class AutomaticVerification(val credential: PhoneAuthCredential) : Event
        data class Failed(val cause: FirebaseException) : Event
    }

    fun sendOtp(
        activity: Activity,
        mobile: String,
        onEvent: (Event) -> Unit,
        resendToken: PhoneAuthProvider.ForceResendingToken? = null
    ) {
        require(MOBILE.matches(mobile)) { "Enter a valid Indian mobile number." }
        assertExpectedFirebaseProject()
        // Do not silently switch away from an already signed-in member account.
        check(auth.currentUser == null) { "Sign out of the current account before activation." }
        val options = PhoneAuthOptions.newBuilder(auth)
            .setPhoneNumber("+91$mobile")
            .setTimeout(60L, TimeUnit.SECONDS)
            .setActivity(activity)
            .setCallbacks(object : PhoneAuthProvider.OnVerificationStateChangedCallbacks() {
                override fun onVerificationCompleted(credential: PhoneAuthCredential) {
                    onEvent(Event.AutomaticVerification(credential))
                }

                override fun onVerificationFailed(exception: FirebaseException) {
                    onEvent(Event.Failed(exception))
                }

                override fun onCodeSent(
                    verificationId: String,
                    token: PhoneAuthProvider.ForceResendingToken
                ) {
                    onEvent(Event.CodeSent(Challenge(verificationId, token)))
                }
            })
        if (resendToken != null) options.setForceResendingToken(resendToken)
        PhoneAuthProvider.verifyPhoneNumber(options.build())
    }

    fun credential(challenge: Challenge, code: String): PhoneAuthCredential {
        require(Regex("^[0-9]{6}$").matches(code)) { "Enter the six-digit OTP." }
        return PhoneAuthProvider.getCredential(challenge.verificationId, code)
    }

    suspend fun verifyAndActivate(
        memberId: String,
        mobile: String,
        credential: PhoneAuthCredential
    ): String {
        require(MEMBER_ID.matches(memberId) && memberId != "10527658") {
            "Invalid Member ID."
        }
        require(MOBILE.matches(mobile)) { "Invalid mobile number." }
        assertExpectedFirebaseProject()
        check(auth.currentUser == null) { "Sign out before activating a new account." }

        var phoneSignedIn = false
        var memberSignedIn = false
        var stage = "PHONE_SIGN_IN"
        try {
            val result = auth.signInWithCredential(credential).await()
            val verifier = result.user ?: error("Phone authentication did not return an account.")
            phoneSignedIn = true

            stage = "PHONE_MATCH"
            check(verifier.phoneNumber == "+91$mobile") { "Verified phone does not match." }

            stage = "SERVER_ACTIVATION"
            val response = functions.getHttpsCallable("activateApprovedCensusMemberV2")
                .call(mapOf("memberId" to memberId)).await()
            val payload = response.data as? Map<*, *>
            check(payload?.get("activated") == true) { "Server did not confirm activation." }
            if (payload?.get("alreadyActive") == true) {
                // Never overwrite a password a member may have changed already.
                auth.signOut()
                phoneSignedIn = false
                throw ActivationFailure("ALREADY_ACTIVE", "USE_EXISTING_MEMBER_PASSWORD",
                    IllegalStateException("Already activated"))
            }

            stage = "SIGN_IN_INDEPENDENT_MEMBER"
            // The OTP identity may belong to ANOTHER relative on the same phone.
            // Do not modify that person's UID, password, or user profile.
            auth.signOut()
            phoneSignedIn = false
            val memberResult = auth.signInWithEmailAndPassword(
                "$memberId@kutchmuslim.com", mobile
            ).await()
            val memberUser = memberResult.user ?: error("Member account login failed.")
            memberSignedIn = true
            check(memberUser.email == "$memberId@kutchmuslim.com") {
                "The member account does not match."
            }

            stage = "VERIFY_ACTIVE_PROFILE"
            memberUser.getIdToken(true).await()
            val status = functions.getHttpsCallable("getMemberSignInStatusV2")
                .call(mapOf("memberId" to memberId)).await()
            check((status.data as? Map<*, *>)?.get("state") == "active") {
                "Server has not verified the activated member."
            }
            check(auth.currentUser?.uid == memberUser.uid) { "Session changed." }
            return memberUser.uid
        } catch (cancel: kotlinx.coroutines.CancellationException) {
            if (phoneSignedIn || memberSignedIn) auth.signOut()
            throw cancel
        } catch (failure: Exception) {
            val code = when (failure) {
                is ActivationFailure -> failure.code
                is FirebaseFunctionsException -> failure.code.name
                is FirebaseAuthException -> failure.errorCode
                is IllegalStateException -> "STATE_NOT_CONFIRMED"
                else -> failure.javaClass.simpleName
            }
            Log.w("KMCActivation", "ACTIVATION_FAILED stage=$stage code=$code")
            if (phoneSignedIn || memberSignedIn) auth.signOut()
            if (failure is ActivationFailure) throw failure
            throw ActivationFailure(stage, code, failure)
        }
    }

    private fun assertExpectedFirebaseProject() {
        // This project deliberately uses one Firebase backend. Keep this local
        // target guard; the callable separately enforces the production enable
        // flag, verified Firebase phone provider and registered-mobile match.
        val projectId = FirebaseApp.getInstance().options.projectId
        check(projectId == "kutchmuslimcommunity-12f45") {
            "This app is connected to an unexpected Firebase project."
        }
    }

    companion object {
        private val MEMBER_ID = Regex("^[0-9]{8}$")
        private val MOBILE = Regex("^[6-9][0-9]{9}$")
    }
}
