package com.kutchmuslim.enterprise.features.safety

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.kutchmuslim.enterprise.features.shared.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Display-only location controls. All permissions, Firebase calls, maps and GPS live outside. */
@Composable
internal fun SafetyLocationControls(
    gu: Boolean,
    data: SafetyLocationRepository.Mine?,
    loading: Boolean,
    busy: Boolean,
    notice: String,
    watcherCount: Int,
    accountKey: String,
    onStart: (Int, String, Int?) -> Unit,
    onStop: () -> Unit,
    onResume: () -> Unit,
    onExpectedRoute: (List<SafetyLocationRepository.Position>?, Int) -> Unit,
    onRefresh: () -> Unit,
    onMap: (SafetyLocationRepository.Position) -> Unit,
    onAddPlace: (String, String, SafetyLocationRepository.Position, Int) -> Unit,
    onUpdatePlace: (SafetyLocationRepository.Place, String, String, SafetyLocationRepository.Position, Int) -> Unit,
    viewedPositions: List<SafetyLocationRepository.Position>,
    onDeletePlace: (SafetyLocationRepository.Place) -> Unit,
    onClear: () -> Unit,
    onMoreHistory: () -> Unit,
    backgroundEnabled: Boolean,
    geofenceMonitoring: Boolean,
    onBackgroundEnabled: (Boolean) -> Unit,
    onGeofenceMonitoring: (Boolean) -> Unit,
) {
    val session = data?.session
    var minutes by remember(accountKey) { mutableIntStateOf(30) }
    var precision by remember(accountKey) { mutableStateOf("approximate") }
    var speedLimit by remember(accountKey) { mutableIntStateOf(0) }
    Panel {
        Heading(bilingual(gu, "Live location sharing", "લાઇવ સ્થાન શેરિંગ"))
        Text(bilingual(gu,
            "You decide when sharing starts and ends. Only people whose requests you accepted can see a recent location. A persistent notification provides Stop sharing. Nothing starts automatically.",
            "શેરિંગ ક્યારે શરૂ અને બંધ કરવું તે તમે નક્કી કરો. તમે મંજૂરી આપેલી વ્યક્તિ જ તાજેતરનું સ્થાન જોઈ શકે છે. ચાલુ હોય ત્યારે બંધ કરવાની સૂચના દેખાય છે. આપમેળે કંઈ શરૂ થતું નથી."),
            color = KmcMuted)
        Text(bilingual(gu, "People I approved to track me", "મને ટ્રેક કરવાની મંજૂરી આપેલા સભ્યો") +
            ": $watcherCount", color = KmcInk)
        if (session?.active == true) {
            Text(bilingual(gu, "Sharing ON until ", "શેરિંગ ચાલુ છે, સમય ") +
                safetyTime(session.expiresAtMs))
            Text(bilingual(gu, "Precision", "ચોકસાઈ") + ": " +
                if (session.precision == "precise") bilingual(gu, "Precise", "ચોક્કસ")
                else bilingual(gu, "Approximate", "અંદાજિત"))
            if (session.precision == "precise") {
                Text(bilingual(gu, "Trip distance", "મુસાફરીનું અંતર") + ": " +
                    "%.2f km".format(Locale.US, session.distanceMeters / 1000.0))
                Text(bilingual(gu, "Moving / stopped", "ચાલવાનો / રોકાવાનો સમય") + ": " +
                    "${session.movingMs / 60000} / ${session.stationaryMs / 60000} min")
                Text(bilingual(gu, "Current / maximum estimated speed", "અંદાજિત હાલની / મહત્તમ ગતિ") +
                    ": ${session.currentSpeedKmh?.toInt()?.toString() ?: "—"} / ${session.maxSpeedKmh.toInt()} km/h")
                if (session.speedLimitKmh != null) Text(bilingual(gu,
                    "Speed alert threshold (not a legal limit)", "ગતિ ચેતવણીની મર્યાદા (કાયદાકીય નહીં)") +
                    ": ${session.speedLimitKmh} km/h")
            }
            session.last?.let { point ->
                Text(bilingual(gu, "Last GPS update", "છેલ્લું GPS અપડેટ") + ": " +
                    safetyTime(point.atMs))
                Text("${point.latitude}, ${point.longitude} · ±${point.accuracyMeters.toInt()}m")
                OutlinedButton(onClick = { onMap(point) }, enabled = !busy) {
                    Text(bilingual(gu, "Open my location on map", "નકશામાં મારું સ્થાન જુઓ"))
                }
            } ?: Text(bilingual(gu, "Waiting for GPS fix — nothing visible to watchers yet.",
                "GPS સ્થાન મળવાની રાહ છે — અન્યને હજી સ્થાન દેખાતું નથી."), color = KmcMuted)
            OutlinedButton(onClick = onResume, enabled = !busy,
                modifier = Modifier.fillMaxWidth()) {
                Text(bilingual(gu,"Resume visible GPS service (if interrupted)",
                    "GPS સેવા અટકી હોય તો ફરી શરૂ કરો"))
            }
            Button(onClick = onStop, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                Text(bilingual(gu, "Stop sharing now", "હમણાં સ્થાન શેરિંગ બંધ કરો"))
            }
        } else {
            Text(bilingual(gu, "Sharing is OFF", "સ્થાન શેરિંગ બંધ છે"))
            if (session?.precision == "precise" && session.distanceMeters > 0) {
                Heading(bilingual(gu, "Last trip summary", "છેલ્લી મુસાફરીનો સાર"))
                Text("%.2f km · max %d km/h".format(Locale.US,
                    session.distanceMeters / 1000.0, session.maxSpeedKmh.toInt()))
                Text(bilingual(gu, "Moving / stopped", "ચાલવાનો / રોકાવાનો સમય") +
                    ": ${session.movingMs / 60000} / ${session.stationaryMs / 60000} min")
            }
            Text(bilingual(gu, "Duration", "સમયગાળો"))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                listOf(15, 30, 60, 120).forEach { value ->
                    FilterChip(selected = minutes == value, onClick = { minutes = value },
                        enabled = !busy, label = { Text("${value}m") })
                }
            }
            Text(bilingual(gu, "Share location as", "સ્થાનની ચોકસાઈ પસંદ કરો"))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = precision == "approximate", onClick = { precision = "approximate" },
                    enabled = !busy, label = { Text(bilingual(gu, "Approximate", "અંદાજિત")) })
                FilterChip(selected = precision == "precise", onClick = { precision = "precise" },
                    enabled = !busy, label = { Text(bilingual(gu, "Precise", "ચોક્કસ")) })
            }
            if (precision == "precise") {
                Text(bilingual(gu, "Optional personal speed warning (km/h)",
                    "વ્યક્તિગત ગતિ ચેતવણી (કિમી/કલાક)"))
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
                    listOf(0, 40, 60, 80, 100, 120).forEach { threshold ->
                        FilterChip(selected = speedLimit == threshold,
                            onClick = { speedLimit = threshold }, enabled = !busy,
                            label = { Text(if (threshold == 0) bilingual(gu, "Off", "બંધ")
                                else threshold.toString()) })
                    }
                }
                Text(bilingual(gu,
                    "Alerts are estimates; GPS noise can affect speed. Never rely on them for driving decisions.",
                    "ગતિ અંદાજિત છે; GPS ભૂલો અસર કરી શકે છે. વાહન ચલાવતી વખતે તેના પર આધાર ન રાખો."),
                    color = KmcMuted)
            }
            if (watcherCount == 0) Text(bilingual(gu,
                "First accept at least one request in People tracking me.",
                "પહેલા ‘મને ટ્રેક કરે’માંથી ઓછામાં ઓછી એક વિનંતી મંજૂર કરો."), color = KmcMuted)
            Button(onClick = { onStart(minutes, precision,
                if (precision == "precise") speedLimit.takeIf { it > 0 } else null) }, enabled = !busy && !loading && watcherCount > 0,
                modifier = Modifier.fillMaxWidth()) {
                Text(bilingual(gu, "Start visible sharing", "દૃશ્યમાન સ્થાન શેરિંગ શરૂ કરો"))
            }
        }
        OutlinedButton(onClick = onRefresh, enabled = !busy && !loading,
            modifier = Modifier.fillMaxWidth()) {
            Text(bilingual(gu, "Refresh location status", "સ્થાનની સ્થિતિ ફરી તપાસો"))
        }
        if (loading) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        if (notice.isNotBlank()) Text(notice, color = KmcInk)
        Text(bilingual(gu,
            "Location updates are approximate and may pause with poor signal, battery limits or no internet. They are not a guaranteed live feed or emergency rescue service.",
            "ઓછા સિગ્નલ, બેટરી મર્યાદા કે ઇન્ટરનેટ ન હોય તો સ્થાન અપડેટ અટકી શકે છે. આ ખાતરીપૂર્વક લાઇવ ફીડ કે કટોકટી બચાવ સેવા નથી."), color = KmcMuted)
    }
    Panel {
        Heading(bilingual(gu,"Tracking Settings","ટ્રેકિંગ ગોઠવણો"))
        Row(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.weight(1f)) {
                Text(bilingual(gu,"Background Tracking","પૃષ્ઠભૂમિમાં ટ્રેકિંગ"))
                Text(bilingual(gu,
                    "Keep sharing during the chosen timed session when the app is not on screen.",
                    "પસંદ કરેલા સમય સુધી એપ સ્ક્રીન પર ન હોય ત્યારે પણ શેરિંગ ચાલુ રાખો."), color = KmcMuted)
            }
            Switch(checked = backgroundEnabled, onCheckedChange = onBackgroundEnabled)
        }
        Row(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.weight(1f)) {
                Text(bilingual(gu,"Geofence Monitoring","સુરક્ષા સીમાની દેખરેખ"))
                Text(bilingual(gu,
                    "Enable Android geofence transitions only after granting 'Allow all the time' location permission in Android settings. Safe zones expire with the sharing session.",
                    "Android ગોઠવણોમાં સ્થાન માટે 'હંમેશા મંજૂર' કર્યા પછી જ સુરક્ષા સીમાની સૂચનાઓ ચાલુ કરો. શેરિંગ સમય સાથે સીમા પણ બંધ થાય છે."), color = KmcMuted)
            }
            Switch(checked = geofenceMonitoring, onCheckedChange = onGeofenceMonitoring)
        }
        Text(bilingual(gu,
            "Geofence alerts can arrive late due to GPS or Android power-saving. Sharing never starts automatically.",
            "GPS અથવા બેટરી બચતને કારણે સીમાની સૂચનાઓ મોડે આવી શકે છે. શેરિંગ આપમેળે શરૂ થતું નથી."), color = KmcMuted)
    }
    if(session?.active==true && session.precision=="precise")
        SafetyExpectedRouteUi(gu,accountKey,session,busy,onExpectedRoute)
    SafetyPlacesUi(gu = gu, places = data?.places.orEmpty(),
        myLocation = session?.last, viewedPositions = viewedPositions,
        busy = busy, onSave = onAddPlace, onUpdate = onUpdatePlace,
        onDelete = onDeletePlace)
    Panel {
        Heading(bilingual(gu, "My private location timeline", "મારી ખાનગી સ્થાન સમયરેખા"))
        Text(bilingual(gu,
            "Only you can view history from the last 30 days. Load older pages to explore previous trips; Firebase TTL deletes expired records asynchronously.",
            "છેલ્લા 30 દિવસની સ્થાન નોંધો ફક્ત તમને દેખાય છે. અગાઉની મુસાફરી માટે જૂની નોંધો લોડ કરો; સમય પછી Firebase નોંધો દૂર કરે છે."),
            color = KmcMuted)
        val historyAll = data?.history.orEmpty()
        val dayFormat = remember { SimpleDateFormat("yyyy-MM-dd", Locale.Builder().setLocale(Locale.getDefault()).setUnicodeLocaleKeyword("nu", "latn").build()) }
        val dates = historyAll.map { dayFormat.format(Date(it.point.atMs)) }.distinct().sortedDescending()
        var selectedDate by remember(accountKey) { mutableStateOf("") }
        LaunchedEffect(dates.firstOrNull()) {
            if (selectedDate.isBlank() || selectedDate !in dates) selectedDate=dates.firstOrNull().orEmpty()
        }
        if (dates.isNotEmpty()) {
            Text(bilingual(gu,"Choose a recorded day","નોંધાયેલ દિવસ પસંદ કરો"))
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                dates.forEach { date ->
                    FilterChip(selected=selectedDate==date, onClick={selectedDate=date},
                        label={Text(date)})
                }
            }
        }
        val history=historyAll.filter { dayFormat.format(Date(it.point.atMs))==selectedDate }
        if (history.size >= 2) {
            Text(bilingual(gu, "Route sketch (not a street map)",
                "માર્ગનું રેખાચિત્ર (શેરીનો નકશો નહીં)"), color = KmcMuted)
            SafetyRouteSketch(history)
            SafetyTimelinePlaybackUi(gu,accountKey,selectedDate,history)
        }
        val visits = history.flatMap { it.events }.filter { it.kind == "departure" &&
            it.durationMs != null }
        if (visits.isNotEmpty()) {
            Heading(bilingual(gu, "Places visited and duration", "મુલાકાત લીધેલ સ્થળો અને સમય"))
            visits.take(30).forEach { event ->
                Text("${event.place} · ${event.durationMs!! / 60000} min")
            }
        }
        history.forEach { entry ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(safetyTime(entry.point.atMs))
                    Text("${entry.point.latitude}, ${entry.point.longitude} · ±${entry.point.accuracyMeters.toInt()}m",
                        color = KmcMuted)
                    if (entry.transportMode != "unknown") Text(bilingual(gu,
                        "Detected movement", "ઓળખાયેલ ચાલ") + ": " + when(entry.transportMode) {
                        "walking" -> bilingual(gu,"Walking","પગપાળા")
                        "running" -> bilingual(gu,"Running","દોડવું")
                        "cycling" -> bilingual(gu,"Cycling","સાઇકલ")
                        "in_vehicle" -> bilingual(gu,"In vehicle (type unknown)","વાહનમાં (પ્રકાર અજ્ઞાત)")
                        "still" -> bilingual(gu,"Stationary","સ્થિર")
                        else -> bilingual(gu,"Unknown","અજ્ઞાત")
                    },color=KmcMuted)
                    if (entry.speedKmh != null) Text(
                        "${entry.speedKmh.toInt()} km/h" + if (entry.speedAlert)
                            bilingual(gu, " · speed warning", " · ગતિ ચેતવણી") else "",
                        color = KmcMuted)
                    entry.events.forEach { event ->
                        Text((when(event.kind) {
                            "arrival" -> bilingual(gu, "Arrived", "પહોંચ્યા")
                            "warning" -> bilingual(gu, "Safety notice", "સુરક્ષા ચેતવણી")
                            else -> bilingual(gu, "Departed", "નીકળ્યા")
                        }) + " · " + (if (event.kind == "warning") {
                            when (event.place) {
                                "route_deviation" -> bilingual(gu,"Outside planned route","આયોજિત માર્ગ બહાર")
                                "night_travel" -> bilingual(gu,"Night travel","રાત્રિ મુસાફરી")
                                "low_battery" -> bilingual(gu,"Low battery","ઓછી બેટરી")
                                else -> bilingual(gu,"Advisory","સૂચના")
                            }
                        } else event.place +
                            (event.durationMs?.let { " · ${it / 60000} min" } ?: "")))
                    }
                }
                TextButton(onClick = { onMap(entry.point) }) { Text(bilingual(gu, "Map", "નકશો")) }
            }
            HorizontalDivider()
        }
        if (history.isEmpty()) {
            Text(bilingual(gu, "No recent recorded locations", "તાજેતરની કોઈ સ્થાન નોંધ નથી"), color = KmcMuted)
        }
        if (data?.historyLimited == true) OutlinedButton(
            onClick = onMoreHistory, enabled = !busy && !loading,
            modifier = Modifier.fillMaxWidth()
        ) { Text(bilingual(gu, "Load older points", "જૂની નોંધો વધુ લોડ કરો")) }
        OutlinedButton(onClick = onClear, enabled = !busy && !loading,
            modifier = Modifier.fillMaxWidth()) {
            Text(bilingual(gu, "Delete my location history", "મારી સ્થાન સમયરેખા કાઢી નાખો"))
        }
    }
}
internal fun safetyTime(ms: Long): String =
    SimpleDateFormat("dd MMM HH:mm:ss", Locale.Builder().setLocale(Locale.getDefault()).setUnicodeLocaleKeyword("nu", "latn").build()).format(Date(ms))
