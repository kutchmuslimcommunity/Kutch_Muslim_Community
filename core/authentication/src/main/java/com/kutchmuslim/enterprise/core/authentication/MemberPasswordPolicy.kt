package com.kutchmuslim.enterprise.core.authentication

/** Client-side policy; the trusted backend must enforce equivalent checks before activation. */
object MemberPasswordPolicy {
    fun validate(password: String, memberId: String, mobile: String): Boolean {
        if (password.length !in 10..128) return false
        if (password.none { it.isLetter() } || password.none { it.isDigit() }) return false
        if (password.any { it.isISOControl() }) return false
        if (memberId.isNotEmpty() && password.contains(memberId, ignoreCase = true)) return false
        if (mobile.isNotEmpty() && password.contains(mobile, ignoreCase = true)) return false
        // Keep passwords intact; do not trim or silently normalize a user's secret.
        return true
    }
}
