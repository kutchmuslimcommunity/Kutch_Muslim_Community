package com.kutchmuslim.enterprise.app.navigation

import androidx.compose.foundation.lazy.LazyListState

/** Prefer stable, visible feature geometry over a variable-height news/statistics item. */
internal fun LazyListState.captureHomeBookmark(): HomeScrollBookmark {
    val layout = layoutInfo
    val item = layout.visibleItemsInfo.firstOrNull {
        val key = it.key as? String
        (key == "feature-heading" || key?.startsWith("features-") == true) &&
            it.offset < layout.viewportEndOffset && it.offset + it.size > layout.viewportStartOffset
    }
    return HomeScrollBookmark(firstVisibleItemIndex, firstVisibleItemScrollOffset,
        item?.let { HomeAnchor(it.index, it.offset) })
}

internal fun LazyListState.offsetFor(anchor: HomeAnchor): Int? =
    layoutInfo.let { layout ->
        layout.visibleItemsInfo.firstOrNull {
            it.index == anchor.index && it.offset < layout.viewportEndOffset &&
                it.offset + it.size > layout.viewportStartOffset
        }?.offset
    }

internal fun LazyListState.matches(bookmark: HomeScrollBookmark): Boolean =
    bookmark.anchor?.let { offsetFor(it) == it.offsetPx }
        ?: (firstVisibleItemIndex == bookmark.index && firstVisibleItemScrollOffset == bookmark.offsetPx)
