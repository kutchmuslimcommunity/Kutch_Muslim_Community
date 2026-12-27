package com.kutchmuslim.enterprise.features.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import android.os.SystemClock
import kotlinx.coroutines.flow.first
import com.kutchmuslim.enterprise.app.navigation.HomeScrollRestore
import com.kutchmuslim.enterprise.app.navigation.matches
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.auth.FirebaseAuth
import com.kutchmuslim.enterprise.core.localization.LocalKmcLanguage
import com.kutchmuslim.enterprise.core.common.bilingual.BilingualText

/**
 * Native Home corresponding to the Flutter HomeScreen/MainWrapperScreen.
 * Keeps the service grid order, approved news, cloud statistics, member greeting,
 * Home-only language menu and prominent Safety shortcut.
 */
@Composable
internal fun KmcHomeScreen(
    verifiedUid: String,
    onLanguageChange: (String) -> Unit,
    onProfile: () -> Unit,
    onCareerDirectory: () -> Unit,
    onMatrimonialDirectory: () -> Unit,
    onFeature: (String) -> Unit,
    onSignOut: () -> Unit,
    onHomeDrawn: () -> Unit = {},
    homeScrollState: LazyListState? = null,
    homeRestore: HomeScrollRestore? = null,
    homeActive: Boolean = true,
    cachedOnly: Boolean = false,
    offlineNumbers: CommunityNumbers? = null,
    onOfflineRetry: () -> Unit = {}
) {
    val localScrollState = remember(verifiedUid) { LazyListState() }
    val scrollState = homeScrollState ?: localScrollState
    val gu = LocalKmcLanguage.current == "gu"
    val t: (String, String) -> String = { en, guText -> localized(gu, en, guText) }
    val context = LocalContext.current.applicationContext
    val repository = remember(verifiedUid, context, cachedOnly) {
        if (cachedOnly) null else HomeRepository(context = context)
    }
    val sessionValid = FirebaseAuth.getInstance().currentUser?.uid == verifiedUid
    val view = LocalView.current
    val drawRecorded = remember(verifiedUid) { booleanArrayOf(false) }
    val latestDrawCallback by rememberUpdatedState(onHomeDrawn)

    var firstNameRecord by remember(verifiedUid) { mutableStateOf(BilingualText.fromInput("")) }
    var surnameRecord by remember(verifiedUid) { mutableStateOf(BilingualText.fromInput("")) }
    val name = firstNameRecord.display(if (gu) "gu" else "en")
    val surname = surnameRecord.display(if (gu) "gu" else "en")
    var updates by remember(verifiedUid) { mutableStateOf<List<HomeUpdate>>(emptyList()) }
    var newsLoading by remember(verifiedUid) { mutableStateOf(true) }
    var newsCached by remember(verifiedUid) { mutableStateOf(false) }
    var newsError by remember(verifiedUid) { mutableStateOf<String?>(null) }
    var stats by remember(verifiedUid) { mutableStateOf<CommunityNumbers?>(null) }
    var statsFilter by remember(verifiedUid) { mutableStateOf<CommunityFilters?>(null) }
    var statsLoading by remember(verifiedUid) { mutableStateOf(true) }
    var statsRequestGeneration by remember(verifiedUid) { mutableIntStateOf(0) }
    var statsError by remember(verifiedUid) { mutableStateOf<String?>(null) }
    var filters by remember(verifiedUid) { mutableStateOf(CommunityFilters()) }
    var filtersOpen by remember { mutableStateOf(false) }
    var reload by remember { mutableIntStateOf(0) }
    var lastStatsRefreshToken by remember(verifiedUid) { mutableIntStateOf(-1) }
    var selectedUpdate by remember(verifiedUid) { mutableStateOf<HomeUpdate?>(null) }
    var notice by remember { mutableStateOf<String?>(null) }
    var logoutConfirm by remember { mutableStateOf(false) }
    var menuOpen by remember { mutableStateOf(false) }

    // Owner-only greeting from the existing Firestore disk cache. No listener in lease mode.
    LaunchedEffect(verifiedUid, cachedOnly, sessionValid) {
        if (cachedOnly && sessionValid) {
            val saved = com.kutchmuslim.enterprise.features.profile.MemberProfileFirebaseDataSource
                .readOwnCachedProfile(verifiedUid)
            if (FirebaseAuth.getInstance().currentUser?.uid == verifiedUid && saved != null) {
                firstNameRecord = BilingualText.fromDocument(saved, "name")
                surnameRecord = BilingualText.fromDocument(saved, "surname")
            }
        }
    }

    LaunchedEffect(verifiedUid, cachedOnly, sessionValid) {
        if (cachedOnly && sessionValid) {
            newsLoading = true
            val saved = HomeRepository(context).readCachedApprovedNews(verifiedUid)
            if (FirebaseAuth.getInstance().currentUser?.uid != verifiedUid) return@LaunchedEffect
            updates = saved.orEmpty()
            newsLoading = false
            newsCached = true
            newsError = if (saved.isNullOrEmpty()) t("No saved updates. Connect to check for news.", "સંગ્રહિત સમાચાર નથી. સમાચાર માટે ઇન્ટરનેટ જોડો.") else null
        }
    }

    // Low-priority, previously visited directory only; never block Home's first frame.
    LaunchedEffect(verifiedUid, sessionValid, cachedOnly) {
        if (sessionValid && !cachedOnly) {
            kotlinx.coroutines.delay(2_000)
            com.kutchmuslim.enterprise.features.shared.OfflineDirectoryLoader.warmMatrimonialIfVisited(verifiedUid)
        }
    }

    fun missing(featureEn: String, featureGu: String = featureEn) {
        notice = t(
            "$featureEn is not yet available in this native Android build.",
            "$featureGu સુવિધા હજી આ નેટિવ એન્ડ્રોઇડ એપમાં ઉપલબ્ધ નથી."
        )
    }

    DisposableEffect(verifiedUid, sessionValid, cachedOnly) {
        if (!sessionValid || repository == null) {
            newsLoading = false
            statsLoading = false
            newsError = if (cachedOnly) null else "Sign in required"
            onDispose { }
        } else {
            var observing = true
            val memberRegistration = repository.observeMember(verifiedUid) { first, last ->
                if (observing) {
                    firstNameRecord = first
                    surnameRecord = last
                }
            }
            val newsRegistration = repository.observeApprovedNews(verifiedUid) { incoming, cached, error ->
                if (!observing) return@observeApprovedNews
                if (incoming != null) {
                    updates = incoming
                    if (selectedUpdate?.id?.let { id -> incoming.none { it.id == id } } == true) {
                        selectedUpdate = null
                    }
                }
                newsCached = cached
                newsLoading = false
                newsError = error
            }
            onDispose {
                observing = false
                memberRegistration.remove()
                newsRegistration.remove()
            }
        }
    }

    LaunchedEffect(verifiedUid, filters, reload, sessionValid, cachedOnly) {
        if (sessionValid && repository != null) {
            val forceRefresh = lastStatsRefreshToken >= 0 && lastStatsRefreshToken != reload
            lastStatsRefreshToken = reload
            statsRequestGeneration += 1
            val activeRequest = statsRequestGeneration
            statsLoading = true
            statsError = null
            // Retain same-filter totals during refresh, never show a different filter's totals.
            if (statsFilter != filters) stats = null
            val requestedFilters = filters
            statsFilter = requestedFilters
            repository.requestStatistics(verifiedUid, requestedFilters, force = forceRefresh) { result, error, refreshing ->
                // Firebase Tasks can complete out of order after a filter change.
                if (statsRequestGeneration == activeRequest && filters == requestedFilters &&
                    FirebaseAuth.getInstance().currentUser?.uid == verifiedUid
                ) {
                    stats = result
                    statsError = error
                    statsLoading = refreshing
                }
            }
        }
    }

    // A returning Home can first measure loading placeholders and then cached content.
    // Reapply the same stable anchor at those readiness transitions only, within 900 ms.
    // A user gesture, active scroll, route departure, or account change cancels adjustment.
    LaunchedEffect(homeRestore, homeActive, newsLoading, statsLoading, sessionValid) {
        val restore = homeRestore ?: return@LaunchedEffect
        if (!homeActive || !sessionValid) { restore.cancel(); return@LaunchedEffect }
        withFrameNanos { }
        if (FirebaseAuth.getInstance().currentUser?.uid != verifiedUid ||
            !restore.canAdjust(SystemClock.elapsedRealtime(), scrollState.isScrollInProgress)) return@LaunchedEffect
        if (!scrollState.matches(restore.bookmark)) {
            scrollState.requestScrollToItem(restore.bookmark.restoreIndex, restore.bookmark.restoreOffset)
        }
    }

    LaunchedEffect(homeRestore, homeActive) {
        val restore = homeRestore ?: return@LaunchedEffect
        if (homeActive) {
            kotlinx.coroutines.withTimeoutOrNull(900L) {
                snapshotFlow { scrollState.isScrollInProgress }.first { it }
                restore.cancel()
            }
        }
    }

    Scaffold(
        modifier = Modifier.drawWithContent {
            drawContent()
            if (sessionValid && (!cachedOnly || offlineNumbers != null) && !drawRecorded[0]) {
                drawRecorded[0] = true
                view.post {
                    if (FirebaseAuth.getInstance().currentUser?.uid == verifiedUid) {
                        latestDrawCallback()
                    }
                }
            }
        },
        containerColor = HomeBg,
        topBar = {
            Surface(shadowElevation = 3.dp, color = HomeBlue) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(57.dp)
                        .background(Brush.horizontalGradient(listOf(HomeDeepBlue, HomeBlue)))
                        .padding(horizontal = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Spacer(modifier = Modifier.width(45.dp))
                    Text(
                        t("Kutch Muslim Community", "કચ્છ મુસ્લિમ સમુદાય"),
                        modifier = Modifier.weight(1f),
                        color = HomeWhite,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        maxLines = 1
                    )
                    Box {
                        IconButton(onClick = { menuOpen = true }) {
                            Text("⋮", fontSize = 27.sp, color = HomeWhite)
                        }
                        DropdownMenu(
                            expanded = menuOpen,
                            onDismissRequest = { menuOpen = false },
                            containerColor = HomeWhite
                        ) {
                            val entries = listOf(
                                Triple("👤", t("Profile", "પ્રોફાઇલ"), "profile"),
                                Triple("⚙️", t("Settings", "સેટિંગ્સ"), "settings"),
                                Triple("🌐", t("ગુજરાતી", "English"), "language"),
                                Triple("🛡️", t("Guarantor", "જામીનદાર"), "guarantor"),
                                Triple("📊", t("Polls", "મતદાન"), "polls"),
                                Triple("📰", t("All Updates", "તમામ સમાચાર"), "updates"),
                                Triple("🔄", t("Refresh", "રિફ્રેશ"), "refresh"),
                                Triple("💬", t("Help & Feedback", "મદદ અને પ્રતિસાદ"), "feedback"),
                                Triple("🚪", t("Logout", "લૉગઆઉટ"), "logout")
                            )
                            entries.forEach { (emoji, label, action) ->
                                DropdownMenuItem(
                                    text = { Text("$emoji  $label", color = HomeInk, fontSize = 14.sp) },
                                    onClick = {
                                        menuOpen = false
                                        when (action) {
                                            "profile" -> onProfile()
                                            "settings" -> onFeature("settings")
                                            "language" -> onLanguageChange(if (gu) "en" else "gu")
                                            "logout" -> logoutConfirm = true
                                            "guarantor" -> missing("Guarantor", "જામીનદાર")
                                            "polls" -> onFeature("polls")
                                            "feedback" -> onFeature("feedback")
                                            "updates" -> onFeature("updates")
                                            "refresh" -> if (cachedOnly) onOfflineRetry() else reload++
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            }
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { onFeature("safety") },
                containerColor = Color(0xFFF64236),
                contentColor = HomeWhite,
                shape = RoundedCornerShape(17.dp),
                icon = { Text("🛡️", fontSize = 23.sp) },
                text = { Text(t("Safety", "સુરક્ષા"), fontWeight = FontWeight.Bold) }
            )
        },
    ) { inner ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(inner).pointerInput(homeRestore) {
                if (homeRestore == null) return@pointerInput
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        if (event.changes.any { it.pressed }) homeRestore.cancel()
                    }
                }
            }.background(
                Brush.verticalGradient(
                    0f to Color(0xFFD4DAF0),
                    0.40f to Color.White,
                    1f to Color.White
                )
            ),
            state = scrollState,
            contentPadding = PaddingValues(start = 14.dp, top = 15.dp, end = 14.dp, bottom = 100.dp)
        ) {
            item(key = "welcome", contentType = "welcome") {
                Column(Modifier.padding(bottom = 16.dp)) {
                    if (cachedOnly) {
                        Text(t("Saved content • Some actions require connection",
                            "સંગ્રહિત માહિતી • કેટલીક ક્રિયા માટે ઇન્ટરનેટ જરૂરી"),
                            color = HomeMuted, fontSize = 12.sp, modifier = Modifier.padding(bottom = 8.dp))
                    }
                    HomeWelcome(gu, name, surname, reload, cachedOnly = cachedOnly) { onFeature("masjid") }
                }
            }
            item(key = "news", contentType = "news") {
                Column(Modifier.padding(bottom = 16.dp)) {
                    HomeNewsSection(gu, updates, newsLoading, newsCached, newsError) {
                        selectedUpdate = it
                    }
                }
            }
            item(key = "statistics", contentType = "statistics") {
                Column(Modifier.padding(bottom = 16.dp)) {
                    HomeStatisticsSection(
                        gu = gu,
                        numbers = if (cachedOnly) offlineNumbers else stats.takeIf { statsFilter == filters && sessionValid },
                        loading = !cachedOnly && (statsLoading || statsFilter != filters),
                        error = if (cachedOnly) {
                            if (offlineNumbers == null) t("No saved statistics. Connect to download them.", "સંગ્રહિત આંકડા નથી. ઇન્ટરનેટ જોડીને મેળવો.")
                            else t("Saved statistics — not live", "સંગ્રહિત આંકડા — વર્તમાન નહીં")
                        } else statsError.takeIf { statsFilter == filters },
                        filters = filters,
                        onFilters = {
                            if (cachedOnly) notice = t("Connect to apply statistics filters.", "આંકડાના ફિલ્ટર માટે ઇન્ટરનેટ જોડો.")
                            else filtersOpen = true
                        },
                        onRetry = { if (cachedOnly) onOfflineRetry() else reload++ }
                    )
                }
            }
            item(key = "feature-heading", contentType = "heading") {
                HomeFeatureHeading(gu, Modifier.padding(bottom = 9.dp))
            }
            itemsIndexed(
                HomeFeatureCatalog.rows,
                key = { _, row -> "features-${row.first().id}" },
                contentType = { _, _ -> "feature-row" }
            ) { index, row ->
                HomeFeatureRow(
                    rowItems = row,
                    gu = gu,
                    modifier = Modifier.padding(bottom = if (index == HomeFeatureCatalog.rows.lastIndex) 0.dp else 9.dp),
                    onClick = { feature ->
                        when (feature.id) {
                            "matrimonial" -> onMatrimonialDirectory()
                            "jobs", "emergency", "assistance", "publish", "family", "masjid", "members" -> onFeature(feature.id)
                            // Financial modules remain deferred until their release milestone.
                            "loans", "donation" -> missing(feature.en, feature.gu)
                            else -> missing(feature.en, feature.gu)
                        }
                    }
                )
            }
        }
    }

    if (filtersOpen) {
        HomeFiltersDialog(gu, filters, onCancel = { filtersOpen = false }) {
            filters = it
            filtersOpen = false
        }
    }
    selectedUpdate?.let { update ->
        AlertDialog(
            onDismissRequest = { selectedUpdate = null },
            containerColor = HomeWhite,
            title = { Text("📰  ${localizedHomeUpdateType(update.type, if (gu) "gu" else "en")}", color = HomeInk, fontSize = 17.sp) },
            text = { Text(update.displayText(if (gu) "gu" else "en"), color = HomeInk, fontSize = 14.sp) },
            confirmButton = {
                TextButton(onClick = { selectedUpdate = null }) {
                    Text(t("Close", "બંધ કરો"), color = HomeBlue)
                }
            }
        )
    }
    notice?.let { text ->
        AlertDialog(
            onDismissRequest = { notice = null },
            containerColor = HomeWhite,
            title = { Text(t("Feature Status", "સુવિધાની સ્થિતિ"), color = HomeInk) },
            text = { Text(text, color = HomeInk) },
            confirmButton = {
                TextButton(onClick = { notice = null }) {
                    Text(t("OK", "બરાબર"), color = HomeBlue)
                }
            }
        )
    }
    if (logoutConfirm) {
        AlertDialog(
            onDismissRequest = { logoutConfirm = false },
            containerColor = HomeWhite,
            title = { Text(t("Logout", "લૉગઆઉટ"), color = HomeInk) },
            text = { Text(t("Are you sure you want to log out?", "શું તમે ખરેખર લૉગઆઉટ કરવા માંગો છો?"), color = HomeInk) },
            confirmButton = {
                TextButton(onClick = { logoutConfirm = false; onSignOut() }) {
                    Text(t("Logout", "લૉગઆઉટ"), color = Color(0xFFC4343E))
                }
            },
            dismissButton = {
                TextButton(onClick = { logoutConfirm = false }) {
                    Text(t("Cancel", "રદ કરો"), color = HomeMuted)
                }
            }
        )
    }
}
