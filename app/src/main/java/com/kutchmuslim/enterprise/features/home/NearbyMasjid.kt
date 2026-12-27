
package com.kutchmuslim.enterprise.features.home

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldPath
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.functions.FirebaseFunctions
import com.google.firebase.functions.FirebaseFunctionsException
import com.kutchmuslim.enterprise.features.religious.coordinates
import com.kutchmuslim.enterprise.features.religious.distanceMeters
import com.kutchmuslim.enterprise.features.religious.nextPrayer
import com.kutchmuslim.enterprise.features.religious.prayerLabel
import com.kutchmuslim.enterprise.features.shared.PublicRecord
import com.kutchmuslim.enterprise.features.shared.localizedFirst
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Calendar
import java.util.Locale

private const val HOME_MASJID_MAX_ROWS = 2000
private const val HOME_MASJID_FIRESTORE_PAGE = 100L

/** Process cache; Firestore also retains its disk cache for offline reads. */
private object NearbyMasjidCache {
    // Avoid re-attempting a staging-only callable on every Home visit before deployment.
    var geoUnavailableUntil: Long = 0L
    var accountUid: String? = null
    var timestamp: Long = 0L
    var rows: List<PublicRecord> = emptyList()
}

/** Read every paginated, approved page. Authorization failures are never downgraded. */
private suspend fun loadMasjidsV2(): List<PublicRecord> {
    val functions = FirebaseFunctions.getInstance("asia-south1")
    val collected = LinkedHashMap<String, PublicRecord>()
    val seenCursors = HashSet<String>()
    var cursor = ""
    while (true) {
        if (!seenCursors.add(cursor)) error("Repeated Masjid page cursor")
        val payload = functions.getHttpsCallable("listCommunityInstitutionsV2")
            .call(mapOf("category" to "masjids", "cursor" to cursor, "limit" to 30))
            .await().data as? Map<*, *> ?: error("Invalid Masjid service response")
        val items = payload["records"] as? List<*>
            ?: error("Masjid service did not return records")
        items.forEach { item ->
            val fields = item as? Map<*, *> ?: return@forEach
            val id = fields["id"] as? String ?: return@forEach
            val values = fields.entries.mapNotNull { (key, value) ->
                if (key is String) key to value else null
            }.toMap()
            collected[id] = PublicRecord(id, values)
        }
        if (collected.size > HOME_MASJID_MAX_ROWS) {
            error("Masjid directory exceeds Home loading limit")
        }
        cursor = (payload["cursor"] as? String)?.takeIf(String::isNotBlank) ?: break
    }
    return collected.values.toList()
}

/** Server-side indexed nearby lookup. Uses only an ephemeral location parameter. */
private suspend fun loadNearbyMasjidsV3(location: Location): List<PublicRecord> {
    val payload = FirebaseFunctions.getInstance("asia-south1")
        .getHttpsCallable("listNearbyMasjidsV3")
        .call(mapOf("latitude" to location.latitude, "longitude" to location.longitude))
        .await().data as? Map<*, *> ?: error("Invalid nearby Masjid response")
    val records = payload["records"] as? List<*>
        ?: error("Nearby Masjid service did not return records")
    return records.mapNotNull { raw ->
        val item = raw as? Map<*, *> ?: return@mapNotNull null
        val id = item["id"] as? String ?: return@mapNotNull null
        val fields = item.entries.mapNotNull { (key, value) ->
            (key as? String)?.let { it to value }
        }.toMap()
        PublicRecord(id, fields)
    }
}

/** Same collection as the finalized Flutter app; used only if security rules allow it. */
private suspend fun loadMasjidsFromFlutterCollection(): List<PublicRecord> {
    val db = FirebaseFirestore.getInstance()
    var lastId: String? = null
    val result = ArrayList<PublicRecord>()
    while (true) {
        var query: Query = db.collection("masjids")
            .orderBy(FieldPath.documentId())
            .limit(HOME_MASJID_FIRESTORE_PAGE)
        lastId?.let { query = query.startAfter(it) }
        val batch = query.get().await()
        if (batch.documents.isEmpty()) break
        for (doc in batch.documents) {
            val record = PublicRecord(doc.id, doc.data.orEmpty())
            if (record.isPublic()) result.add(record)
        }
        if (result.size > HOME_MASJID_MAX_ROWS) {
            error("Masjid directory exceeds Home loading limit")
        }
        if (batch.size() < HOME_MASJID_FIRESTORE_PAGE) break
        lastId = batch.documents.last().id
    }
    return result
}

private suspend fun loadHomeMasjids(
    context: Context,
    force: Boolean,
    location: Location?,
    onCached: (List<PublicRecord>) -> Unit
): List<PublicRecord> {
    val accountUid = FirebaseAuth.getInstance().currentUser?.uid ?: error("Sign in required")
    val cache = NearbyMasjidCache
    if (cache.accountUid != accountUid) {
        cache.accountUid = accountUid
        cache.timestamp = 0L
        cache.rows = emptyList()
    }

    // Persistent cache is account-scoped and compact. Show it BEFORE asking the network.
    val saved = if (cache.rows.isNotEmpty()) {
        HomeOfflineCache.Saved(cache.rows, cache.timestamp)
    } else {
        HomeOfflineCache.readMasjids(context, accountUid)
    }
    if (saved != null && saved.value.isNotEmpty()) {
        cache.rows = saved.value
        cache.timestamp = saved.savedAt
        onCached(saved.value)
        if (location == null && !force && saved.isFresh(HomeOfflineCache.MASJIDS_FRESH_MS)) {
            return saved.value
        }
    }
    // Do not start downloading thousands of records while GPS is unresolved.
    if (location == null) return saved?.value.orEmpty()

    val indexed = try {
        if (!force && System.currentTimeMillis() < cache.geoUnavailableUntil) emptyList()
        else loadNearbyMasjidsV3(location)
    } catch (failure: CancellationException) {
        throw failure
    } catch (failure: Exception) {
        val code = (failure as? FirebaseFunctionsException)?.code
        if (code !in setOf(
                FirebaseFunctionsException.Code.NOT_FOUND,
                FirebaseFunctionsException.Code.UNIMPLEMENTED,
                FirebaseFunctionsException.Code.FAILED_PRECONDITION
            )) {
            // On network loss do not fall back to a full collection scan.
            if (saved != null) return saved.value
            throw failure
        }
        cache.geoUnavailableUntil = System.currentTimeMillis() + 12L * 60 * 60 * 1000
        emptyList()
    }
    if (indexed.isNotEmpty()) {
        val safe = HomeOfflineCache.compactMasjids(indexed)
        cache.rows = safe
        cache.timestamp = System.currentTimeMillis()
        HomeOfflineCache.saveMasjids(context, accountUid, safe)
        return safe
    }
    if (saved != null && !force && saved.isFresh(HomeOfflineCache.MASJIDS_FRESH_MS)) {
        return saved.value
    }

    val directory = try {
        loadMasjidsV2()
    } catch (failure: Exception) {
        if (failure is CancellationException) throw failure
        val code = (failure as? FirebaseFunctionsException)?.code
        // Only a missing/unready V2 endpoint justifies trying the old collection.
        // Network outages must not trigger another expensive full-directory scan.
        if (code !in setOf(
                FirebaseFunctionsException.Code.NOT_FOUND,
                FirebaseFunctionsException.Code.UNIMPLEMENTED,
                FirebaseFunctionsException.Code.FAILED_PRECONDITION
            )
        ) {
            if (code == FirebaseFunctionsException.Code.UNAVAILABLE ||
                code == FirebaseFunctionsException.Code.DEADLINE_EXCEEDED
            ) {
                if (saved != null) return saved.value
            }
            throw failure
        }
        emptyList()
    }
    val result = if (directory.isNotEmpty()) directory else {
        try {
            loadMasjidsFromFlutterCollection()
        } catch (oldFailure: Exception) {
            if (oldFailure is CancellationException) throw oldFailure
            if (saved != null) return saved.value
            throw oldFailure
        }
    }
    if (FirebaseAuth.getInstance().currentUser?.uid != accountUid) {
        error("Signed-in account changed while loading Masjids")
    }
    val safeResult = HomeOfflineCache.compactMasjids(result)
    if (safeResult.isNotEmpty()) {
        cache.rows = safeResult
        cache.timestamp = System.currentTimeMillis()
        HomeOfflineCache.saveMasjids(context, accountUid, safeResult)
    }
    return safeResult
}

/** Last recent location is kept only in this process (never persisted to disk). */
private object NearbyLastPosition {
    var last: Location? = null
}

/** Compact Nearby Masjid area; keeps the finalized Home layout unchanged. */
@Composable
internal fun NearbyMasjid(gu: Boolean, refreshToken: Int, onDirectory: () -> Unit, localOnly: Boolean = false) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val locationClient = remember(context) {
        LocationServices.getFusedLocationProviderClient(context)
    }
    fun hasPermission() = listOf(
        Manifest.permission.ACCESS_COARSE_LOCATION,
        Manifest.permission.ACCESS_FINE_LOCATION
    ).any { ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED }

    var allowed by remember { mutableStateOf(hasPermission()) }
    var resumed by remember(lifecycle) {
        mutableStateOf(lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
    }
    var position by remember {
        mutableStateOf(NearbyLastPosition.last?.takeIf {
            System.currentTimeMillis() - it.time in 0..(2 * 60 * 60_000L)
        })
    }
    var masjids by remember { mutableStateOf<List<PublicRecord>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var locating by remember { mutableStateOf(false) }
    var issue by remember { mutableStateOf<String?>(null) }
    var retry by remember { mutableIntStateOf(0) }
    var lastMasjidLoadKey by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var lastLocationLoadKey by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var clock by remember { mutableStateOf(Calendar.getInstance()) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        allowed = hasPermission()
        retry++
    }
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, _ ->
            resumed = lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
            allowed = hasPermission()
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(allowed, refreshToken, retry,
        position?.latitude?.times(100)?.toInt(), position?.longitude?.times(100)?.toInt()) {
        if (!allowed) return@LaunchedEffect
        val key = refreshToken to retry
        val forceReload = lastMasjidLoadKey != null && lastMasjidLoadKey != key
        lastMasjidLoadKey = key
        loading = masjids.isEmpty()
        issue = null
        try {
            if (localOnly) {
                val uid = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid.orEmpty()
                masjids = if (uid.isBlank()) emptyList() else
                    com.kutchmuslim.enterprise.features.religious.InstitutionDirectoryCache(context, uid).rows("masjids").orEmpty()
                if (com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid != uid) masjids = emptyList()
            } else masjids = loadHomeMasjids(context, force = forceReload, location = position) { saved ->
                // Show saved directory while a stale cache refreshes in the background.
                masjids = saved
                loading = false
            }
            if (masjids.isEmpty()) issue = "No approved Masjid records"
        } catch (failure: CancellationException) {
            throw failure
        } catch (failure: Exception) {
            issue = failure.localizedMessage ?: "Unable to fetch Masjids"
            // Keep previously displayed approved records if refresh fails.
        } finally {
            loading = false
        }
    }

    // Use a recent position first; do not block Home on high-accuracy GPS requests.
    LaunchedEffect(allowed, resumed, refreshToken, retry) {
        if (!allowed || !resumed) return@LaunchedEffect
        val key = refreshToken to retry
        val forceLocation = lastLocationLoadKey != null && lastLocationLoadKey != key
        lastLocationLoadKey = key
        var needsForcedLocation = forceLocation
        do {
            locating = position == null
            val cancellation = CancellationTokenSource()
            try {
                val cached = runCatching { locationClient.lastLocation.await() }.getOrNull()
                if (cached != null && System.currentTimeMillis() - cached.time in 0..(2 * 60 * 60_000L)) {
                    position = cached
                    NearbyLastPosition.last = cached
                }
                if (!localOnly && (cached == null || System.currentTimeMillis() - cached.time > 10 * 60_000L ||
                    needsForcedLocation)
                ) {
                    val fresh = withTimeoutOrNull(6_000L) {
                        locationClient.getCurrentLocation(
                            Priority.PRIORITY_BALANCED_POWER_ACCURACY,
                            cancellation.token
                        ).await()
                    }
                    if (fresh != null) {
                        position = fresh
                        NearbyLastPosition.last = fresh
                    }
                }
                if (position == null) issue = "Enable device location to find nearby Masjid"
            } catch (failure: SecurityException) {
                allowed = hasPermission()
                issue = "Location permission unavailable"
            } catch (failure: CancellationException) {
                throw failure
            } catch (failure: Exception) {
                if (position == null) issue = failure.localizedMessage ?: "Location unavailable"
            } finally {
                cancellation.cancel()
                locating = false
            }
            needsForcedLocation = false
            delay(600_000L)
        } while (resumed && allowed)
    }

    LaunchedEffect(Unit) {
        while (true) {
            clock = Calendar.getInstance()
            delay(60_000L)
        }
    }

    val nearest = remember(position, masjids) {
        position?.let { user ->
            masjids.mapNotNull { masjid ->
                coordinates(masjid)?.let { (lat, lon) ->
                    masjid to distanceMeters(user.latitude, user.longitude, lat, lon)
                }
            }.minByOrNull { it.second }
        }
    }
    val distanceText = nearest?.second?.let { meters ->
        if (meters < 1000) "${meters.toInt()}m"
        else String.format(Locale.US, "%.1fkm", meters / 1000.0)
    }
    val nearbyName = nearest?.first?.localizedFirst(
        if (gu) "gu" else "en", "name", "masjidName"
    )
    val upcomingPrayerText = nearest?.first?.let { nextPrayer(it, clock) }
        ?.let { prayerLabel(it.first, gu) + " " + it.second }

    NearbyMasjidUi(
        gu = gu,
        allowed = allowed,
        loading = loading || (allowed && locating && nearest == null),
        issue = issue != null,
        name = nearbyName,
        distanceText = distanceText,
        prayerText = upcomingPrayerText,
        onClick = {
            when {
                localOnly -> onDirectory()
                !allowed -> permissionLauncher.launch(
                    arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION)
                )
                nearest != null -> {
                    val coordinates = coordinates(nearest.first)
                    if (coordinates == null) {
                        onDirectory()
                    } else {
                        val uri = Uri.parse(
                            "https://www.google.com/maps/dir/?api=1&destination=${coordinates.first},${coordinates.second}"
                        )
                        val opened = runCatching {
                            context.startActivity(Intent(Intent.ACTION_VIEW, uri))
                        }.isSuccess
                        if (!opened) onDirectory()
                    }
                }
                else -> retry++
            }
        }
    )
}
