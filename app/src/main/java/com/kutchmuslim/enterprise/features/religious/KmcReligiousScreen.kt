package com.kutchmuslim.enterprise.features.religious

import android.Manifest
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import com.kutchmuslim.enterprise.features.shared.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.withContext

/** Directory coordination only; network, cache, ranking, location and UI are separate. */
@Composable
fun KmcReligiousScreen(uid: String, onBack: () -> Unit, onHome: () -> Unit,
    cachedReadOnly: Boolean = false, stillAllowed: () -> Boolean = { true }) {
    val gu = isGujarati()
    val context = LocalContext.current
    val repository = remember(uid, context) { InstitutionDirectoryRepository(context.applicationContext, uid) }
    var totals by remember(uid) { mutableStateOf<List<Long>?>(null) }
    var totalsError by remember(uid) { mutableStateOf(false) }
    var cachedTotals by remember(uid) { mutableStateOf(false) }
    var refresh by remember(uid) { mutableIntStateOf(0) }
    var tab by remember(uid) { mutableIntStateOf(0) }
    var taluka by remember(uid) { mutableStateOf("") }
    var village by remember(uid) { mutableStateOf("") }
    var search by remember(uid) { mutableStateOf("") }
    val pages = remember(uid) { mutableStateMapOf<Int, InstitutionSnapshot>() }
    var selectedId by remember(uid) { mutableStateOf<String?>(null) }
    var editing by remember(uid) { mutableStateOf<PublicRecord?>(null) }
    var editorOpen by remember(uid) { mutableStateOf(false) }
    var notice by remember(uid) { mutableStateOf("") }
    var origin by remember(uid) { mutableStateOf<Pair<Double, Double>?>(null) }
    var locationRefresh by remember(uid) { mutableIntStateOf(0) }
    var locating by remember(uid) { mutableStateOf(false) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { locationRefresh++ }
    fun requestLocation() {
        if (!stillAllowed()) return
        if (InstitutionDirectoryLocation.permitted(context)) locationRefresh++
        else permission.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
    }
    LaunchedEffect(uid, locationRefresh, cachedReadOnly) {
        if (!stillAllowed()) return@LaunchedEffect
        if (!InstitutionDirectoryLocation.permitted(context)) { origin = null; return@LaunchedEffect }
        locating = true
        try { InstitutionDirectoryLocation.update(context) { origin = it } }
        finally { locating = false }
    }
    LaunchedEffect(uid, refresh, cachedReadOnly) {
        if (!stillAllowed()) return@LaunchedEffect
        if (!cachedReadOnly && refresh > 0) InstitutionDirectoryMemory.invalidate(uid)
        coroutineScope {
            // Each tab hydrates independently; GPS never blocks a directory fetch.
            institutionCategories.indices.forEach { index ->
                launch {
                    repository.sync(institutionCategories[index], force = refresh > 0, cachedReadOnly = cachedReadOnly) { snapshot ->
                        if (!stillAllowed()) return@sync
                        // Keep currently visible live rows while the same complete snapshot refreshes,
                        // but never preserve private contact data in an offline/error response.
                        val old = pages[index]
                        if (snapshot.cached && snapshot.loading && old?.complete == true && !old.cached) {
                            pages[index] = old.copy(loading = true)
                        } else pages[index] = snapshot
                        if (tab == index && snapshot.complete && !snapshot.loading && selectedId != null && snapshot.rows.none { it.id == selectedId }) selectedId = null
                        if (snapshot.error == "INSTITUTION_ACCESS_DENIED" && tab == index) {
                            selectedId = null; editing = null; editorOpen = false
                        }
                    }
                }
            }
            launch { repository.totals(force = refresh > 0, cachedReadOnly = cachedReadOnly) { counts, failed, cached ->
                if (stillAllowed()) { totals = counts; totalsError = failed; cachedTotals = cached }
            } }
        }
    }
    // A restored connection retries an offline snapshot without requiring a second screen visit.
    LaunchedEffect(uid, repository, cachedReadOnly) {
        if (cachedReadOnly || !stillAllowed()) return@LaunchedEffect
        var wasOffline = false
        InstitutionDirectoryConnectivity.observe(context.applicationContext).collect { online ->
            if (!online) wasOffline = true
            else if (wasOffline) { wasOffline = false; refresh++ }
        }
    }
    val collection = institutionCategories[tab]
    val page = pages[tab] ?: InstitutionSnapshot()
    val rows = page.rows
    val ranked by produceState(emptyList<InstitutionListItem>(), uid, tab, rows, origin) {
        value = withContext(Dispatchers.Default) { rankInstitutions(rows, origin) }
    }
    // Exclude old-tab/old-snapshot records while the asynchronous ranking catches up.
    val byId = remember(rows) { rows.associateBy { it.id } }
    val distances = remember(ranked, byId, origin) { if (origin == null) emptyMap() else ranked.filter { byId[it.record.id] === it.record }.associate { it.record.id to it.distance } }
    val ordered = remember(ranked, rows, byId) {
        if (ranked.size == rows.size && ranked.all { byId[it.record.id] === it.record }) ranked.map { it.record } else rows
    }
    val shown = remember(ordered, taluka, village, search) { measureDirectoryFilter("institutions", ordered.size) { filterInstitutions(ordered, taluka, village, search) } }
    if (!stillAllowed()) return
    if (editorOpen && !cachedReadOnly) {
        InstitutionEditor(uid, collection, editing, gu, { editorOpen = false }, onHome) {
            editorOpen = false; selectedId = null; editing = null
            notice = bilingual(gu, "Institution saved successfully.", "સંસ્થાની માહિતી સફળતાપૂર્વક સાચવાઈ.")
            refresh++
        }
        return
    }
    fun directions(lat: Double, lon: Double) {
        if (!stillAllowed() || cachedReadOnly) return
        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW,
            Uri.parse("https://www.google.com/maps/dir/?api=1&destination=$lat,$lon"))) }
    }
    val selected = selectedId?.let { byId[it] }
    if (selected != null) {
        InstitutionDetailUi(selected, tab, gu,
            onClose = { selectedId = null },
            onEdit = { if (!cachedReadOnly && stillAllowed()) { editing = selected; editorOpen = true } },
            onDirections = ::directions, readOnly = cachedReadOnly)
        return
    }
    ReligiousDirectoryUi(gu, tab, taluka, village, search, rows, shown, page.loading, page.error,
        statistics = totals, totalsError = totalsError, notice = notice,
        hasMore = !page.complete, onMore = { refresh++ },
        onTabChange = {
            if (tab != it) {
                tab = it; selectedId = null; editorOpen = false; notice = ""
                taluka = ""; village = ""; search = ""
            }
        },
        onTalukaChange = { taluka = it; village = "" },
        onVillageChange = { village = it }, onSearchChange = { search = it },
        onRefresh = { refresh++; locationRefresh++; notice = "" },
        onDetails = { if (stillAllowed()) selectedId = it.id }, onDirections = ::directions,
        onAdd = { if (!cachedReadOnly && stillAllowed()) { editing = null; editorOpen = true } }, onBack = onBack, onHome = onHome,
        distances = distances, locationReady = origin != null && ranked.size == rows.size && ranked.all { byId[it.record.id] === it.record },
        locating = locating, onLocation = ::requestLocation, cached = page.cached, cachedTotals = cachedTotals,
        readOnly = cachedReadOnly)
}
