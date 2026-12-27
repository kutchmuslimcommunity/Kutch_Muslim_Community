package com.kutchmuslim.enterprise.app.navigation

/** Session-only numeric geometry. No member data or authorization state. */
internal data class HomeAnchor(val index: Int, val offsetPx: Int)
internal data class HomeScrollBookmark(val index: Int, val offsetPx: Int, val anchor: HomeAnchor?) {
    val restoreIndex: Int get() = anchor?.index ?: index
    val restoreOffset: Int get() = anchor?.let { -it.offsetPx } ?: offsetPx
}

/** At most a short, one-return correction window. User input always wins. */
internal class HomeScrollRestore(val bookmark: HomeScrollBookmark, private val startedMs: Long) {
    private var cancelled = false
    fun cancel() { cancelled = true }
    fun canAdjust(nowMs: Long, scrolling: Boolean): Boolean {
        if (scrolling) cancel()
        return !cancelled && nowMs >= startedMs && nowMs - startedMs <= 900L
    }
}

internal class HomeReturnBookmark {
    private var saved: HomeScrollBookmark? = null
    fun depart(bookmark: HomeScrollBookmark) { saved = bookmark }
    fun consume(nowMs: Long): HomeScrollRestore? {
        val bookmark = saved ?: return null
        saved = null
        return HomeScrollRestore(bookmark, nowMs)
    }
}
