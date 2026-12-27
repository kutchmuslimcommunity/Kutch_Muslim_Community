package com.kutchmuslim.enterprise.features.profile

/**
 * Validates the visible Profile owner during the transition from first-phone-OTP
 * sign-in to ordinary Member-ID/password sign-in. The backend and Firestore rules
 * remain the authority for access; this client check is defense in depth only.
 *
 * A freshly linked Firebase phone user may temporarily have no cached email.
 * In that case, the verified Firebase phone number may establish the same
 * Member ID's profile identity without forcing a second login or another OTP.
 */
internal object MemberProfileIdentity {
    private val memberIdPattern = Regex("^[0-9]{8}$")
    private val mobilePattern = Regex("^[6-9][0-9]{9}$")

    fun matches(
        profileMemberId: String?,
        profileMobile: String?,
        expectedUid: String,
        signedInUid: String?,
        signedInEmail: String?,
        signedInPhoneNumber: String?
    ): Boolean {
        if (expectedUid.isBlank() || signedInUid != expectedUid) return false
        val memberId = profileMemberId.orEmpty()
        if (!memberIdPattern.matches(memberId)) return false

        // A shared phone cannot override a conflicting Member ID email.
        if (!signedInEmail.isNullOrBlank()) {
            return signedInEmail.equals(
                "$memberId@kutchmuslim.com", ignoreCase = true
            )
        }
        val mobile = profileMobile.orEmpty()
        val phoneMatches = mobilePattern.matches(mobile) &&
            signedInPhoneNumber == "+91$mobile"
        return phoneMatches
    }
}
