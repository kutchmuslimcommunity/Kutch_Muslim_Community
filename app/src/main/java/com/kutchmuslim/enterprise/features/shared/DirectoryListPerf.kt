package com.kutchmuslim.enterprise.features.shared

import android.os.SystemClock
import android.util.Log
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.collect

/** Aggregate timings only; never log query text, member identifiers or record content. */
internal inline fun <T> measureDirectoryFilter(feature: String, rows: Int, block: () -> List<T>): List<T> {
    val started = SystemClock.elapsedRealtimeNanos()
    val result = block()
    Log.i("KMCListPerf", "feature=$feature filter rows=$rows matches=${result.size} elapsed_us=${(SystemClock.elapsedRealtimeNanos() - started) / 1000}")
    return result
}

/** Observe settled positions, not each animation frame. No extra list/network work. */
@Composable
internal fun ObserveDirectoryScroll(feature: String, state: LazyListState) {
    LaunchedEffect(feature, state) {
        snapshotFlow {
            if (state.isScrollInProgress || state.layoutInfo.totalItemsCount == 0) null
            else Triple(state.firstVisibleItemIndex, state.firstVisibleItemScrollOffset, state.layoutInfo.totalItemsCount)
        }.collect { sample ->
            if (sample != null) Log.i("KMCListPerf", "feature=$feature settled index=${sample.first} offset=${sample.second} items=${sample.third}")
        }
    }
}
