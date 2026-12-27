package com.kutchmuslim.enterprise.features.safety

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import com.kutchmuslim.enterprise.features.shared.*

/** Visual-only safety dashboard. No location tracking, Firebase reads or emergency dispatch. */
@Composable
internal fun SafetyUi(
    gu: Boolean,
    targetMemberId: String,
    rows: List<SafetyRepository.Relationship>,
    busy: Boolean,
    loading: Boolean,
    failed: Boolean,
    truncated: Boolean,
    notice: String,
    pushEnabled: Boolean,
    onTargetChange: (String) -> Unit,
    onInvite: (String) -> Unit,
    onDecide: (SafetyRepository.Relationship, Boolean) -> Unit,
    onRevoke: (SafetyRepository.Relationship) -> Unit,
    onSignal: (String) -> Unit,
    onRefresh: () -> Unit,
    onPushEnable: () -> Unit,
    onPushDisable: () -> Unit,
    onBack: () -> Unit,
    onHome: () -> Unit,
    location: SafetyLocationRepository.Mine? = null,
    locationBusy: Boolean = false,
    locationLoading: Boolean = false,
    locationNotice: String = "",
    viewed: Map<String, SafetyLocationRepository.Position> = emptyMap(),
    onStartLocation: (Int, String, Int?) -> Unit = { _, _, _ -> },
    onStopLocation: () -> Unit = {},
    onResumeLocation: () -> Unit = {},
    onExpectedRoute: (List<SafetyLocationRepository.Position>?, Int) -> Unit = { _,_ -> },
    onRefreshLocation: () -> Unit = {},
    onViewLocation: (SafetyRepository.Relationship) -> Unit = {},
    onOpenMap: (SafetyLocationRepository.Position) -> Unit = {},
    onSavePlace: (String, String, SafetyLocationRepository.Position, Int) -> Unit = { _, _, _, _ -> },
    onUpdatePlace: (SafetyLocationRepository.Place, String, String, SafetyLocationRepository.Position, Int) -> Unit = { _, _, _, _, _ -> },
    onDeletePlace: (SafetyLocationRepository.Place) -> Unit = {},
    onClearHistory: () -> Unit = {},
    onMoreHistory: () -> Unit = {},
    accountKey: String = "",
    selectedLiveViewId: String = "",
    onStopLiveView: () -> Unit = {},
    familyMapOpen: Boolean = false,
    onFamilyMapModeChange: (Boolean) -> Unit = {},
    onOpenMemberDetails: (SafetyRepository.Relationship) -> Unit = {},
    backgroundEnabled: Boolean = false,
    geofenceMonitoring: Boolean = false,
    onBackgroundEnabled: (Boolean) -> Unit = {},
    onGeofenceMonitoring: (Boolean) -> Unit = {},
    onAcknowledgeSos: (SafetyRepository.Relationship) -> Unit = {},
    sosStatus: SafetyRepository.SosDelivery? = null,
) {
    val context = LocalContext.current
    var tab by rememberSaveable(accountKey) { mutableIntStateOf(0) }
    var trackingMode by rememberSaveable(accountKey) { mutableStateOf("Standard") }
    var confirmInvite by remember(accountKey) { mutableStateOf(false) }
    var toRevoke by remember(accountKey) { mutableStateOf<SafetyRepository.Relationship?>(null) }
    var toDecide by remember(accountKey) {
        mutableStateOf<Pair<SafetyRepository.Relationship, Boolean>?>(null)
    }
    val incomingPending = rows.filter { it.direction == "incoming" && it.status == "pending" }
    val trackedByAccepted = rows.filter { it.direction == "incoming" && it.status == "accepted" }
    val tracking = rows.filter { it.direction == "outgoing" }
    val trackedBy = rows.filter { it.direction == "incoming" }
    val visible = if (tab == 0) tracking else trackedBy
    val accepted = visible.count { it.status == "accepted" }
    val pending = visible.count { it.status == "pending" }
    val actionsEnabled = !busy && !loading
    fun localizedMode(mode: String): String = when (mode) {
        "Child" -> bilingual(gu, "Child", "બાળક")
        "Elderly" -> bilingual(gu, "Elderly", "વડીલ")
        "Emergency" -> bilingual(gu, "Emergency", "કટોકટી")
        else -> bilingual(gu, "Standard", "સામાન્ય")
    }

    MemberScreen("Safety & SOS", "સુરક્ષા અને એસઓએસ", onBack, onHome) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item("emergency") {
                Panel {
                    Heading(bilingual(gu, "Emergency assistance", "કટોકટીની સહાય"))
                    Text(bilingual(gu,
                        "In immediate danger, call 112. This app does not dispatch police, ambulance or emergency responders.",
                        "તાત્કાલિક જોખમ હોય તો 112 પર કૉલ કરો. આ એપ પોલીસ, એમ્બ્યુલન્સ કે કટોકટી સેવાઓ મોકલતી નથી."), color = KmcInk)
                    Button(onClick = { onSignal("SOS") }, enabled = actionsEnabled,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)) {
                        Text(bilingual(gu, "SOS · Alert my approved family circle", "એસઓએસ · મંજૂર કુટુંબને ચેતવો"))
                    }
                    if (sosStatus != null) {
                        Text(bilingual(gu,"My last SOS — delivery evidence",
                            "મારો છેલ્લો SOS — પહોંચવાનો પુરાવો"),
                            style = MaterialTheme.typography.titleSmall)
                        Text(bilingual(gu,"Approved trackers","મંજૂર ટ્રેકર્સ") +
                            ": ${sosStatus.approved}")
                        Text(bilingual(gu,"FCM accepted (not delivered)","FCM સ્વીકાર્યું (પહોંચ્યું નહીં)") +
                            ": ${sosStatus.fcmAccepted}")
                        Text(bilingual(gu,"App receipt confirmations","એપમાં પહોંચ્યાની પુષ્ટિ") +
                            ": ${sosStatus.deviceReceived}")
                        Text(bilingual(gu,"People who acknowledged SOS","SOS સ્વીકારનારા લોકો") +
                            ": ${sosStatus.acknowledged}")
                        Text(bilingual(gu,"Refresh for updates. No receipt is a delivery guarantee.",
                            "અપડેટ માટે ફરી લોડ કરો. રસીદ એટલે પહોંચવાની ખાતરી નથી."),
                            color = KmcMuted)
                    }
                    ActionButton(bilingual(gu, "Open 112 phone dialer", "112 માટે ફોન ડાયલર ખોલો"), onClick = {
                        runCatching {
                            context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:112")))
                        }
                    })
                }
            }
            item("status") {
                Panel {
                    Heading(bilingual(gu, "Share a private safety status", "ખાનગી સુરક્ષા સ્થિતિ શેર કરો"))
                    Text(bilingual(gu,
                        "Only approved trackers can see your latest manual status. HELP may attempt a generic opt-in push notification; delivery is not guaranteed.",
                        "ફક્ત મંજૂર ટ્રેકર્સ તમારી છેલ્લી મેન્યુઅલ સ્થિતિ જોઈ શકે છે. મદદ માટે સંમતિ આપેલી સામાન્ય સૂચના મોકલવાનો પ્રયાસ થાય છે; પહોંચવાની ખાતરી નથી."),
                        color = KmcMuted)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { onSignal("SAFE") }, enabled = actionsEnabled,
                            modifier = Modifier.weight(1f)) {
                            Text(bilingual(gu, "I'm safe", "હું સુરક્ષિત છું"))
                        }
                        OutlinedButton(onClick = { onSignal("HELP") }, enabled = actionsEnabled,
                            modifier = Modifier.weight(1f)) {
                            Text(bilingual(gu, "Need help", "મદદ જોઈએ"))
                        }
                    }
                    Text(bilingual(gu,
                        "HELP is a manual status, not emergency dispatch. Neither option sends SMS or contacts emergency services.",
                        "આમાંથી કોઈ વિકલ્પ SMS મોકલતો નથી કે કટોકટી સેવાઓનો સંપર્ક કરતો નથી."),
                        color = KmcMuted)
                }
            }
            item("invite") {
                Panel {
                    Heading(bilingual(gu, "Invite a person to my circle", "મારા વર્તુળમાં વ્યક્તિને આમંત્રણ આપો"))
                    Text(bilingual(gu,
                        "Enter their eight-digit Member ID. Tracking requires consent; live location is only shared when the other member explicitly starts a timed session.",
                        "તેમનો આઠ અંકનો સભ્ય નંબર દાખલ કરો. ટ્રેકિંગ માટે મંજૂરી જરૂરી છે; સભ્ય પોતે સમયમર્યાદિત શેરિંગ શરૂ કરે ત્યારે જ સ્થાન દેખાય છે."),
                        color = KmcMuted)
                    EntryField(bilingual(gu, "Member ID (8 digits)", "સભ્ય નંબર (8 અંક)"),
                        targetMemberId, onTargetChange, max = 8, number = true)
                    Text(bilingual(gu, "Tracking mode", "ટ્રેકિંગ પ્રકાર"))
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp),
                        modifier = Modifier.horizontalScroll(rememberScrollState())) {
                        SafetyRepository.TRACKING_MODES.forEach { mode ->
                            FilterChip(selected = trackingMode == mode,
                                onClick = { trackingMode = mode }, enabled = actionsEnabled,
                                label = { Text(localizedMode(mode), style = MaterialTheme.typography.labelSmall) })
                        }
                    }
                    ActionButton(bilingual(gu, "Send consent request", "સંમતિ વિનંતી મોકલો"),
                        { confirmInvite = true }, actionsEnabled && targetMemberId.matches(Regex("[0-9]{8}")))
                }
            }
            // Approvals and privacy controls are OUTSIDE the view-only "People Tracking Me" list.
            if (incomingPending.isNotEmpty()) item("approval-inbox") {
                Panel {
                    Heading(bilingual(gu, "Pending tracking approvals", "ટ્રેકિંગ મંજૂરીની બાકી વિનંતીઓ"))
                    incomingPending.forEach { request ->
                        Detail(bilingual(gu, "Member and mode", "સભ્ય અને પ્રકાર"),
                            "${request.memberId} · ${localizedMode(request.mode)}")
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { toDecide = request to true }, enabled = actionsEnabled) {
                                Text(bilingual(gu, "✓ Approve", "✓ મંજૂર"))
                            }
                            OutlinedButton(onClick = { toDecide = request to false }, enabled = actionsEnabled) {
                                Text(bilingual(gu, "× Decline", "× નામંજૂર"))
                            }
                        }
                    }
                }
            }
            if (trackedByAccepted.isNotEmpty()) item("sharing-privacy") {
                Panel {
                    Heading(bilingual(gu, "Sharing and privacy controls", "શેરિંગ અને ગોપનીયતા નિયંત્રણ"))
                    Text(bilingual(gu,
                        "Permission withdrawal belongs here, not in the view-only People Tracking Me list.",
                        "પરવાનગી પાછી લેવાનું નિયંત્રણ અહીં છે, 'મને ટ્રેક કરે' ની ફક્ત જોવાની યાદીમાં નહીં."),
                        color = KmcMuted)
                    trackedByAccepted.forEach { relationship ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("${relationship.memberId} · ${localizedMode(relationship.mode)}", modifier = Modifier.weight(1f))
                            TextButton(onClick = { toRevoke = relationship }, enabled = actionsEnabled) {
                                Text(bilingual(gu, "Withdraw", "પાછી લો"))
                            }
                        }
                    }
                }
            }
            item("push") {
                Panel {
                    Heading(bilingual(gu, "Optional safety notifications", "વૈકલ્પિક સુરક્ષા સૂચનાઓ"))
                    Detail(bilingual(gu, "Status", "સ્થિતિ"), if (pushEnabled)
                        bilingual(gu, "Enabled (expires after 7 days)", "ચાલુ (7 દિવસ પછી સમાપ્ત)")
                    else bilingual(gu, "Off", "બંધ"))
                    Text(bilingual(gu,
                        "You may receive generic alerts from people you have consented to track. Alerts contain no name, phone or location.",
                        "તમે જેને ટ્રેક કરવાની મંજૂરી મેળવી છે તેમની સામાન્ય સૂચનાઓ મેળવી શકો છો. તેમાં નામ, ફોન કે સ્થાન નથી."),
                        color = KmcMuted)
                    OutlinedButton(onClick = if (pushEnabled) onPushDisable else onPushEnable,
                        enabled = actionsEnabled, modifier = Modifier.fillMaxWidth()) {
                        Text(if (pushEnabled) bilingual(gu, "Turn notifications off", "સૂચનાઓ બંધ કરો")
                        else bilingual(gu, "Enable notifications", "સૂચનાઓ ચાલુ કરો"))
                    }
                }
            }
            item("location-sharing") {
                SafetyLocationControls(gu, location, locationLoading, locationBusy, locationNotice,
                    trackedBy.count { it.status == "accepted" }, accountKey, onStartLocation, onStopLocation, onResumeLocation, onExpectedRoute, onRefreshLocation, onOpenMap,
                    onSavePlace, onUpdatePlace, viewed.values.toList(), onDeletePlace,
                    onClearHistory, onMoreHistory,
                    backgroundEnabled, geofenceMonitoring, onBackgroundEnabled, onGeofenceMonitoring)
            }
            item("records-heading") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(bilingual(gu, "Tracking permissions", "ટ્રેકિંગ પરવાનગીઓ"),
                        color = KmcInk, style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.weight(1f))
                    TextButton(onClick = onRefresh, enabled = actionsEnabled) {
                        Text(bilingual(gu, "Refresh", "ફરી લોડ કરો"))
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = !familyMapOpen,
                        onClick = { onFamilyMapModeChange(false) },
                        label = { Text(bilingual(gu,"List","યાદી")) })
                    FilterChip(selected = familyMapOpen,
                        onClick = { onFamilyMapModeChange(true) },
                        label = { Text(bilingual(gu,"Family Map","કુટુંબ નકશો")) })
                }
                Spacer(Modifier.height(5.dp))
                Tabs(listOf(
                    bilingual(gu, "People I track (${tracking.size})", "હું ટ્રેક કરું (${tracking.size})"),
                    bilingual(gu, "People tracking me (${trackedBy.size})", "મને ટ્રેક કરે (${trackedBy.size})")
                ), tab, { tab = it })
                if (tab == 1) Text(bilingual(gu,
                    "View-only: tracking permissions are managed in Sharing and privacy controls above.",
                    "ફક્ત જોવા માટે: ટ્રેકિંગ પરવાનગીઓ ઉપરની શેરિંગ અને ગોપનીયતા ગોઠવણીમાં સંચાલિત થાય છે."),
                    color = KmcMuted)
                Text(bilingual(gu, "Approved: $accepted   ·   Pending: $pending",
                    "મંજૂર: $accepted   ·   બાકી: $pending"),
                    modifier = Modifier.padding(top = 10.dp), color = KmcMuted)
            }
            if (familyMapOpen && tab == 0) item("family-map") {
                Panel {
                    Heading(bilingual(gu,"Live Family Map","લાઇવ કુટુંબ નકશો"))
                    Text(bilingual(gu,
                        "Only currently approved members with a fresh, actively shared position appear. Tap a marker for details.",
                        "માત્ર મંજૂર અને હાલમાં સ્થાન શેર કરતા સભ્યો દેખાય છે. વિગતો માટે નિશાની પસંદ કરો."),
                        color = KmcMuted)
                    val markers = tracking.filter { it.status == "accepted" }
                        .mapNotNull { member -> viewed[member.id]?.let { point ->
                            FamilyMapMarker(member.id, "${bilingual(gu,"Member","સભ્ય")} ${member.memberId}", point) } }
                    if (markers.isNotEmpty()) {
                        SafetyFamilyMapUi(gu, markers,
                            onMarkerTap = { id -> tracking.firstOrNull { it.id == id }
                                ?.let(onOpenMemberDetails) },
                            modifier = Modifier.fillMaxWidth().height(300.dp))
                        markers.forEach { marker ->
                            TextButton(onClick = {
                                tracking.firstOrNull { it.id == marker.id }
                                    ?.let(onOpenMemberDetails)
                            }) { Text(marker.label + " · " + bilingual(gu,"Details","વિગતો")) }
                        }
                    } else Text(bilingual(gu,
                        "No fresh locations. Approved members must start visible sharing.",
                        "તાજેતરનું સ્થાન નથી. મંજૂર સભ્યોને શેરિંગ ચાલુ કરવું પડશે."), color = KmcMuted)
                }
            }
            if (loading) item("progress") { LinearProgressIndicator(Modifier.fillMaxWidth()) }
            if (failed) item("error") {
                PageNotice(bilingual(gu,
                    "Safety records could not be loaded. Check your network and staging access.",
                    "સુરક્ષા નોંધો લોડ થઈ નથી. નેટવર્ક અને સ્ટેજિંગ પ્રવેશ તપાસો."), onRefresh)
            }
            if (notice.isNotBlank()) item("notice") { Text(notice, color = KmcInk) }
            if (truncated) item("limited") {
                Text(bilingual(gu, "Only the first 30 records per direction are loaded.",
                    "દરેક દિશાની પ્રથમ 30 નોંધો જ લોડ થઈ છે."), color = KmcMuted)
            }
            if (!loading && !failed && visible.isEmpty()) item("empty") {
                PageNotice(if (tab == 0) bilingual(gu,
                    "You are not tracking anyone yet. Send a request above to begin.",
                    "તમે હજી કોઈને ટ્રેક કરતા નથી. શરૂ કરવા ઉપર વિનંતી મોકલો.")
                else bilingual(gu,
                    "No one has requested permission to track you.",
                    "તમને ટ્રેક કરવાની કોઈ વિનંતી આવી નથી."))
            }
            if (!familyMapOpen || tab == 1) items(visible, key = { "${it.direction}:${it.id}" }) { relationship ->
                Panel {
                    Heading(bilingual(gu, "Member", "સભ્ય") + " · " + relationship.memberId)
                    val status = when (relationship.status) {
                        "pending" -> bilingual(gu, "Awaiting consent", "મંજૂરી બાકી")
                        "accepted" -> bilingual(gu, "Accepted", "મંજૂર")
                        "rejected" -> bilingual(gu, "Rejected", "નામંજૂર")
                        "revoked" -> bilingual(gu, "Revoked", "રદ કરેલું")
                        else -> bilingual(gu, "Expired", "સમાપ્ત")
                    }
                    Detail(bilingual(gu, "Permission", "પરવાનગી"), status)
                    Detail(bilingual(gu, "Tracking mode", "ટ્રેકિંગ પ્રકાર"), localizedMode(relationship.mode))
                    if (relationship.direction == "outgoing" && relationship.status == "accepted") {
                        OutlinedButton(onClick = { onOpenMemberDetails(relationship) },
                            enabled = actionsEnabled && !locationBusy) {
                            Text(bilingual(gu,"Member details · Timeline / Places / Analytics / Geofence",
                                "સભ્ય વિગતો · સમયરેખા / સ્થળો / વિશ્લેષણ / સુરક્ષા સીમા"))
                        }
                        OutlinedButton(onClick = { onViewLocation(relationship) },
                            enabled = actionsEnabled && !locationBusy) {
                            Text(bilingual(gu, "Show latest shared location", "છેલ્લું શેર કરેલું સ્થાન જુઓ"))
                        }
                        if (selectedLiveViewId == relationship.id) {
                            Text(bilingual(gu,
                                "Live view checks for a new position about every 20 seconds while this page is open.",
                                "આ પેજ ખુલ્લું હોય ત્યારે લગભગ દર 20 સેકન્ડે સ્થાન તપાસાય છે."),
                                color = KmcMuted)
                            TextButton(onClick = onStopLiveView) {
                                Text(bilingual(gu, "Stop live view", "લાઇવ જોવાનું બંધ કરો"))
                            }
                        }
                        viewed[relationship.id]?.let { point ->
                            Detail(bilingual(gu, "Latest GPS update", "છેલ્લું GPS અપડેટ"),
                                "${point.latitude}, ${point.longitude} · ±${point.accuracyMeters.toInt()}m")
                            Text(bilingual(gu, "Last received", "છેલ્લે પ્રાપ્ત") + ": " +
                                SimpleDateFormat("dd MMM HH:mm:ss", Locale.Builder().setLocale(Locale.getDefault()).setUnicodeLocaleKeyword("nu", "latn").build())
                                    .format(Date(point.atMs)), color = KmcMuted)
                            TextButton(onClick = { onOpenMap(point) }) {
                                Text(bilingual(gu, "Open on map", "નકશા પર જુઓ"))
                            }
                        }
                        relationship.signal?.let { kind ->
                            Detail(bilingual(gu, "Last status (12h expiry)", "છેલ્લી સ્થિતિ (12 કલાક)"),
                                if (kind == "SOS") bilingual(gu,"SOS emergency alert","એસઓએસ કટોકટી")
                                else if (kind == "HELP") bilingual(gu, "Asked for help", "મદદ માંગી")
                                else bilingual(gu, "Safe", "સુરક્ષિત"))
                            if (kind == "SOS") {
                                relationship.sosLocation?.let { sos ->
                                    Detail(bilingual(gu,"SOS GPS location","એસઓએસ GPS સ્થાન"),
                                        "${sos.latitude}, ${sos.longitude} · ±${sos.accuracyMeters.toInt()}m")
                                    sos.batteryPercent?.let { Text(bilingual(gu,"Battery","બેટરી") + ": $it%") }
                                    sos.speedKmh?.let { Text(bilingual(gu,"Speed","ગતિ") + ": ${it.toInt()} km/h") }
                                    TextButton(onClick = { onOpenMap(sos) }) {
                                        Text(bilingual(gu,"View SOS on map","એસઓએસ નકશા પર જુઓ"))
                                    }
                                }
                                if (relationship.sosAcknowledged) Text(bilingual(gu,
                                    "SOS acknowledged", "એસઓએસ સ્વીકાર્યું"))
                                else OutlinedButton(onClick = { onAcknowledgeSos(relationship) },
                                    enabled = actionsEnabled) {
                                    Text(bilingual(gu,"Acknowledge SOS","એસઓએસની નોંધ લો"))
                                }
                            }
                        }
                    }
                    if (relationship.direction == "outgoing" &&
                        (relationship.status == "pending" || relationship.status == "accepted")) {
                        OutlinedButton(onClick = { toRevoke = relationship }, enabled = actionsEnabled,
                            modifier = Modifier.fillMaxWidth()) {
                            Text(bilingual(gu, "Withdraw permission", "પરવાનગી પાછી લો"))
                        }
                    }
                }
            }
        }
    }
    if (confirmInvite) AlertDialog(
        onDismissRequest = { confirmInvite = false },
        title = { Text(bilingual(gu, "Send tracking request?", "ટ્રેકિંગ વિનંતી મોકલવી?")) },
        text = { Text(bilingual(gu,
            "Send a $trackingMode tracking request to Member $targetMemberId? They must approve it before you can view them.",
            "સભ્ય $targetMemberId ને ${localizedMode(trackingMode)} પ્રકારની ટ્રેકિંગ વિનંતી મોકલવી? તેઓ મંજૂરી આપે પછી જ તમે જોઈ શકશો.")) },
        confirmButton = { TextButton(onClick = { confirmInvite = false; onInvite(trackingMode) }) {
            Text(bilingual(gu, "Send", "મોકલો"))
        } },
        dismissButton = { TextButton(onClick = { confirmInvite = false }) {
            Text(bilingual(gu, "Cancel", "રદ કરો"))
        } }
    )
    toDecide?.let { (relationship, accept) ->
        AlertDialog(
            onDismissRequest = { if (!busy) toDecide = null },
            title = { Text(bilingual(gu,
                if (accept) "Approve this tracking request?" else "Decline this tracking request?",
                if (accept) "આ ટ્રેકિંગ વિનંતી મંજૂર કરવી?" else "આ ટ્રેકિંગ વિનંતી નામંજૂર કરવી?")) },
            text = { Text(bilingual(gu,
                if (accept) "Member ${relationship.memberId} can see your manual SAFE/HELP updates. They can see your GPS location ONLY if you separately start a visible timed-sharing session. You can withdraw permission anytime."
                else "Member ${relationship.memberId} will not receive tracking permission.",
                if (accept) "સભ્ય ${relationship.memberId} તમારી સુરક્ષા સ્થિતિ જોઈ શકશે. GPS સ્થાન માત્ર તમે અલગથી સમયમર્યાદિત દેખાતું શેરિંગ શરૂ કરો ત્યારે જ દેખાશે. પરવાનગી કોઈપણ સમયે પાછી લઈ શકો છો."
                else "સભ્ય ${relationship.memberId} ને ટ્રેકિંગ પરવાનગી મળશે નહીં.")) },
            confirmButton = { TextButton(enabled = !busy, onClick = {
                toDecide = null
                onDecide(relationship, accept)
            }) { Text(bilingual(gu, if (accept) "Approve" else "Decline",
                if (accept) "મંજૂર" else "નામંજૂર")) } },
            dismissButton = { TextButton(enabled = !busy, onClick = { toDecide = null }) {
                Text(bilingual(gu, "Cancel", "રદ કરો"))
            } }
        )
    }
    toRevoke?.let { relationship ->
        AlertDialog(
            onDismissRequest = { if (!busy) toRevoke = null },
            title = { Text(bilingual(gu, "Withdraw tracking permission?", "ટ્રેકિંગ પરવાનગી પાછી લેવી?")) },
            text = { Text(bilingual(gu,
                "The existing consent relationship will be revoked. You can send a new request later.",
                "હાલની સંમતિ રદ થશે. પછીથી નવી વિનંતી મોકલી શકાય છે.")) },
            confirmButton = { TextButton(enabled = !busy, onClick = {
                toRevoke = null
                onRevoke(relationship)
            }) { Text(bilingual(gu, "Withdraw", "પાછી લો")) } },
            dismissButton = { TextButton(enabled = !busy, onClick = { toRevoke = null }) {
                Text(bilingual(gu, "Cancel", "રદ કરો"))
            } }
        )
    }
}

@Preview(showBackground = true, name = "Safety - English")
@Composable
private fun EnglishPreview() = SafetyUi(false, "", emptyList(), false, false, false,
    false, "", false, {}, {}, { _, _ -> }, {}, {}, {}, {}, {}, {}, {})

@Preview(showBackground = true, name = "Safety - Gujarati")
@Composable
private fun GujaratiPreview() = SafetyUi(true, "", emptyList(), false, false, false,
    false, "", false, {}, {}, { _, _ -> }, {}, {}, {}, {}, {}, {}, {})
