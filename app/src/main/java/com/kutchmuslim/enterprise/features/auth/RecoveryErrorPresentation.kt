package com.kutchmuslim.enterprise.features.auth

import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.functions.FirebaseFunctionsException
import com.kutchmuslim.enterprise.core.authentication.RecoverySignedInException
import com.kutchmuslim.enterprise.core.localization.R as LocalizedR

/** Localized diagnostics only. Never expose account-identifying server details in UI. */
internal fun recoveryErrorResource(error: Throwable): Int {
    return when (error) {
        is RecoverySignedInException ->
            LocalizedR.string.kmc_recovery_v2_signed_in

        is FirebaseFunctionsException -> when (error.code) {
            FirebaseFunctionsException.Code.INVALID_ARGUMENT ->
                LocalizedR.string.kmc_recovery_v2_invalid_details

            FirebaseFunctionsException.Code.RESOURCE_EXHAUSTED ->
                LocalizedR.string.kmc_recovery_throttled

            FirebaseFunctionsException.Code.FAILED_PRECONDITION ->
                LocalizedR.string.kmc_recovery_v2_updates_locked

            FirebaseFunctionsException.Code.UNAUTHENTICATED,
            FirebaseFunctionsException.Code.PERMISSION_DENIED ->
                LocalizedR.string.kmc_recovery_expired

            FirebaseFunctionsException.Code.UNAVAILABLE,
            FirebaseFunctionsException.Code.DEADLINE_EXCEEDED ->
                LocalizedR.string.kmc_recovery_network

            else -> LocalizedR.string.kmc_recovery_generic
        }

        is FirebaseTooManyRequestsException ->
            LocalizedR.string.kmc_recovery_throttled

        is FirebaseAuthInvalidCredentialsException ->
            LocalizedR.string.kmc_recovery_invalid_otp

        else -> LocalizedR.string.kmc_recovery_generic
    }
}

internal fun recoveryDiagnosticCode(error: Throwable): String {
    return when (error) {
        is FirebaseFunctionsException ->
            "FUNCTION_${error.code.name}"

        is FirebaseAuthException ->
            error.errorCode

        is RecoverySignedInException ->
            "SIGNED_IN_SESSION"

        else -> error.javaClass.simpleName
    }
}

