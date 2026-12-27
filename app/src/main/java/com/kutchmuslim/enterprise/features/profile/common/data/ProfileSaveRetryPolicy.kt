package com.kutchmuslim.enterprise.features.profile

/** Bounded transient retries; conflicts and invalid changes require the user's decision. */
internal object ProfileSaveRetryPolicy {
    private val transient = setOf("UNAVAILABLE", "DEADLINE_EXCEEDED", "RESOURCE_EXHAUSTED", "INTERNAL", "UNKNOWN", "CANCELLED")
    fun shouldRetry(code: String, attempt: Int): Boolean = attempt in 0..6 && code in transient
}
