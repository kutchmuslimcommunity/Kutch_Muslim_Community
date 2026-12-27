package com.kutchmuslim.enterprise.features.safety

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.content.Intent
import android.net.Uri
import android.location.LocationManager
import android.content.Context
import android.provider.Settings
import androidx.lifecycle.LifecycleEventObserver
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.*
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import kotlinx.coroutines.delay
import com.google.firebase.auth.FirebaseAuth
import com.kutchmuslim.enterprise.features.shared.bilingual
import com.kutchmuslim.enterprise.features.shared.isGujarati

/** Screen state only. No direct Firestore operations, location tracking or notifications. */
@Composable
fun KmcSafetyScreen(verifiedUid: String, onBack: () -> Unit, onHome: () -> Unit) {
    val gu = isGujarati()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var memberId by remember(verifiedUid) { mutableStateOf("") }
    var records by remember(verifiedUid) { mutableStateOf(emptyList<SafetyRepository.Relationship>()) }
    var loading by remember(verifiedUid) { mutableStateOf(false) }
    var busy by remember(verifiedUid) { mutableStateOf(false) }
    var failed by remember(verifiedUid) { mutableStateOf(false) }
    var truncated by remember(verifiedUid) { mutableStateOf(false) }
    var pushEnabled by remember(verifiedUid) { mutableStateOf(false) }
    var sosStatus by remember(verifiedUid) { mutableStateOf<SafetyRepository.SosDelivery?>(null) }
    var notice by remember(verifiedUid) { mutableStateOf("") }
    var signalConfirmation by remember(verifiedUid) { mutableStateOf<String?>(null) }
    var generation by remember(verifiedUid) { mutableIntStateOf(0) }
    var location by remember(verifiedUid) { mutableStateOf<SafetyLocationRepository.Mine?>(null) }
    var locationBusy by remember(verifiedUid) { mutableStateOf(false) }
    var locationLoading by remember(verifiedUid) { mutableStateOf(false) }
    var locationNotice by remember(verifiedUid) { mutableStateOf("") }
    var viewed by remember(verifiedUid) {
        mutableStateOf<Map<String, SafetyLocationRepository.Position>>(emptyMap())
    }
    var locationGeneration by remember(verifiedUid) { mutableIntStateOf(0) }
    var requestLocationDisclosure by remember(verifiedUid) { mutableStateOf<Triple<Int, String, Int?>?>(null) }
    var pendingSpeedStart by remember(verifiedUid) { mutableStateOf<Triple<Int, String, Int?>?>(null) }
    var pendingMotionStart by remember(verifiedUid) { mutableStateOf<Triple<Int, String, Int?>?>(null) }
    var confirmHistoryDeletion by remember(verifiedUid) { mutableStateOf(false) }
    var selectedLiveView by remember(verifiedUid) { mutableStateOf<Pair<String, String>?>(null) }
    val safetySettings = remember(verifiedUid) {
        context.getSharedPreferences("kmc_safety_preferences", Context.MODE_PRIVATE)
    }
    var backgroundEnabled by remember(verifiedUid) {
        mutableStateOf(safetySettings.getBoolean("background_$verifiedUid",false))
    }
    var geofenceMonitoring by remember(verifiedUid) {
        mutableStateOf(safetySettings.getBoolean("geofence_$verifiedUid",false))
    }
    var familyMapOpen by remember(verifiedUid) { mutableStateOf(false) }
    var selectedMember by remember(verifiedUid) { mutableStateOf<SafetyRepository.Relationship?>(null) }
    var selectedJourney by remember(verifiedUid) { mutableStateOf<SafetyLocationRepository.Journey?>(null) }
    var journeyLoading by remember(verifiedUid) { mutableStateOf(false) }

    fun refreshLocation() {
        if (FirebaseAuth.getInstance().currentUser?.uid != verifiedUid) return
        val current = ++locationGeneration
        locationLoading = true
        viewed = emptyMap() // Never reuse private coordinates after a refresh or permission change.
        SafetyLocationRepository.load(verifiedUid) { result ->
            if (current == locationGeneration && FirebaseAuth.getInstance().currentUser?.uid == verifiedUid) {
                locationLoading = false
                location = result
                if (result == null) locationNotice = bilingual(gu,
                    "Location status unavailable. Check staging access and connectivity.",
                    "સ્થાનની સ્થિતિ ઉપલબ્ધ નથી. સ્ટેજિંગ પ્રવેશ અને નેટવર્ક તપાસો.")
            }
        }
    }
    fun locationMutation(block: ((Boolean) -> Unit) -> Unit) {
        if (locationBusy || FirebaseAuth.getInstance().currentUser?.uid != verifiedUid) return
        locationBusy = true
        locationNotice = ""
        block { ok ->
            if (FirebaseAuth.getInstance().currentUser?.uid == verifiedUid) {
                locationBusy = false
                locationNotice = if (ok) bilingual(gu,
                    "Location setting saved. Refresh for latest GPS data.",
                    "સ્થાનની ગોઠવણી સાચવાઈ. તાજેતરનું GPS સ્થાન જોવા રિફ્રેશ કરો.")
                else bilingual(gu,
                    "Location request failed. Check GPS, permission, connection and staging access.",
                    "સ્થાન વિનંતી નિષ્ફળ. GPS, પરવાનગી, નેટવર્ક અને સ્ટેજિંગ પ્રવેશ તપાસો.")
                refreshLocation()
            }
        }
    }
    fun launchMap(point: SafetyLocationRepository.Position) {
        val latitude = point.latitude
        val longitude = point.longitude
        if (latitude !in -90.0..90.0 || longitude !in -180.0..180.0) return
        val url = "https://www.google.com/maps/search/?api=1&query=$latitude,$longitude"
        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
    }
    fun beginSession(minutes: Int, precision: String, speedLimitKmh: Int?) {
        val manager = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        val available = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
            .any { provider -> runCatching { manager.isProviderEnabled(provider) }.getOrDefault(false) }
        if (!available) {
            locationNotice = bilingual(gu, "Enable device location services first.",
                "પહેલા ફોનમાં સ્થાન સેવાઓ ચાલુ કરો.")
            return
        }
        val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED
        if (!fine && !coarse) {
            locationNotice = bilingual(gu, "Location permission is required to start sharing.",
                "સ્થાન શેર કરવા સ્થાન પરવાનગી જરૂરી છે.")
            return
        }
        val mode = if (fine) precision else "approximate"
        locationMutation { done ->
            SafetyLocationRepository.start(verifiedUid, minutes, mode,
                if (mode == "precise") speedLimitKmh else null) { started ->
                if (started == null || FirebaseAuth.getInstance().currentUser?.uid != verifiedUid) {
                    done(false)
                } else {
                    val intent = Intent(context, SafetyLocationService::class.java).apply {
                        action = SafetyLocationService.ACTION_START
                        putExtra(SafetyLocationService.EXTRA_OWNER, verifiedUid)
                        putExtra(SafetyLocationService.EXTRA_SESSION, started.id)
                        putExtra(SafetyLocationService.EXTRA_EXPIRES, started.expiresAtMs)
                    }
                    val startedService = runCatching {
                        ContextCompat.startForegroundService(context, intent)
                    }.isSuccess
                    if (startedService && geofenceMonitoring &&
                        SafetyGeofenceManager.hasBackgroundPermission(context)) {
                        SafetyGeofenceManager.register(context, verifiedUid, started.id,
                            started.expiresAtMs, location?.places.orEmpty()) { registered ->
                            if (!registered) locationNotice = bilingual(gu,
                                "Android geofence registration was not completed; GPS-based checkpoints may still work.",
                                "Android સુરક્ષા સીમાની નોંધણી થઈ નથી; GPS આધારિત નોંધો શક્ય છે.")
                        }
                    }
                    if (!startedService) SafetyLocationRepository.stop(verifiedUid, started.id)
                    done(startedService)
                }
            }
        }
    }
    val speedAlertPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        val request = pendingSpeedStart
        pendingSpeedStart = null
        if (request != null) beginSession(request.first, request.second, request.third)
        if (!granted) locationNotice = bilingual(gu,
            "Speed warnings require notification permission; location sharing can still run.",
            "ગતિ ચેતવણી માટે સૂચનાની મંજૂરી જરૂરી છે; સ્થાન શેરિંગ ચાલુ રહી શકે છે.")
    }
    val motionPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        val requested=pendingMotionStart
        pendingMotionStart=null
        if (requested!=null) beginSession(requested.first,requested.second,requested.third)
        if (!granted) locationNotice=bilingual(gu,
            "Travel mode is unavailable without optional activity recognition permission.",
            "વૈકલ્પિક પ્રવૃત્તિ ઓળખની મંજૂરી વગર મુસાફરીનો પ્રકાર ઉપલબ્ધ નથી.")
    }
    fun beginWithAlertPermission(minutes: Int, precision: String, limit: Int?) {
        if (limit != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
                PackageManager.PERMISSION_GRANTED) {
            pendingSpeedStart = Triple(minutes, precision, limit)
            speedAlertPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
            ContextCompat.checkSelfPermission(context,Manifest.permission.ACTIVITY_RECOGNITION)!=
                PackageManager.PERMISSION_GRANTED) {
            pendingMotionStart=Triple(minutes,precision,limit)
            motionPermission.launch(Manifest.permission.ACTIVITY_RECOGNITION)
        } else beginSession(minutes, precision, limit)
    }
    val locationPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val granted = permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            permissions[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        val requested = requestLocationDisclosure
        requestLocationDisclosure = null
        if (granted && requested != null) beginWithAlertPermission(
            requested.first, requested.second, requested.third)
        else locationNotice = bilingual(gu, "Location permission denied; sharing remains off.",
            "સ્થાન પરવાનગી ન મળી; શેરિંગ બંધ રહેશે.")
    }


    fun refresh() {
        if (FirebaseAuth.getInstance().currentUser?.uid != verifiedUid) return
        viewed = emptyMap() // Never keep an unverified location across permission refresh.
        val current = ++generation
        loading = true
        SafetyRepository.load(verifiedUid) { result ->
            if (current == generation && FirebaseAuth.getInstance().currentUser?.uid == verifiedUid) {
                loading = false
                failed = result == null
                if (result != null) {
                    records = result.relationships
                    truncated = result.truncated
                    pushEnabled = result.pushEnabled
                    sosStatus = result.mySosStatus
                } else {
                    records = emptyList()
                    sosStatus = null
                }
            }
        }
    }
    fun mutate(block: ((Boolean) -> Unit) -> Unit) {
        if (busy || loading || FirebaseAuth.getInstance().currentUser?.uid != verifiedUid) return
        busy = true
        notice = ""
        block { ok ->
            if (FirebaseAuth.getInstance().currentUser?.uid == verifiedUid) {
                busy = false
                notice = if (ok) {
                    if (gu) "ખાનગી સ્ટેજિંગમાં નોંધાયું. સ્થિતિ જાણવા રિફ્રેશ કરો."
                    else "Recorded in private staging. Refresh to confirm current status."
                } else {
                    if (gu) "વિનંતી નિષ્ફળ. સક્રિયકરણ, અધિકાર અને નેટવર્ક તપાસો."
                    else "Request unsuccessful. Confirm activation, permissions and network."
                }
                if (ok) refresh()
            }
        }
    }
    val notificationPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) mutate { done -> SafetyRepository.pushOptIn(verifiedUid, true, done) }
        else notice = bilingual(gu, "Notification permission not granted.", "સૂચનાની મંજૂરી આપવામાં આવી નથી.")
    }
    LaunchedEffect(verifiedUid) { refresh(); refreshLocation() }
    LaunchedEffect(verifiedUid) {
        while (true) {
            delay(20000L)
            if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED) &&
                FirebaseAuth.getInstance().currentUser?.uid == verifiedUid &&
                !locationLoading && !locationBusy) {
                val current = ++locationGeneration
                SafetyLocationRepository.load(verifiedUid) { result ->
                    if (result != null && current == locationGeneration &&
                        FirebaseAuth.getInstance().currentUser?.uid == verifiedUid) location = result
                }
            }
        }
    }
    // Family Map polls only while visible, and discards any location after consent loss.
    LaunchedEffect(verifiedUid, familyMapOpen, records) {
        while (familyMapOpen && FirebaseAuth.getInstance().currentUser?.uid == verifiedUid) {
            if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                val accepted = records.filter { it.direction == "outgoing" && it.status == "accepted" }
                    .take(10)
                viewed = viewed.filterKeys { key -> accepted.any { it.id == key } }
                accepted.forEach { row ->
                    SafetyLocationRepository.view(verifiedUid, row.memberId) { point ->
                        if (familyMapOpen && FirebaseAuth.getInstance().currentUser?.uid == verifiedUid &&
                            records.any { it.id == row.id && it.status == "accepted" &&
                                it.direction == "outgoing" }) {
                            viewed = if (point == null) viewed - row.id else viewed + (row.id to point)
                        }
                    }
                }
            }
            delay(20000L)
        }
    }
    LaunchedEffect(verifiedUid, selectedLiveView) {
        val selected = selectedLiveView ?: return@LaunchedEffect
        while (true) {
            delay(20000L)
            if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED) &&
                FirebaseAuth.getInstance().currentUser?.uid == verifiedUid &&
                records.any { it.id == selected.first && it.memberId == selected.second &&
                    it.direction == "outgoing" && it.status == "accepted" }) {
                SafetyLocationRepository.view(verifiedUid, selected.second) { point ->
                    if (selectedLiveView == selected &&
                        FirebaseAuth.getInstance().currentUser?.uid == verifiedUid) {
                        viewed = if (point == null) viewed - selected.first
                            else viewed + (selected.first to point)
                    }
                }
            }
            delay(20000L)
        }
    }
    fun loadMemberJourney(row: SafetyRepository.Relationship, older: Boolean = false) {
        if (row.status != "accepted" || row.direction != "outgoing" || journeyLoading ||
            FirebaseAuth.getInstance().currentUser?.uid != verifiedUid) return
        val cursor = if (older) selectedJourney?.nextBeforeAtMs ?: return else null
        journeyLoading = true
        if (!older) selectedJourney = null
        SafetyLocationRepository.journey(verifiedUid, row.memberId, cursor) { response ->
            if (FirebaseAuth.getInstance().currentUser?.uid == verifiedUid &&
                selectedMember?.id == row.id) {
                journeyLoading = false
                if (response == null || !response.available) selectedJourney = response
                else if (older && selectedJourney != null) {
                    val previous = requireNotNull(selectedJourney)
                    val seen = previous.history.map { it.point.atMs }.toHashSet()
                    selectedJourney = response.copy(history = previous.history +
                        response.history.filter { seen.add(it.point.atMs) })
                } else selectedJourney = response
            }
        }
    }
    // OFF means stop sharing if the Safety page leaves the foreground.
    // ON only permits the already user-started, expiring foreground service.
    val latestBackground by rememberUpdatedState(backgroundEnabled)
    val latestSessionId by rememberUpdatedState(location?.session?.id.orEmpty())
    val latestSessionActive by rememberUpdatedState(location?.session?.active == true)
    DisposableEffect(verifiedUid, lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP && !latestBackground && latestSessionActive) {
                val activeId = latestSessionId
                SafetyLocationService.stop(context)
                if (activeId.isNotBlank()) SafetyLocationRepository.stop(verifiedUid, activeId)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    DisposableEffect(verifiedUid) {
        onDispose {
            generation++; locationGeneration++
            if (!latestBackground && latestSessionId.isNotBlank()) {
                SafetyLocationService.stop(context)
                SafetyLocationRepository.stop(verifiedUid, latestSessionId)
            }
        }
    }
    SafetyUi(
        gu = gu, targetMemberId = memberId, rows = records, busy = busy, loading = loading,
        failed = failed, truncated = truncated, notice = notice, pushEnabled = pushEnabled,
        sosStatus = sosStatus,
        onTargetChange = { memberId = it.filter(Char::isDigit).take(8) },
        onInvite = { mode ->
            val target = memberId
            mutate { done -> SafetyRepository.invite(verifiedUid, target, mode) { ok ->
                if (ok) memberId = ""
                done(ok)
            } }
        },
        onDecide = { row, accepted -> mutate { done ->
            SafetyRepository.decide(verifiedUid, row.id, accepted, done)
        } },
        onRevoke = { row -> mutate { done ->
            viewed = viewed - row.id
            if (selectedLiveView?.first == row.id) selectedLiveView = null
            SafetyRepository.revoke(verifiedUid, row.id, done)
        } },
        onSignal = { signalConfirmation = it },
        onAcknowledgeSos = { row ->
            val sosAt = row.signalAtMs
            if (sosAt != null) mutate { done ->
                SafetyRepository.acknowledgeSos(verifiedUid, row.memberId, sosAt, done)
            }
        },
        onRefresh = ::refresh,
        onPushEnable = {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
                PackageManager.PERMISSION_GRANTED) {
                notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else mutate { done -> SafetyRepository.pushOptIn(verifiedUid, true, done) }
        },
        onPushDisable = { mutate { done -> SafetyRepository.pushOptIn(verifiedUid, false, done) } },
        onBack = onBack, onHome = onHome,
        location = location, locationBusy = locationBusy, locationLoading = locationLoading,
        locationNotice = locationNotice, viewed = viewed,
        accountKey = verifiedUid, selectedLiveViewId = selectedLiveView?.first.orEmpty(),
        onStopLiveView = { selectedLiveView = null; viewed = emptyMap() },
        familyMapOpen = familyMapOpen,
        onFamilyMapModeChange = { familyMapOpen = it; viewed = emptyMap() },
        backgroundEnabled = backgroundEnabled,
        geofenceMonitoring = geofenceMonitoring,
        onBackgroundEnabled = { enabled ->
            backgroundEnabled = enabled
            safetySettings.edit().putBoolean("background_$verifiedUid",enabled).apply()
        },
        onGeofenceMonitoring = { enabled ->
            if (!enabled) {
                geofenceMonitoring = false
                safetySettings.edit().putBoolean("geofence_$verifiedUid",false).apply()
                SafetyGeofenceManager.unregister(context)
            } else if (SafetyGeofenceManager.hasBackgroundPermission(context)) {
                geofenceMonitoring = true
                safetySettings.edit().putBoolean("geofence_$verifiedUid",true).apply()
            } else {
                geofenceMonitoring = false
                locationNotice = bilingual(gu,
                    "To enable OS geofences, grant precise and 'Allow all the time' location access in Android Settings, then enable this switch again.",
                    "OS સુરક્ષા સીમા માટે Android ગોઠવણોમાં ચોક્કસ તથા 'હંમેશા મંજૂર' સ્થાન પરવાનગી આપો, પછી આ સ્વિચ ફરી ચાલુ કરો.")
                runCatching { context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.parse("package:${context.packageName}"))) }
            }
        },
        onOpenMemberDetails = { row ->
            selectedMember = row
            selectedJourney = null
            journeyLoading = false
            loadMemberJourney(row)
        },
        onStartLocation = { minutes, precision, speedLimit ->
            requestLocationDisclosure = Triple(minutes, precision, speedLimit) },
        onExpectedRoute = { points,radius ->
            val active=location?.session
            if(active?.active==true && active.id.isNotBlank()) locationMutation { done ->
                SafetyLocationRepository.configureRoute(verifiedUid,active.id,points,radius,done)
            }
        },
        onResumeLocation = {
            val session=location?.session
            val fine=ContextCompat.checkSelfPermission(context,Manifest.permission.ACCESS_FINE_LOCATION)==
                PackageManager.PERMISSION_GRANTED
            val coarse=ContextCompat.checkSelfPermission(context,Manifest.permission.ACCESS_COARSE_LOCATION)==
                PackageManager.PERMISSION_GRANTED
            if (session?.active==true && session.id.isNotBlank() &&
                session.expiresAtMs>System.currentTimeMillis() && (fine || coarse) &&
                FirebaseAuth.getInstance().currentUser?.uid==verifiedUid) {
                val intent=Intent(context,SafetyLocationService::class.java).apply {
                    action=SafetyLocationService.ACTION_START
                    putExtra(SafetyLocationService.EXTRA_OWNER,verifiedUid)
                    putExtra(SafetyLocationService.EXTRA_SESSION,session.id)
                    putExtra(SafetyLocationService.EXTRA_EXPIRES,session.expiresAtMs)
                }
                val started=runCatching { ContextCompat.startForegroundService(context,intent) }.isSuccess
                locationNotice=bilingual(gu,
                    if (started) "GPS service restart requested. Check the persistent notification."
                    else "Cannot resume GPS. Verify permissions and device restrictions.",
                    if (started) "GPS સેવા ફરી શરૂ કરવાની વિનંતી થઈ. સૂચના તપાસો."
                    else "GPS ફરી શરૂ થઈ શક્યું નહીં. પરવાનગીઓ તપાસો.")
            } else locationNotice=bilingual(gu,"No eligible session or location permission.",
                "યોગ્ય સત્ર અથવા સ્થાન પરવાનગી ઉપલબ્ધ નથી.")
        },
        onStopLocation = {
            val session = location?.session
            SafetyLocationService.stop(context) // Stop local GPS immediately even if offline.
            viewed = emptyMap()
            if (session?.id?.isNotBlank() == true) locationMutation { done ->
                SafetyLocationRepository.stop(verifiedUid, session.id, done)
            }
        },
        onRefreshLocation = ::refreshLocation,
        onViewLocation = { row ->
            if (selectedLiveView?.first != row.id) viewed = emptyMap()
            selectedLiveView = row.id to row.memberId
            if (!locationBusy && FirebaseAuth.getInstance().currentUser?.uid == verifiedUid) {
                locationBusy = true
                SafetyLocationRepository.view(verifiedUid, row.memberId) { point ->
                    if (FirebaseAuth.getInstance().currentUser?.uid == verifiedUid) {
                        locationBusy = false
                        viewed = if (point != null) viewed + (row.id to point) else viewed - row.id
                        locationNotice = if (point == null) bilingual(gu,
                            "No fresh shared location or consent is available.",
                            "નવું શેર કરેલું સ્થાન અથવા મંજૂરી ઉપલબ્ધ નથી.") else ""
                    }
                }
            }
        },
        onOpenMap = ::launchMap,
        onSavePlace = { name, address, point, radius -> locationMutation { done ->
            SafetyLocationRepository.savePlace(verifiedUid, name, address, point, radius, done)
        } },
        onUpdatePlace = { place, name, address, point, radius -> locationMutation { done ->
            SafetyLocationRepository.updatePlace(verifiedUid, place.id, name, address, point, radius, done)
        } },
        onDeletePlace = { place -> locationMutation { done ->
            SafetyLocationRepository.deletePlace(verifiedUid, place.id, done)
        } },
        onClearHistory = { confirmHistoryDeletion = true },
        onMoreHistory = {
            val current = location
            val oldest = current?.history?.lastOrNull()?.point?.atMs
            if (!locationBusy && current != null && current.historyLimited && oldest != null) {
                locationBusy = true
                SafetyLocationRepository.loadOlder(verifiedUid, oldest) { page ->
                    if (FirebaseAuth.getInstance().currentUser?.uid == verifiedUid) {
                        locationBusy = false
                        if (page == null) locationNotice = bilingual(gu,
                            "Unable to load older points.", "જૂની નોંધો લોડ કરી શકાઈ નથી.")
                        else {
                            val known = current.history.map { it.point.atMs }.toSet()
                            location = current.copy(history = current.history +
                                page.history.filter { it.point.atMs !in known },
                                historyLimited = page.nextBeforeAtMs != null)
                        }
                    }
                }
            }
        }
    )
    selectedMember?.let { row ->
        SafetyMemberDetailsUi(
            gu = gu, memberId = row.memberId, mode = row.mode,
            journey = selectedJourney, loading = journeyLoading,
            onRefresh = { if (!journeyLoading) loadMemberJourney(row) },
            onMore = { if (!journeyLoading) loadMemberJourney(row, older = true) },
            onClose = { selectedMember = null; selectedJourney = null; journeyLoading = false }
        )
    }
    requestLocationDisclosure?.let { (minutes, precision, speedLimit) ->
        SafetyLocationSharingConsentUi(
            gu = gu, minutes = minutes, precision = precision, speedLimit = speedLimit,
            onDismiss = { requestLocationDisclosure = null },
            onConfirm = {
                val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
                    PackageManager.PERMISSION_GRANTED
                val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
                    PackageManager.PERMISSION_GRANTED
                if (fine || coarse) {
                    requestLocationDisclosure = null
                    beginWithAlertPermission(minutes, precision, speedLimit)
                } else locationPermission.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION))
            }
        )
    }
    if (confirmHistoryDeletion) {
        SafetyDeleteHistoryUi(gu = gu,
            onDismiss = { confirmHistoryDeletion = false },
            onConfirm = {
                confirmHistoryDeletion = false
                locationMutation { done ->
                    fun deleteNext(remaining: Int) {
                        SafetyLocationRepository.clear(verifiedUid) { ok, more ->
                            if (ok && more && remaining > 1) deleteNext(remaining - 1)
                            else done(ok && !more)
                        }
                    }
                    deleteNext(20)
                }
            }
        )
    }
    fun findFreshSosLocation(): SafetyLocationRepository.Position? {
        val now = System.currentTimeMillis()
        val cached = location?.session?.last
        if (cached != null && now - cached.atMs in 0L..120000L &&
            cached.accuracyMeters in 0.0..1000.0) return cached
        val permitted = listOf(Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION).any {
                ContextCompat.checkSelfPermission(context,it) == PackageManager.PERMISSION_GRANTED }
        if (!permitted) return null
        val manager = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        return listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
            .mapNotNull { provider -> runCatching { manager.getLastKnownLocation(provider) }.getOrNull() }
            .filter { it.hasAccuracy() && it.accuracy in 0f..1000f &&
                now - it.time in 0L..120000L }
            .maxByOrNull { it.time }
            ?.let { SafetyLocationRepository.Position(it.latitude,it.longitude,
                it.accuracy.toDouble(),it.time) }
    }
    signalConfirmation?.let { kind ->
        SafetySignalConfirmationUi(gu = gu, kind = kind, busy = busy,
            onDismiss = { signalConfirmation = null },
            onConfirm = {
                signalConfirmation = null
                val fix = if (kind == "SOS") findFreshSosLocation() else null
                mutate { done -> SafetyRepository.signal(verifiedUid, kind, fix, done) }
            }
        )
    }

}
