package com.kutchmuslim.enterprise.features.profile

/** Immutable UI-only overlay. The authoritative profile and revision remain untouched. */
internal data class QuickPreferenceQueue(
    val pending: Map<String, String> = emptyMap(),
    val active: Request? = null,
    val acknowledged: Boolean = false
) {
    data class Request(val key: String, val value: String, val revision: Long?)

    fun enqueue(key: String, value: String, saved: String): QuickPreferenceQueue {
        if (key in pending || value == saved ||
            QuickPreferenceSaveContract.payload(key, value, null) == null) return this
        return copy(pending = pending + (key to value))
    }

    fun start(revision: Long?): QuickPreferenceQueue {
        if (active != null) return this
        val first = pending.entries.firstOrNull() ?: return this
        return copy(active = Request(first.key, first.value, revision), acknowledged = false)
    }

    fun acknowledge(request: Request): QuickPreferenceQueue =
        if (active === request) copy(acknowledged = true) else this

    fun reconcile(saved: (String) -> String, fromCache: Boolean): QuickPreferenceQueue {
        val request = active ?: return this
        if (!acknowledged || fromCache || saved(request.key) != request.value) return this
        return copy(pending = pending - request.key, active = null, acknowledged = false)
    }

    fun value(key: String, saved: String): String = pending[key] ?: saved
}
