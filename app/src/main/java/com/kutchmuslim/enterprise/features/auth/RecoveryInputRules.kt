package com.kutchmuslim.enterprise.features.auth

import com.kutchmuslim.enterprise.core.authentication.MemberPasswordPolicy

/** Form-only rules. The trusted Firebase backend independently validates identity and resets. */
internal enum class RecoveryInputIssue { MEMBER_ID, DOB, MOBILE, OTP, PASSWORD, MISMATCH }

internal object RecoveryInputRules {
    fun details(memberId: String, dobDigits: String, mobile: String): RecoveryInputIssue? = when {
        !Regex("^[0-9]{8}$").matches(memberId) -> RecoveryInputIssue.MEMBER_ID
        !Regex("^[0-9]{8}$").matches(dobDigits) -> RecoveryInputIssue.DOB
        !Regex("^[0-9]{10}$").matches(mobile) -> RecoveryInputIssue.MOBILE
        else -> null
    }

    fun canVerifyManualOtp(otp: String, verificationId: String?): Boolean =
        Regex("^[0-9]{6}$").matches(otp) && !verificationId.isNullOrBlank()

    fun password(newPassword: String, confirmation: String, memberId: String,
                 mobile: String): RecoveryInputIssue? = when {
        !MemberPasswordPolicy.validate(newPassword, memberId, mobile) -> RecoveryInputIssue.PASSWORD
        newPassword != confirmation -> RecoveryInputIssue.MISMATCH
        else -> null
    }
}

internal fun formattedDob(digits: String): String {
    require(Regex("^[0-9]{8}$").matches(digits))

    return "${digits.substring(0, 2)}/" +
            "${digits.substring(2, 4)}/" +
            digits.substring(4, 8)
}

