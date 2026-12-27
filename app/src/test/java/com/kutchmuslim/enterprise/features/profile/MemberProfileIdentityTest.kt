package com.kutchmuslim.enterprise.features.profile

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MemberProfileIdentityTest {
    private val uid = "firebase-uid-123"
    private val memberId = "12345678"
    private val mobile = "9876543210"

    private fun valid(email: String? = null, phone: String? = null) =
        MemberProfileIdentity.matches(memberId, mobile, uid, uid, email, phone)

    @Test fun `newly activated phone session can view own profile before email refresh`() {
        assertTrue(valid(phone = "+919876543210"))
    }

    @Test fun `later password session matches synthetic member email`() {
        assertTrue(valid(email = "12345678@kutchmuslim.com"))
    }

    @Test fun `phone mismatch is not accepted`() {
        assertFalse(valid(phone = "+919876543211"))
    }

    @Test fun `unrelated email is not accepted`() {
        assertFalse(valid(email = "12345679@kutchmuslim.com"))
    }

    @Test fun `other UID cannot reuse phone or email`() {
        assertFalse(MemberProfileIdentity.matches(memberId, mobile, uid, "other-uid",
            "12345678@kutchmuslim.com", "+919876543210"))
    }

    @Test fun `unverified identity is rejected`() {
        assertFalse(valid())
    }

    @Test fun `invalid member ID is rejected`() {
        assertFalse(MemberProfileIdentity.matches("invalid", mobile, uid, uid,
            "invalid@kutchmuslim.com", "+919876543210"))
    }

    @Test fun `invalid mobile alone is rejected`() {
        assertFalse(MemberProfileIdentity.matches(memberId, "0000000000", uid, uid,
            null, "+910000000000"))
    }
    @Test fun `shared mobile cannot override another member email`() {
        assertFalse(valid(email = "12345679@kutchmuslim.com", phone = "+919876543210"))
    }

    @Test fun `wrong email domain cannot override matching phone`() {
        assertFalse(valid(email = "12345678@example.com", phone = "+919876543210"))
    }

    @Test fun `matching email remains valid if mobile differs`() {
        assertTrue(valid(email = "12345678@kutchmuslim.com", phone = "+919876543211"))
    }

    @Test fun `blank email retains first activation fallback`() {
        assertTrue(valid(email = "", phone = "+919876543210"))
    }

    @Test fun `leading zero member ID remains distinct`() {
        assertTrue(MemberProfileIdentity.matches("01234567", mobile, uid, uid,
            "01234567@kutchmuslim.com", null))
    }
}
