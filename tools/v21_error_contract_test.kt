package com.kutchmuslim.enterprise.features.shared

/** Run with: kotlinc app/src/main/java/com/kutchmuslim/enterprise/features/shared/KmcErrorPresentation.kt tools/v21_error_contract_test.kt -include-runtime -d v21-tests.jar && java -jar v21-tests.jar */
fun main() {
    val expected = listOf(
        "ERROR_TOO_MANY_REQUESTS", "ERROR_QUOTA_EXCEEDED", "ERROR_NETWORK_REQUEST_FAILED",
        "ERROR_APP_NOT_AUTHORIZED", "ERROR_MISSING_CLIENT_IDENTIFIER", "ERROR_INVALID_PHONE_NUMBER",
        "ERROR_INVALID_VERIFICATION_CODE", "ERROR_SESSION_EXPIRED", "FUNCTION_PERMISSION_DENIED",
        "FUNCTION_FAILED_PRECONDITION", "FUNCTION_NOT_FOUND", "FUNCTION_RESOURCE_EXHAUSTED",
        "INPUT_INVALID_OTP", "SIGNED_IN_SESSION", "PHONE_MISMATCH", "STATE_NOT_CONFIRMED"
    )
    expected.forEach { code ->
        val issue = kmcErrorNotice("OTP_SEND", code, "OTP_SEND")
        check(issue.code == code)
        check(issue.text("en") != issue.text("gu"))
        check(issue.gujarati.any { it in '\u0A80'..'\u0AFF' })
        check(issue.text("en").contains(code))
        check(issue.text("gu").contains(code))
    }
    check(kmcErrorNotice("OTP_SEND", "ERROR_TOO_MANY_REQUESTS").english.contains("blocked"))
    check(kmcErrorNotice("FAMILY_LOOKUP", "FUNCTION_FAILED_PRECONDITION").english.contains("Family lookup"))
    check(kmcErrorNotice("OTP_SEND", "invalid:bad").code == "UNKNOWN")
    println("PASS ${expected.size + 3} English/Gujarati diagnostic contract checks")
}
