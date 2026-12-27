package com.kutchmuslim.enterprise.features.safety

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import com.kutchmuslim.enterprise.features.shared.*

/** Member details: Timeline, Places, Analytics and Geofence (view-only). */
@Composable
internal fun SafetyMemberDetailsUi(
    gu: Boolean, memberId: String, mode: String,
    journey: SafetyLocationRepository.Journey?, loading: Boolean,
    onRefresh: () -> Unit, onMore: () -> Unit, onClose: () -> Unit
) {
    val localizedMode = when (mode) {
        "Child" -> bilingual(gu,"Child","બાળક")
        "Elderly" -> bilingual(gu,"Elderly","વડીલ")
        "Emergency" -> bilingual(gu,"Emergency","કટોકટી")
        else -> bilingual(gu,"Standard","સામાન્ય")
    }
    var tab by remember(memberId) { mutableIntStateOf(0) }
    var playTo by remember(memberId) { mutableFloatStateOf(0f) }
    val histories = journey?.history.orEmpty().sortedBy { it.point.atMs }
    LaunchedEffect(histories.size) { playTo = (histories.size - 1).coerceAtLeast(0).toFloat() }
    val route = histories.take(playTo.toInt().coerceAtLeast(0) + 1).map { it.point }
    val visits = histories.flatMap { it.events }.filter { it.kind == "departure" }
    val fmt = remember { SimpleDateFormat("dd MMM yyyy, HH:mm:ss", Locale.Builder().setLocale(Locale.getDefault()).setUnicodeLocaleKeyword("nu", "latn").build()) }
    Dialog(onDismissRequest = onClose) {
        Surface(shape = MaterialTheme.shapes.large, modifier = Modifier.fillMaxWidth().fillMaxHeight(.9f)) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()) {
                    Text("${bilingual(gu, "Member", "સભ્ય")} $memberId · $localizedMode",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.weight(1f))
                    TextButton(onClick = onClose) { Text(bilingual(gu, "Close", "બંધ")) }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(7.dp),
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
                    listOf(bilingual(gu,"Timeline","સમયરેખા"),
                        bilingual(gu,"Places","સ્થળો"),
                        bilingual(gu,"Analytics","વિશ્લેષણ"),
                        bilingual(gu,"Geofence","સુરક્ષા સીમા")).forEachIndexed { index, name ->
                        FilterChip(selected = tab == index, onClick = { tab = index },
                            label = { Text(name, style = MaterialTheme.typography.labelSmall) })
                    }
                }
                if (loading) LinearProgressIndicator(Modifier.fillMaxWidth())
                if (journey == null || !journey.available) {
                    Text(bilingual(gu,
                        "No currently approved and actively shared journey. Older private journeys are not accessible.",
                        "હાલમાં મંજૂર અને ચાલુ શેર કરેલી મુસાફરી ઉપલબ્ધ નથી. અગાઉની ખાનગી મુસાફરી જોઈ શકાતી નથી."))
                } else {
                    Column(Modifier.weight(1f).verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        when (tab) {
                            0 -> {
                                if (histories.isNotEmpty()) {
                                    SafetyFamilyMapUi(gu, listOf(FamilyMapMarker(memberId,
                                        memberId, route.lastOrNull() ?: histories.last().point)),
                                        route = route, modifier = Modifier.fillMaxWidth().height(260.dp))
                                    if (histories.size >= 2) {
                                        Text(bilingual(gu,"Route playback","માર્ગ ફરી જુઓ"))
                                        Slider(value = playTo, onValueChange = { playTo = it },
                                            valueRange = 0f..(histories.size - 1).toFloat())
                                    }
                                }
                                histories.asReversed().forEach { h ->
                                    Text(fmt.format(Date(h.point.atMs)))
                                    Text("${h.point.latitude}, ${h.point.longitude} · ±${h.point.accuracyMeters.toInt()}m")
                                    h.events.forEach { e ->
                                        Text("${if (e.kind == "arrival") bilingual(gu,"Arrival","આગમન")
                                        else bilingual(gu,"Departure","પ્રસ્થાન")} · ${e.place}" +
                                            (e.durationMs?.let { " · ${it / 60000} min" } ?: ""))
                                    }
                                    HorizontalDivider()
                                }
                                if (journey.more) OutlinedButton(onClick = onMore) {
                                    Text(bilingual(gu,"Load older route","જૂનો માર્ગ લોડ કરો"))
                                }
                            }
                            1 -> {
                                Text(bilingual(gu,"Places visited and stay durations","મુલાકાત લીધેલ સ્થળો અને સમય"))
                                if (visits.isEmpty()) Text(bilingual(gu,"No completed visits yet","પૂર્ણ થયેલી મુલાકાત નથી"))
                                visits.forEach { e -> Text("${e.place} · ${e.durationMs?.div(60000) ?: 0} min") }
                            }
                            2 -> {
                                val km = journey.distanceMeters?.div(1000.0)
                                Text(bilingual(gu,"Travel distance","મુસાફરીનું અંતર") + ": " +
                                    (if (km == null) "—" else "%.2f km".format(Locale.US,km)))
                                Text(bilingual(gu,"Maximum estimated speed","અંદાજિત મહત્તમ ગતિ") +
                                    ": ${journey.maxSpeedKmh?.toInt() ?: "—"} km/h")
                                Text(bilingual(gu,"Moving / stopped","ચાલવું / રોકાવું") +
                                    ": ${journey.movingMs?.div(60000) ?: "—"} / ${journey.stationaryMs?.div(60000) ?: "—"} min")
                                val avg = if ((journey.movingMs ?: 0L) > 0)
                                    ((journey.distanceMeters ?: 0.0) / (journey.movingMs!! / 3600000.0) / 1000.0)
                                    else null
                                Text(bilingual(gu,"Average moving speed","ચાલતી સરેરાશ ગતિ") +
                                    ": ${avg?.toInt() ?: "—"} km/h")
                                Text(bilingual(gu,
                                    "Walking, running, cycling and vehicle type cannot be determined reliably from GPS speed alone; bus and train classification require additional verified sensors or user input.",
                                    "માત્ર GPS ગતિથી ચાલવું, દોડવું, સાઇકલ કે વાહન ચોક્કસ જાણી શકાતું નથી; બસ અને ટ્રેન માટે વધુ ચકાસણી જરૂરી છે."),
                                    color = KmcMuted)
                            }
                            3 -> {
                                Text(bilingual(gu,"Geofence entry and exit history","સુરક્ષા સીમામાં આગમન અને પ્રસ્થાન"))
                                val events = histories.flatMap { it.events }.filter {
                                    it.place != "Auto-detected stop" }
                                if (events.isEmpty()) Text(bilingual(gu,"No boundary events recorded","કોઈ સીમા નોંધ નથી"))
                                events.forEach { e -> Text("${e.place}: ${e.kind}" +
                                    (e.durationMs?.let { " · ${it/60000} min" } ?: "")) }
                                Text(bilingual(gu,
                                    "Editing another member's safe zones requires their separate authorization.",
                                    "બીજા સભ્યની સુરક્ષા સીમા બદલવા માટે અલગ મંજૂરી જરૂરી છે."), color = KmcMuted)
                            }
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(onClick = onRefresh, enabled = !loading) {
                        Text(bilingual(gu,"Refresh","ફરી લોડ"))
                    }
                    TextButton(onClick = onClose) { Text(bilingual(gu,"Done","પૂર્ણ")) }
                }
            }
        }
    }
}
