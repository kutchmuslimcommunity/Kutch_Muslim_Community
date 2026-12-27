
package com.kutchmuslim.enterprise.core.authentication

import android.app.Activity

import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.PhoneAuthCredential
import com.google.firebase.auth.PhoneAuthOptions
import com.google.firebase.auth.PhoneAuthProvider
import com.google.firebase.functions.FirebaseFunctions

import kotlinx.coroutines.tasks.await

import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit

data class PasswordRecoveryTarget(
    val memberId: String,
    val mobile: String,
    val maskedMobile: String,
    val resetSessionId: String,
    val expiresInSeconds: Long
)

class RecoverySignedInException :
    IllegalStateException("Sign out before recovering a password.")

/**
 * Recovery lives in its OWN FirebaseApp, Auth and Functions instances.
 * A temporary phone credential must never sign into the normal application.
 * The matching named FirebaseApp and App Check provider are configured by
 * KmcApplication on demand, before the recovery repository is created.
 */
const val RECOVERY_FIREBASE_APP_NAME = "kmc-recovery-isolated"

class PasswordRecoveryRepository {
    private val recoveryApp: FirebaseApp = FirebaseApp.getInstance(RECOVERY_FIREBASE_APP_NAME)
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(recoveryApp)
    private val primaryAuth: FirebaseAuth = FirebaseAuth.getInstance()
    private val functions: FirebaseFunctions = FirebaseFunctions.getInstance(recoveryApp, "asia-south1")

    init {
        // Never resume an abandoned phone-auth recovery session after relaunch.
        auth.signOut()
    }

    private fun requireSignedOutOfMainApp() {
        if (primaryAuth.currentUser != null) throw RecoverySignedInException()
    }

    companion object {
        private val ID_PATTERN = Regex("^[0-9]{8}$")
        private val MOBILE_PATTERN = Regex("^[0-9]{10}$")
        private val OTP_PATTERN = Regex("^[0-9]{6}$")
        private val SESSION_PATTERN = Regex("^[a-fA-F0-9]{64}$")
    }

    private fun validDob(dob: String): Boolean {
        if (!Regex("^\\d{2}/\\d{2}/\\d{4}$").matches(dob)) {
            return false
        }

        val format = SimpleDateFormat(
            "dd/MM/yyyy",
            Locale.US
        ).apply {
            isLenient = false
            timeZone = TimeZone.getTimeZone("UTC")
        }

        return try {
            val date = format.parse(dob)
            date != null && format.format(date) == dob
        } catch (_: Exception) {
            false
        }
    }

    suspend fun initiateRecovery(
        memberId: String,
        dob: String,
        mobile: String
    ): PasswordRecoveryTarget {
        require(ID_PATTERN.matches(memberId)) {
            "Invalid Member ID."
        }
        require(validDob(dob)) {
            "Invalid date of birth."
        }
        require(MOBILE_PATTERN.matches(mobile)) {
            "Invalid mobile number."
        }

        requireSignedOutOfMainApp()
        if (auth.currentUser != null) {
            throw RecoverySignedInException()
        }

        val response = functions
            .getHttpsCallable("beginMemberPasswordRecoveryV2")
            .call(
                mapOf(
                    "memberId" to memberId,
                    "dob" to dob,
                    "mobile" to mobile
                )
            )
            .await()

        val data = response.data as? Map<*, *>
            ?: error("Invalid recovery response.")

        val sessionId = data["sessionId"] as? String
            ?: error("Recovery session missing.")

        check(SESSION_PATTERN.matches(sessionId)) {
            "Invalid recovery session."
        }

        val lifetime = (
                data["expiresInSeconds"] as? Number
                )?.toLong() ?: 600L

        return PasswordRecoveryTarget(
            memberId = memberId,
            mobile = mobile,
            maskedMobile = "•••••••${mobile.takeLast(3)}",
            resetSessionId = sessionId,
            expiresInSeconds = lifetime.coerceIn(1L, 600L)
        )
    }

    fun sendOtp(
        activity: Activity,
        target: PasswordRecoveryTarget,
        callbacks:
        PhoneAuthProvider.OnVerificationStateChangedCallbacks,
        forceResendingToken:
        PhoneAuthProvider.ForceResendingToken? = null
    ) {
        require(MOBILE_PATTERN.matches(target.mobile)) {
            "Invalid mobile number."
        }

        requireSignedOutOfMainApp()
        if (auth.currentUser != null) {
            throw RecoverySignedInException()
        }

        val builder = PhoneAuthOptions
            .newBuilder(auth)
            .setPhoneNumber("+91${target.mobile}")
            .setTimeout(60L, TimeUnit.SECONDS)
            .setActivity(activity)
            .setCallbacks(callbacks)

        if (forceResendingToken != null) {
            builder.setForceResendingToken(forceResendingToken)
        }

        PhoneAuthProvider.verifyPhoneNumber(
            builder.build()
        )
    }

    suspend fun verifyOtp(
        verificationId: String,
        otp: String,
        target: PasswordRecoveryTarget
    ): Boolean {
        require(verificationId.isNotBlank()) {
            "Verification ID missing."
        }

        require(OTP_PATTERN.matches(otp)) {
            "Invalid verification code."
        }

        requireSignedOutOfMainApp()
        if (auth.currentUser != null) {
            throw RecoverySignedInException()
        }

        val credential = PhoneAuthProvider.getCredential(
            verificationId,
            otp
        )

        return verifyCredential(credential, target)
    }

    suspend fun verifyAutomaticCredential(
        credential: PhoneAuthCredential,
        target: PasswordRecoveryTarget
    ): Boolean {
        requireSignedOutOfMainApp()
        if (auth.currentUser != null) {
            throw RecoverySignedInException()
        }

        return verifyCredential(credential, target)
    }

    private suspend fun verifyCredential(
        credential: PhoneAuthCredential,
        target: PasswordRecoveryTarget
    ): Boolean {
        // Phone sign-in is temporary for this recovery flow. Never leave a
        // partially verified Firebase session behind after any failure.
        return try {
            val user = auth.signInWithCredential(credential).await().user
            val verifiedPhone = user?.phoneNumber?.removePrefix("+91")
            if (user == null || verifiedPhone != target.mobile) {
                auth.signOut()
                false
            } else {
                user.getIdToken(true).await()
                // Server checks OTP provider, UID, verified phone and unexpired
                // one-use session BEFORE the password entry stage is shown.
                val result = functions
                    .getHttpsCallable("checkMemberRecoveryProofV2")
                    .call(mapOf("sessionId" to target.resetSessionId))
                    .await()
                val response = result.data as? Map<*, *>
                check(response?.get("verified") == true) {
                    "Recovery proof was not accepted."
                }
                true
            }
        } catch (error: Exception) {
            auth.signOut()
            throw error
        }
    }

    suspend fun updatePassword(
        target: PasswordRecoveryTarget,
        newPassword: String
    ): Boolean {
        require(MemberPasswordPolicy.validate(newPassword, target.memberId, target.mobile)) {
            "Password must have 10-128 characters, letters and numbers, and not include member ID or mobile."
        }

        check(SESSION_PATTERN.matches(target.resetSessionId)) {
            "Invalid recovery session."
        }

        requireSignedOutOfMainApp()
        val user = auth.currentUser
            ?: error("Phone verification is required.")

        check(
            user.phoneNumber?.removePrefix("+91") ==
                    target.mobile
        ) {
            "Verified mobile does not match."
        }

        user.getIdToken(true).await()

        val response = functions
            .getHttpsCallable("completeMemberPasswordRecoveryV2")
            .call(
                mapOf(
                    "sessionId" to target.resetSessionId,
                    "newPassword" to newPassword
                )
            )
            .await()

        val data = response.data as? Map<*, *>
        val success = data?.get("success") == true

        if (success) {
            auth.signOut()
        }

        return success
    }

    fun cancelRecovery() {
        auth.signOut()
    }
}
