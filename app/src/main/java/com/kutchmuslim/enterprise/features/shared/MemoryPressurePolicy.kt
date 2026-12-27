package com.kutchmuslim.enterprise.features.shared

/** Numeric levels mirror ComponentCallbacks2; kept Android-free for host tests. */
internal object MemoryPressurePolicy {
    enum class CacheKind { DECODED_ROWS, BITMAP_KIB }
    enum class Action { KEEP, HALF, CLEAR }

    fun action(level: Int, kind: CacheKind): Action = when (level) {
        20 -> if (kind == CacheKind.DECODED_ROWS) Action.HALF else Action.KEEP // UI_HIDDEN
        10, 40 -> Action.HALF // RUNNING_LOW, BACKGROUND (older Android)
        15, 60, 80 -> Action.CLEAR // RUNNING_CRITICAL, MODERATE, COMPLETE
        else -> Action.KEEP
    }
    fun target(size: Int, action: Action): Int = when (action) {
        Action.KEEP -> size
        Action.HALF -> size / 2
        Action.CLEAR -> 0
    }
}
