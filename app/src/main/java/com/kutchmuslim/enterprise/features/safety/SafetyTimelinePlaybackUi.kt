package com.kutchmuslim.enterprise.features.safety

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.kutchmuslim.enterprise.features.shared.*
import kotlinx.coroutines.delay

/** Owner-only historical preview of already fetched points; no new location access. */
@Composable
internal fun SafetyTimelinePlaybackUi(
    gu: Boolean, accountKey: String, day: String,
    history: List<SafetyLocationRepository.History>
) {
    val ordered = remember(history) { history.sortedBy { it.point.atMs } }
    var stepSize by remember(accountKey,day) { mutableIntStateOf(1) }
    var index by remember(accountKey,day) { mutableIntStateOf(0) }
    var playing by remember(accountKey,day) { mutableStateOf(false) }
    val currentIndex=index.coerceIn(0,(ordered.size-1).coerceAtLeast(0))
    LaunchedEffect(playing,day,ordered.size) {
        while (playing && ordered.size>=2) {
            delay(650L)
            if (index>=ordered.lastIndex) { playing=false; break }
            index=(index+stepSize).coerceAtMost(ordered.lastIndex)
        }
    }
    if (ordered.size<2) return
    val current=ordered[currentIndex]
    // Render a bounded polyline to keep a full historical day responsive on
    // budget devices; all fetched points remain individually navigable.
    val sketch=remember(ordered,currentIndex) {
        val prefix=ordered.take(currentIndex+1)
        val stride=(prefix.size / 240).coerceAtLeast(1)
        val sampled=prefix.indices.step(stride).map { prefix[it].point }
        if (sampled.lastOrNull()!=prefix.last().point) sampled+prefix.last().point else sampled
    }
    Panel {
        Heading(bilingual(gu,"Historical map playback","જૂના માર્ગની નકશા પર સમીક્ષા"))
        Text(bilingual(gu,
            "Replay recorded GPS points (not a reconstructed road route). Gaps may occur while offline.",
            "નોંધાયેલા GPS સ્થાનોની સમીક્ષા (રસ્તાનો સાચો માર્ગ નહીં). ઑફલાઇન સમયની નોંધોમાં અંતર હોઈ શકે."),
            color=KmcMuted)
        SafetyFamilyMapUi(gu,
            markers=listOf(FamilyMapMarker("history_cursor",bilingual(gu,"Selected point","પસંદ કરેલું સ્થાન"),current.point)),
            route=sketch,
            modifier=Modifier.fillMaxWidth().height(260.dp))
        Text("${currentIndex+1} / ${ordered.size} · ${safetyTime(current.point.atMs)}")
        Row(horizontalArrangement=Arrangement.spacedBy(6.dp)) {
            listOf(1,5,20).forEach { speed ->
                FilterChip(selected=stepSize==speed,onClick={stepSize=speed},
                    label={Text("${speed}×")})
            }
        }
        Row(horizontalArrangement=Arrangement.spacedBy(6.dp)) {
            OutlinedButton(onClick={playing=false;index=(index-1).coerceAtLeast(0)},
                enabled=currentIndex>0) { Text(bilingual(gu,"Previous","પહેલાં")) }
            Button(onClick={
                if (playing) playing=false else {if(index>=ordered.lastIndex) index=0;playing=true}
            }) { Text(if (playing) bilingual(gu,"Pause","થોભો") else bilingual(gu,"Play","ચલાવો")) }
            OutlinedButton(onClick={playing=false;index=(index+1).coerceAtMost(ordered.lastIndex)},
                enabled=currentIndex<ordered.lastIndex) { Text(bilingual(gu,"Next","આગળ")) }
        }
    }
}
