package com.kutchmuslim.enterprise.features.shared

import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.functions.FirebaseFunctionsException

/** Preserve the real Firebase SDK code when available; do not leak exception messages. */
internal fun kmcFirebaseCode(failure: Throwable): String {
    val chain = generateSequence(failure) { current ->
        current.cause?.takeIf { it !== current }
    }.take(6)
    for (error in chain) {
        when (error) {
            is com.google.firebase.storage.StorageException -> return "STORAGE_${error.errorCode.toString().replace('-', 'N')}"
            is FirebaseFunctionsException -> return "FUNCTION_${error.code.name}"
            is FirebaseAuthException -> return error.errorCode
            is FirebaseTooManyRequestsException -> return "ERROR_TOO_MANY_REQUESTS"
            is FirebaseNetworkException -> return "ERROR_NETWORK_REQUEST_FAILED"
        }
    }
    return "UNKNOWN"
}

internal fun kmcFirebaseErrorNotice(failure: Throwable, context: String, stage: String = ""): KmcErrorNotice {
    val code = kmcFirebaseCode(failure)
    return kmcErrorNotice(context, code, stage)
}
