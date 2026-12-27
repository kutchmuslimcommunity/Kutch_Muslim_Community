package com.kutchmuslim.enterprise.features.auth

fun main() {
    fun checkIssue(result: RecoveryInputIssue?, expected: RecoveryInputIssue?) {
        check(result == expected) { "Expected $expected; got $result" }
    }
    checkIssue(RecoveryInputRules.details("10527658", "01011990", "9876543210"), null)
    checkIssue(RecoveryInputRules.details("123", "01011990", "9876543210"), RecoveryInputIssue.MEMBER_ID)
    checkIssue(RecoveryInputRules.details("12345678", "01/01/90", "9876543210"), RecoveryInputIssue.DOB)
    checkIssue(RecoveryInputRules.details("12345678", "01011990", "99"), RecoveryInputIssue.MOBILE)
    check(formattedDob("01011990") == "01/01/1990")
    check(RecoveryInputRules.canVerifyManualOtp("123456", "session"))
    check(!RecoveryInputRules.canVerifyManualOtp("12345", "session"))
    check(!RecoveryInputRules.canVerifyManualOtp("123456", null))
    checkIssue(RecoveryInputRules.password("GoodPassword4321", "GoodPassword4321", "12345678", "9876543210"), null)
    checkIssue(RecoveryInputRules.password("bad", "bad", "12345678", "9876543210"), RecoveryInputIssue.PASSWORD)
    checkIssue(RecoveryInputRules.password("GoodPassword4321", "Different4321", "12345678", "9876543210"), RecoveryInputIssue.MISMATCH)
    checkIssue(RecoveryInputRules.password("GoodPassword12345678", "GoodPassword12345678", "12345678", "9876543210"), RecoveryInputIssue.PASSWORD)
    println("RecoveryInputRules: 12 smoke assertions passed")
}
