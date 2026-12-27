package com.kutchmuslim.enterprise.features.admin

import androidx.compose.runtime.*
import com.kutchmuslim.enterprise.features.shared.isGujarati

/** Coordinator only; all presentation and backend operations are separate. */
@Composable
fun KmcAdminDeskScreen(verifiedUid: String, onBack: () -> Unit, onHome: () -> Unit) {
    val gu = isGujarati()
    var scope by remember(verifiedUid) { mutableStateOf<AdminDeskRepository.Assignment?>(null) }
    val rows = remember(verifiedUid) { mutableStateListOf<AdminDeskRepository.Assignment>() }
    var cursor by remember(verifiedUid) { mutableStateOf<String?>(null) }
    var loading by remember(verifiedUid) { mutableStateOf(false) }
    var error by remember(verifiedUid) { mutableStateOf(false) }
    var hasLoaded by remember(verifiedUid) { mutableStateOf(false) }
    var generation by remember(verifiedUid) { mutableIntStateOf(0) }

    fun load(refresh: Boolean) {
        if (loading && !refresh) return
        if (refresh) {
            generation++
            rows.clear()
            cursor = null
            scope = null
            hasLoaded = false
        }
        val currentGeneration = ++generation
        loading = true
        error = false
        AdminDeskRepository.load(verifiedUid, cursor) { page, success ->
            if (currentGeneration == generation) {
                loading = false
                hasLoaded = true
                error = !success || page == null
                if (page != null) {
                    scope = page.scope
                    val seen = rows.map { it.memberId }.toMutableSet()
                    rows.addAll(page.rows.filter { seen.add(it.memberId) })
                    cursor = page.cursor
                }
            }
        }
    }
    var managementOpen by remember(verifiedUid) { mutableStateOf(false) }
    if (managementOpen && scope != null && scope?.role != "subadmin") {
        KmcAdminRoleScreen(verifiedUid, requireNotNull(scope), rows.toList(),
            onBack = { managementOpen = false }, onHome = onHome)
        return
    }
    LaunchedEffect(verifiedUid, managementOpen) { if (!managementOpen) load(true) }
    AdminDeskUi(gu, scope, rows, loading, error, hasLoaded, cursor != null,
        onReload = { load(true) }, onMore = { load(false) },
        onManage = { managementOpen = true }, onBack = onBack, onHome = onHome)
}
