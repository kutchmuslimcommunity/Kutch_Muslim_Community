package com.kutchmuslim.enterprise.core.authentication

import com.google.firebase.FirebaseNetworkException
import com.google.firebase.functions.FirebaseFunctionsException

/** No private registration fields or raw server payload are exposed to the UI. */
enum class RegistrationFailureReason {
    INTAKE_DISABLED, ALREADY_REGISTERED, DECEASED_DEPENDENT, INVALID_DETAILS,
    PHOTO_STORAGE, APP_CHECK_OR_PERMISSION, SERVICE_NOT_DEPLOYED, RATE_LIMIT,
    NETWORK, SERVER_UNAVAILABLE, STORAGE_NOT_CONFIRMED, UNKNOWN
}

fun classifyRegistrationFailure(error: Throwable): RegistrationFailureReason {
    if (error is FirebaseNetworkException) return RegistrationFailureReason.NETWORK
    if (error is FirebaseFunctionsException) {
        val serverMessage = error.message.orEmpty()
        if (serverMessage.contains("Census intake is not enabled", ignoreCase = true))
            return RegistrationFailureReason.INTAKE_DISABLED
        if (serverMessage.contains("Deceased members cannot be added", ignoreCase = true))
            return RegistrationFailureReason.DECEASED_DEPENDENT
        if (serverMessage.contains("Private photo storage unavailable", ignoreCase = true))
            return RegistrationFailureReason.PHOTO_STORAGE
        return when (error.code.name) {
            "ALREADY_EXISTS" -> RegistrationFailureReason.ALREADY_REGISTERED
            "FAILED_PRECONDITION" -> RegistrationFailureReason.INVALID_DETAILS
            "INVALID_ARGUMENT", "OUT_OF_RANGE" -> RegistrationFailureReason.INVALID_DETAILS
            "PERMISSION_DENIED", "UNAUTHENTICATED" -> RegistrationFailureReason.APP_CHECK_OR_PERMISSION
            "NOT_FOUND", "UNIMPLEMENTED" -> RegistrationFailureReason.SERVICE_NOT_DEPLOYED
            "RESOURCE_EXHAUSTED" -> RegistrationFailureReason.RATE_LIMIT
            "UNAVAILABLE", "DEADLINE_EXCEEDED" -> RegistrationFailureReason.SERVER_UNAVAILABLE
            else -> RegistrationFailureReason.UNKNOWN
        }
    }
    if (error is IllegalArgumentException) return RegistrationFailureReason.INVALID_DETAILS
    if (error.message.orEmpty().contains("field-wise V4 storage", ignoreCase = true))
        return RegistrationFailureReason.STORAGE_NOT_CONFIRMED
    val message = error.message.orEmpty()
    if (message.contains("already registered", ignoreCase = true))
        return RegistrationFailureReason.ALREADY_REGISTERED
    if (message.contains("network", ignoreCase = true) ||
        message.contains("unable to resolve host", ignoreCase = true))
        return RegistrationFailureReason.NETWORK
    return RegistrationFailureReason.UNKNOWN
}
