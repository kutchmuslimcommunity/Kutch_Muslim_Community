package com.kutchmuslim.enterprise.features.shared

import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.semantics.testTagsAsResourceId

/** Fixed testing identifiers, never derived from personal data. */
@OptIn(ExperimentalComposeUiApi::class)
internal fun Modifier.directoryBenchmarkTag(tag: String?): Modifier =
    if (tag == null) this else semantics {
        testTagsAsResourceId = true
        testTag = tag
    }

/** State committed by Compose; not a pixel-render latency measurement. */
@Composable
internal fun ObserveDirectorySearch(feature: String, open: Boolean, query: String,
    rows: Int, matches: Int, gu: Boolean, ageBand: String = "", otherFiltersActive: Boolean = false) {
    LaunchedEffect(feature, open, query, rows, matches, gu, ageBand, otherFiltersActive) {
        if (open) {
            val queryState = when (query) {
                "" -> "empty"
                "KMCV551Probe" -> "probe_en"
                else -> "other"
            }
            val ageState = when (ageBand) { "" -> "none"; "18–25" -> "first"; else -> "other" }
            Log.i("KMCListPerf", "feature=$feature search_state query=$queryState rows=$rows matches=$matches lang=${if (gu) "gu" else "en"} age=$ageState other_filters=$otherFiltersActive")
        }
    }
}
