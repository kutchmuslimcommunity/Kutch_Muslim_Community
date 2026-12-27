package com.kutchmuslim.enterprise.app.startup

/** Last successful server authorization for local reads only. Timestamps are evidence,
 * not expiry deadlines. Never a Firebase credential or permission for server writes. */
internal data class OfflineHomeLease(val account: String, val wallMs: Long, val elapsedMs: Long, val boot: Int) {
    fun permits(accountNow: String): Boolean =
        account.isNotBlank() && account == accountNow && wallMs > 0 && elapsedMs >= 0

    companion object {
        /** A missing/malformed snapshot is never treated as authorized content. */
        fun permitsSnapshot(authorized: Boolean, savedAt: Long): Boolean = authorized && savedAt > 0
    }
}
