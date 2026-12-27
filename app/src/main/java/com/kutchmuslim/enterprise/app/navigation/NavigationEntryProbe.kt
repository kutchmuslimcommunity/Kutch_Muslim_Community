package com.kutchmuslim.enterprise.app.navigation

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.withFrameNanos
import androidx.navigation3.runtime.NavKey
import com.kutchmuslim.enterprise.core.navigation.KmcRoutes

internal fun navigationLabel(route: NavKey?): String? = when (route) {
    KmcRoutes.Home -> "home"
    KmcRoutes.SpecializedDirectory("matrimonial") -> "matrimonial"
    KmcRoutes.MemberFeature("jobs") -> "jobs"
    KmcRoutes.MemberFeature("emergency") -> "emergency"
    KmcRoutes.MemberFeature("masjid") -> "institutions"
    else -> null
}

/** Measures entry composition plus next frame scheduling, not completed display or data loading. */
@Composable
internal fun NavigationEntryProbe(
    route: NavKey,
    top: NavKey?,
    timer: NavigationVisitTimer,
    home: LazyListState
) {
    val label = navigationLabel(route) ?: return
    LaunchedEffect(route, top == route, timer) {
        if (top != route) return@LaunchedEffect
        withFrameNanos { }
        timer.commit(label,
            if (label == "home") home.firstVisibleItemIndex else null,
            if (label == "home") home.firstVisibleItemScrollOffset else null)
    }
}
