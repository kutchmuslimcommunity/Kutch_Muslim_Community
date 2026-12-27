package com.kutchmuslim.enterprise.app.navigation

/** UI-thread-only, bounded, non-identifying instrumentation. No data or auth cache. */
internal class NavigationVisitTimer(
    private val now: () -> Long,
    private val log: (String) -> Unit
) {
    private data class Pending(val label: String, val started: Long)
    private var pending: Pending? = null
    private val allowed = setOf("home", "jobs", "matrimonial", "emergency", "institutions")

    fun request(label: String?, index: Int?, offset: Int?) {
        pending = null
        if (label == null || label !in allowed) return
        pending = Pending(label, now())
        log("route=$label stage=request home_index=${index ?: -1} home_offset=${offset ?: -1}")
    }

    fun commit(label: String?, index: Int?, offset: Int?) {
        val target = pending ?: return
        if (target.label != label) return
        pending = null
        log("route=${target.label} stage=commit elapsed_ms=${(now() - target.started).coerceAtLeast(0)} home_index=${index ?: -1} home_offset=${offset ?: -1}")
    }
}
