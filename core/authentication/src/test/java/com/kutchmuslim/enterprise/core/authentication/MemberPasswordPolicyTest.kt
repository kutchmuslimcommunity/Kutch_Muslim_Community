package com.kutchmuslim.enterprise.core.authentication

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MemberPasswordPolicyTest {
    private val id = "12345678"
    private val mobile = "9876543210"

    @Test fun acceptsUniqueMixedPasswords() {
        assertTrue(MemberPasswordPolicy.validate("Strong2026!Security", id, mobile))
        assertTrue(MemberPasswordPolicy.validate("MySecurePass123", id, mobile))
    }

    @Test fun rejectsPredictableOrWeakPasswords() {
        for (password in listOf(
            mobile, id, "1234567890", "abcdefghij", "Short1",
            "my12345678Pass", "pin9876543210AB", "a".repeat(129) + "9"
        )) {
            assertFalse("Should reject unsafe password", MemberPasswordPolicy.validate(password, id, mobile))
        }
    }
}
