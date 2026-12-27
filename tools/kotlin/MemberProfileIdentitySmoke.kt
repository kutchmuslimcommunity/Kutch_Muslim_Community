// Standalone JDK/Kotlin smoke checks; no Android SDK or JUnit needed.
import com.kutchmuslim.enterprise.features.profile.MemberProfileIdentity

fun main() {
    val cases = listOf(
        Triple("first OTP phone session", MemberProfileIdentity.matches("12345678", "9876543210", "uid", "uid", null, "+919876543210"), true),
        Triple("later Member ID login", MemberProfileIdentity.matches("12345678", "9876543210", "uid", "uid", "12345678@kutchmuslim.com", null), true),
        Triple("mismatched phone", MemberProfileIdentity.matches("12345678", "9876543210", "uid", "uid", null, "+919876543211"), false),
        Triple("different user", MemberProfileIdentity.matches("12345678", "9876543210", "uid", "not-uid", "12345678@kutchmuslim.com", null), false),
        Triple("neither credential", MemberProfileIdentity.matches("12345678", "9876543210", "uid", "uid", null, null), false),
        Triple("malformed member ID", MemberProfileIdentity.matches("123", "9876543210", "uid", "uid", null, "+919876543210"), false),
        Triple("unmatched email", MemberProfileIdentity.matches("12345678", "9876543210", "uid", "uid", "98765432@kutchmuslim.com", null), false),
        Triple("invalid phone", MemberProfileIdentity.matches("12345678", "0000000000", "uid", "uid", null, "+910000000000"), false)
    )
    cases.forEach { (label, actual, expected) ->
        check(actual == expected) { "FAILED: $label, expected=$expected actual=$actual" }
        println("PASS: $label")
    }
    println("PASS: ${cases.size} independent Kotlin identity checks")
}
