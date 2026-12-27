package com.kutchmuslim.enterprise.features.auth

/** Shared, Firebase-free contract between the recovery flow and its Compose UI. */
internal enum class RecoveryStage { Details, Otp, NewPassword }

internal data class RecoveryUiState(
    val stage: RecoveryStage = RecoveryStage.Details,
    val memberId: String = "",
    val dobDigits: String = "",
    val mobile: String = "",
    val otp: String = "",
    val newPassword: String = "",
    val confirmPassword: String = "",
    val passwordVisible: Boolean = false,
    val maskedMobile: String = "",
    val autoCodeAvailable: Boolean = false,
    val busy: Boolean = false,
    val hasExpiry: Boolean = false,
    val remainingSeconds: Int = 0,
    val resendSeconds: Int = 0,
    val errorId: Int? = null,
    val errorCode: String? = null
)
