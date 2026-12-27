package com.kutchmuslim.enterprise.features.profile

internal enum class CareerReadIssue {
    TIMEOUT, ACCESS_DENIED, SIGN_IN, UNAVAILABLE, READ_FAILED;

    val diagnosticCode: String get() = "CAREER_READ_$name"
    val invalidatesContent: Boolean get() = this == ACCESS_DENIED || this == SIGN_IN
}

internal sealed interface CareerReadEvent {
    data object CacheMiss : CareerReadEvent
    data class Content(val values: Map<String, Any?>) : CareerReadEvent
    data class Failed(val issue: CareerReadIssue) : CareerReadEvent
}

/** A cache miss does not prove that a remote profile is missing. */
internal fun careerSnapshotEvent(
    exists: Boolean, fromCache: Boolean, pendingWrites: Boolean, values: Map<String, Any?>
): CareerReadEvent = when {
    exists -> CareerReadEvent.Content(values)
    fromCache || pendingWrites -> CareerReadEvent.CacheMiss
    else -> CareerReadEvent.Content(emptyMap())
}
