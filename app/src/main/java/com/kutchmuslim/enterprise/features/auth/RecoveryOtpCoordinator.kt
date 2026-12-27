package com.kutchmuslim.enterprise.features.auth

import android.app.Activity
import com.google.firebase.FirebaseException
import com.google.firebase.auth.PhoneAuthCredential
import com.google.firebase.auth.PhoneAuthProvider
import com.kutchmuslim.enterprise.core.authentication.PasswordRecoveryRepository
import com.kutchmuslim.enterprise.core.authentication.PasswordRecoveryTarget

/** Platform OTP transport, separate from Compose fields, screen state, and Firebase repository. */
internal sealed interface RecoveryOtpEvent {
    data class CodeSent(val id: String, val token: PhoneAuthProvider.ForceResendingToken): RecoveryOtpEvent
    data class AutoVerified(val credential: PhoneAuthCredential): RecoveryOtpEvent
    data class Failed(val error: FirebaseException): RecoveryOtpEvent
    data class TimedOut(val id: String): RecoveryOtpEvent
}

internal class RecoveryOtpCoordinator(private val repository: PasswordRecoveryRepository) {
    fun send(activity: Activity, target: PasswordRecoveryTarget,
             token: PhoneAuthProvider.ForceResendingToken?,
             onEvent: (RecoveryOtpEvent) -> Unit) {
        repository.sendOtp(
            activity = activity, target = target, forceResendingToken = token,
            callbacks = object: PhoneAuthProvider.OnVerificationStateChangedCallbacks() {
                override fun onCodeSent(id: String, token: PhoneAuthProvider.ForceResendingToken) {
                    onEvent(RecoveryOtpEvent.CodeSent(id, token))
                }
                override fun onVerificationCompleted(credential: PhoneAuthCredential) {
                    onEvent(RecoveryOtpEvent.AutoVerified(credential))
                }
                override fun onVerificationFailed(error: FirebaseException) {
                    onEvent(RecoveryOtpEvent.Failed(error))
                }
                override fun onCodeAutoRetrievalTimeOut(id: String) {
                    onEvent(RecoveryOtpEvent.TimedOut(id))
                }
            }
        )
    }
}
