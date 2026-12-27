package com.kutchmuslim.enterprise.app.navigation

import android.os.SystemClock
import android.util.Log
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.activity.compose.BackHandler
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.runtime.key
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.ui.NavDisplay
import com.kutchmuslim.enterprise.core.authentication.FirebaseSessionObserver
import com.kutchmuslim.enterprise.core.authentication.MemberLoginError
import com.kutchmuslim.enterprise.core.authentication.MemberLoginRepository
import com.kutchmuslim.enterprise.core.authentication.MemberLoginResult
import com.kutchmuslim.enterprise.core.authentication.MemberSession
import com.kutchmuslim.enterprise.core.database.KmcDatabase
import com.kutchmuslim.enterprise.core.database.PublicUpdatesCache
import com.kutchmuslim.enterprise.core.navigation.KmcRoutes
import com.kutchmuslim.enterprise.core.localization.kmcStringResource
import com.kutchmuslim.enterprise.core.localization.R as LocalizedR
import com.kutchmuslim.enterprise.features.auth.KmcLoginScreen
import com.kutchmuslim.enterprise.features.auth.KmcPasswordRecoveryScreen
import com.kutchmuslim.enterprise.features.directory.KmcSpecializedDirectoryScreen
import com.kutchmuslim.enterprise.features.home.KmcHomeScreen
import com.kutchmuslim.enterprise.features.profile.KmcMemberProfileScreen
import com.kutchmuslim.enterprise.features.registration.KmcRegistrationScreen
import com.kutchmuslim.enterprise.features.jobs.KmcJobsScreen
import com.kutchmuslim.enterprise.features.content.KmcUpdatesScreen
import com.kutchmuslim.enterprise.features.help.KmcHelpScreen
import com.kutchmuslim.enterprise.features.help.KmcHelpSection
import com.kutchmuslim.enterprise.features.publish.KmcPublishScreen
import com.kutchmuslim.enterprise.features.family.KmcFamilyTreeScreen
import com.kutchmuslim.enterprise.features.religious.KmcReligiousScreen
import com.kutchmuslim.enterprise.features.members.KmcLeadershipScreen
import com.kutchmuslim.enterprise.features.polls.KmcPollsScreen
import com.kutchmuslim.enterprise.features.feedback.KmcFeedbackScreen
import com.kutchmuslim.enterprise.features.settings.KmcSettingsScreen
import com.kutchmuslim.enterprise.features.admin.KmcAdminDeskScreen
import com.kutchmuslim.enterprise.features.safety.KmcSafetyScreen

import kotlinx.coroutines.launch
import androidx.compose.runtime.collectAsState
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.kutchmuslim.enterprise.app.startup.OfflineHomeLease
import com.kutchmuslim.enterprise.app.startup.OfflineHomeLeaseStore
import com.kutchmuslim.enterprise.app.startup.confirmedOfflineRevocation
import com.kutchmuslim.enterprise.app.startup.StartupConnectivity
import com.kutchmuslim.enterprise.features.home.CachedStartupHome
import com.kutchmuslim.enterprise.features.home.CommunityFilters
import com.kutchmuslim.enterprise.features.home.HomeOfflineCache
import com.kutchmuslim.enterprise.features.home.CommunityNumbers
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import com.google.firebase.auth.FirebaseAuth

@Composable
fun KmcNavigation(
    onLanguageChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    repository: MemberLoginRepository,
    initialRestoreUid: String?,
    onHomeDrawn: () -> Unit,
    onCachedHomeDrawn: () -> Unit
) {
    // Preserve the established login, session restoration, and Navigation3 stack.
    val backStack = rememberNavBackStack(KmcRoutes.Login)
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var verifiedUid by remember { mutableStateOf<String?>(null) }
    // A persisted Firebase user is only a candidate. A valid local lease permits
    // saved Home aggregates, sanitized institutions and owner-only cached profile reads; normal NavDisplay
    // and all mutations still require fresh server verification.
    val auth = remember { FirebaseAuth.getInstance() }
    val leaseStore = remember(context.applicationContext) { OfflineHomeLeaseStore(context.applicationContext) }
    var restoreUid by remember { mutableStateOf(initialRestoreUid) }
    var observedUid by remember { mutableStateOf(initialRestoreUid) }
    var accountGeneration by remember { mutableStateOf(0) }
    var leaseBlocked by remember { mutableStateOf(false) }
    var cachedNumbers by remember { mutableStateOf<CommunityNumbers?>(null) }
    var cachedAccess by remember { mutableStateOf(false) }
    var cachedRoute by remember(restoreUid, accountGeneration) { mutableStateOf("home") }
    var restoringSession by remember { mutableStateOf(initialRestoreUid != null) }
    var restoreFailure by remember { mutableStateOf<MemberLoginError?>(null) }
    var restoreAttempt by remember { mutableStateOf(0) }
    val online by remember(context.applicationContext) {
        StartupConnectivity.observe(context.applicationContext)
    }.collectAsState(initial = false)
    val lifecycleOwner = LocalLifecycleOwner.current
    val lifecycle by lifecycleOwner.lifecycle.currentStateFlow.collectAsState()
    val foreground = lifecycle.isAtLeast(Lifecycle.State.STARTED)

    // Retain only Home's scroll coordinates for the current verified navigation session.
    // Never retain member data, dialog state, filters, or an off-screen feature composition.
    val homeScrollState = remember(verifiedUid) { LazyListState() }
    val cachedHomeScrollState = remember(restoreUid) { LazyListState() }
    val navigationProbe = remember(verifiedUid) {
        NavigationVisitTimer(SystemClock::elapsedRealtime) { Log.i("KMCNavPerf", it) }
    }
    val homeBookmark = remember(verifiedUid) { HomeReturnBookmark() }
    var homeRestore by remember(verifiedUid) { mutableStateOf<HomeScrollRestore?>(null) }
    fun beginHomeReturn() {
        if (verifiedUid == null || FirebaseAuth.getInstance().currentUser?.uid != verifiedUid) return
        val restore = homeBookmark.consume(SystemClock.elapsedRealtime()) ?: return
        homeRestore = restore
        val bookmark = restore.bookmark
        // Explicitly restore on the next measure; do not retain outgoing fling or header geometry.
        homeScrollState.requestScrollToItem(bookmark.restoreIndex, bookmark.restoreOffset)
    }
    fun recordNavigation(route: NavKey) {
        if (verifiedUid == null || FirebaseAuth.getInstance().currentUser?.uid != verifiedUid) return
        if (backStack.lastOrNull() == KmcRoutes.Home && route != KmcRoutes.Home) {
            homeRestore?.cancel()
            homeRestore = null
            val bookmark = homeScrollState.captureHomeBookmark()
            homeBookmark.depart(bookmark)
            Log.i("KMCNavPerf", "stage=anchor_departure anchor_index=${bookmark.anchor?.index ?: -1} anchor_offset=${bookmark.anchor?.offsetPx ?: 0}")
        }
        if (route == KmcRoutes.Home) beginHomeReturn()
        navigationProbe.request(
            navigationLabel(route),
            if (backStack.lastOrNull() == KmcRoutes.Home) homeScrollState.firstVisibleItemIndex else null,
            if (backStack.lastOrNull() == KmcRoutes.Home) homeScrollState.firstVisibleItemScrollOffset else null
        )
    }
    val navigate: (NavKey) -> Unit = { route ->
        if (backStack.lastOrNull() != route) {
            recordNavigation(route)
            backStack.add(route)
        }
    }
    val replaceRoot: (NavKey) -> Unit = { route ->
        if (backStack.lastOrNull() != route) recordNavigation(route)
        backStack.clear()
        backStack.add(route)
    }
    val goBack: () -> Unit = {
        if (backStack.size > 1) {
            recordNavigation(backStack[backStack.lastIndex - 1])
            backStack.removeAt(backStack.lastIndex)
        }
    }
    val completeLogin: (String) -> Unit = { uid ->
        if (auth.currentUser?.uid == uid) {
            // Do not grant a new offline lease from an activation callback; issue only
            // after the explicit restoreVerifiedSession active-status response below.
            restoreUid = null
            restoringSession = false
            restoreFailure = null
            leaseBlocked = false
            verifiedUid = uid
            replaceRoot(KmcRoutes.Home)
        }
    }
    val openRegistration: () -> Unit = {
        if (verifiedUid == null) navigate(KmcRoutes.Registration)
    }
    val openForgotPassword: () -> Unit = {
        if (verifiedUid == null) navigate(KmcRoutes.ForgotPassword)
    }

    LaunchedEffect(Unit) {
        if (restoreUid == null && verifiedUid == null && backStack.lastOrNull() !in
            setOf(KmcRoutes.Login, KmcRoutes.Registration, KmcRoutes.ForgotPassword)) {
            replaceRoot(KmcRoutes.Login)
        }
    }

    LaunchedEffect(restoreUid, foreground, leaseBlocked, accountGeneration) {
        cachedNumbers = null
        cachedAccess = false
        val uid = restoreUid ?: return@LaunchedEffect
        val generation = accountGeneration
        if (!foreground || leaseBlocked || auth.currentUser?.uid != uid) return@LaunchedEffect
        val saved = withContext(Dispatchers.IO) {
            val authorized = leaseStore.hasGrant(uid)
            val cached = if (authorized) HomeOfflineCache.readStatistics(context, uid, CommunityFilters()) else null
            leaseStore.hasGrant(uid) to cached?.takeIf { OfflineHomeLease.permitsSnapshot(authorized, it.savedAt) }?.value
        }
        if (restoreUid != uid || accountGeneration != generation || leaseBlocked ||
            auth.currentUser?.uid != uid || !foreground) return@LaunchedEffect
        cachedAccess = saved.first
        cachedNumbers = if (cachedAccess) saved.second else null

    }

    LaunchedEffect(restoreUid, online, foreground, restoreAttempt, accountGeneration) {
        val uid = restoreUid ?: return@LaunchedEffect
        val generation = accountGeneration
        if (!foreground) return@LaunchedEffect
        if (!online) {
            restoringSession = false
            restoreFailure = MemberLoginError.NETWORK_ERROR
            return@LaunchedEffect
        }
        if (auth.currentUser?.uid != uid) return@LaunchedEffect
        restoringSession = true
        restoreFailure = null
        val started = SystemClock.elapsedRealtime()
        val result = withTimeoutOrNull(12_000L) { repository.restoreVerifiedSession() }
        Log.i("KMCStartup", "session_restore_ms=${SystemClock.elapsedRealtime() - started}, verified=${result is MemberLoginResult.Success}")
        Log.i("KMCStartup", "navigation_restore_wait_ms=${SystemClock.elapsedRealtime() - started}")
        if (restoreUid != uid || accountGeneration != generation || auth.currentUser?.uid != uid) return@LaunchedEffect
        if (result is MemberLoginResult.Success && result.uid == uid) {
            leaseStore.issue(uid)
            verifiedUid = uid
            val reopenRoute = cachedRoute
            restoreUid = null
            cachedNumbers = null
            restoreFailure = null
            replaceRoot(KmcRoutes.Home)
            when (reopenRoute) {
                "home" -> Unit
                "profile" -> navigate(KmcRoutes.Profile)
                "careerDirectory" -> navigate(KmcRoutes.SpecializedDirectory("career"))
                "matrimonialDirectory" -> navigate(KmcRoutes.SpecializedDirectory("matrimonial"))
                else -> if (OfflineFeaturePolicy.permits(reopenRoute)) navigate(KmcRoutes.MemberFeature(reopenRoute))
            }
        } else {
            val reason = if (result == null) MemberLoginError.NETWORK_ERROR
                else (result as? MemberLoginResult.Failure)?.reason ?: MemberLoginError.UNKNOWN
            // A transient verification problem is not a confirmed withdrawal of local access.
            // Live navigation still requires a successful server response.
            if (confirmedOfflineRevocation(reason)) {
                leaseBlocked = true
                cachedNumbers = null
                cachedAccess = false
                leaseStore.clear()
            }
            if (!confirmedOfflineRevocation(reason)) {
                restoreFailure = reason
            } else {
                restoreUid = null
                repository.signOut()
                replaceRoot(KmcRoutes.Login)
            }
        }
        restoringSession = false
    }

    // After an explicit login/activation, issue a lease only on a separate successful
    // active-status response. Renewal is foreground/reconnect-driven, not polling.
    LaunchedEffect(verifiedUid, observedUid, foreground, online, accountGeneration) {
        val uid = verifiedUid ?: return@LaunchedEffect
        val generation = accountGeneration
        if (!foreground || !online || observedUid != uid || auth.currentUser?.uid != uid) return@LaunchedEffect
        if (verifiedUid != uid || accountGeneration != generation || auth.currentUser?.uid != uid) return@LaunchedEffect
        val result = withTimeoutOrNull(12_000L) { repository.restoreVerifiedSession() }
        if (verifiedUid != uid || accountGeneration != generation || auth.currentUser?.uid != uid) return@LaunchedEffect
        if (result is MemberLoginResult.Success && result.uid == uid) leaseStore.issue(uid)
        else if (result is MemberLoginResult.Failure && confirmedOfflineRevocation(result.reason)) {
            leaseStore.clear()
            verifiedUid = null
            repository.signOut()
            replaceRoot(KmcRoutes.Login)
        } else if (result !is MemberLoginResult.Success) {
            // Stay in the read-only surface when renewed verification is unavailable.
            verifiedUid = null
            restoreUid = uid
        }

    }

    DisposableEffect(auth) {
        val registration = FirebaseSessionObserver(auth).observe { session ->
            if (session is MemberSession.Checking) return@observe
            val uid = (session as? MemberSession.SignedIn)?.uid
            if (uid != observedUid) {
                observedUid = uid
                leaseBlocked = false
                accountGeneration++
                leaseStore.clear()
                cachedNumbers = null
                cachedAccess = false
                if (restoreUid != null || (verifiedUid != null && verifiedUid != uid)) {
                    restoreUid = null
                    verifiedUid = null
                    restoringSession = false
                    restoreFailure = null
                    replaceRoot(KmcRoutes.Login)
                }
            }
        }
        onDispose { registration.close() }
    }

    val logout: () -> Unit = {
        // Withdraw local access synchronously before any asynchronous cleanup.
        accountGeneration++
        leaseStore.clear()
        restoreUid = null
        cachedNumbers = null
        cachedAccess = false
        verifiedUid = null
        restoringSession = false
        restoreFailure = null
        repository.signOut()
        replaceRoot(KmcRoutes.Login)
        scope.launch {
            try {
                PublicUpdatesCache(KmcDatabase.getInstance(context).publicUpdateDao()).clearCloudUpdates()
            } catch (_: Exception) {
                // Sign-out has already completed.
            }
        }
    }

    val localUid = restoreUid
    val localAllowed = localUid != null && verifiedUid == null && foreground && !leaseBlocked &&
        auth.currentUser?.uid == localUid && cachedAccess
    if (localAllowed && localUid != null) {
        val generation = accountGeneration
        val stillAllowed: () -> Boolean = {
            restoreUid == localUid && verifiedUid == null && !leaseBlocked &&
                accountGeneration == generation && lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED) &&
                auth.currentUser?.uid == localUid && cachedAccess
        }
        // Never send an offline lease into the normal navigation stack.
        // Draw-time guard also covers the cached institution detail screen.
        Box(modifier = modifier.fillMaxSize().drawWithContent { if (stillAllowed()) drawContent() }) {
            key(localUid, generation, cachedRoute) {
                val home: () -> Unit = { if (stillAllowed()) cachedRoute = "home" }
                val open: (String) -> Unit = { route -> if (stillAllowed() && OfflineFeaturePolicy.permits(route)) cachedRoute = route }
                var liveNotice by remember { mutableStateOf(false) }
                val blocked: () -> Unit = { if (stillAllowed()) liveNotice = true }
                val gu = com.kutchmuslim.enterprise.core.localization.LocalKmcLanguage.current == "gu"
                BackHandler(enabled = cachedRoute != "home") { home() }
                when (cachedRoute) {
                    "profile", "careerProfile", "matrimonialProfile" -> KmcMemberProfileScreen(localUid, home, home,
                        onBrowseSpecialized = { type -> if (type == "career") open("careerDirectory") else if (type == "matrimonial") open("matrimonialDirectory") },
                        openCareer = cachedRoute == "careerProfile", openMatrimonial = cachedRoute == "matrimonialProfile",
                        cachedReadOnly = true, stillAllowed = stillAllowed)
                    "masjid" -> KmcReligiousScreen(localUid, home, home, cachedReadOnly = true, stillAllowed = stillAllowed)
                    "family" -> KmcFamilyTreeScreen(localUid, home, home, cachedReadOnly = true, stillAllowed = stillAllowed)
                    "jobs" -> com.kutchmuslim.enterprise.features.jobs.CachedJobsScreen(home, home, { open("careerProfile") }, blocked)
                    "careerDirectory", "matrimonialDirectory" -> KmcSpecializedDirectoryScreen(
                        if (cachedRoute == "careerDirectory") "career" else "matrimonial", home, home,
                        onEditMatrimonial = { open("matrimonialProfile") }, localOnly = true)
                    "emergency" -> KmcHelpScreen(localUid, home, home, KmcHelpSection.EMERGENCY, localOnly = true)
                    "assistance" -> KmcHelpScreen(localUid, home, home, KmcHelpSection.ASSISTANCE, localOnly = true)
                    "members" -> KmcLeadershipScreen(home, home, localOnly = true)
                    "publish" -> KmcPublishScreen(localUid, home, home, localOnly = true)
                    "updates" -> KmcUpdatesScreen(home, home, localUid = localUid)
                    "settings" -> KmcSettingsScreen(localUid, { open("profile") }, blocked, blocked,
                        { if (stillAllowed()) logout() }, home, home, localOnly = true)
                    else -> CachedStartupHome(uid = localUid, numbers = cachedNumbers, stillAllowed = stillAllowed,
                        scrollState = cachedHomeScrollState, onRetry = { if (stillAllowed()) restoreAttempt++ },
                        onSignOut = { if (stillAllowed()) logout() }, onLanguageChange = onLanguageChange,
                        onOpenFeature = open, onDrawn = onCachedHomeDrawn)
                }
                if (liveNotice && stillAllowed()) androidx.compose.material3.AlertDialog(
                    onDismissRequest = { liveNotice = false },
                    title = { Text(if (gu) "ઇન્ટરનેટ જરૂરી" else "Connection required") },
                    text = { Text(if (gu) "આ ક્રિયા માટે ઇન્ટરનેટ જોડો." else "Connect to perform this action.") },
                    confirmButton = { TextButton(onClick = { liveNotice = false }) { Text("OK") } })
            }
        }
        return
    }

    if (restoreUid != null || restoringSession || restoreFailure != null) {
        Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (restoringSession) {
                    CircularProgressIndicator()
                    Text(kmcStringResource(LocalizedR.string.kmc_loading))
                } else {
                    val errorId = when (restoreFailure) {
                        MemberLoginError.AUTH_TOKEN_UNAVAILABLE -> LocalizedR.string.kmc_login_auth_token_unavailable
                        MemberLoginError.APP_CHECK_TOKEN_UNAVAILABLE -> LocalizedR.string.kmc_login_app_check_unavailable
                        else -> LocalizedR.string.kmc_login_network_error
                    }
                    Text(kmcStringResource(errorId), textAlign = TextAlign.Center)
                    Button(onClick = {
                        restoreFailure = null
                        restoringSession = true
                        restoreAttempt++
                    }) { Text(kmcStringResource(LocalizedR.string.kmc_retry)) }
                    TextButton(onClick = {
                        accountGeneration++
                        leaseStore.clear()
                        restoreUid = null
                        cachedNumbers = null
                        restoringSession = false
                        restoreFailure = null
                        repository.signOut()
                        replaceRoot(KmcRoutes.Login)
                    }) { Text(kmcStringResource(LocalizedR.string.kmc_login_sign_in)) }
                }
            }
        }
        return
    }

    // Guard even before the asynchronous AuthStateListener has reset the stack.
    if (verifiedUid != null && auth.currentUser?.uid != verifiedUid) return

    val topRoute = backStack.lastOrNull()
    // Navigation3 may reuse a Home entry after predictive Back. Observe the top separately,
    // and never fabricate a missing request-to-entry timing from this fallback.
    LaunchedEffect(topRoute, navigationProbe) {
        if (verifiedUid == null || FirebaseAuth.getInstance().currentUser?.uid != verifiedUid) return@LaunchedEffect
        val label = navigationLabel(topRoute) ?: return@LaunchedEffect
        if (topRoute == KmcRoutes.Home) beginHomeReturn()
        withFrameNanos { }
        if (verifiedUid == null || backStack.lastOrNull() != topRoute || FirebaseAuth.getInstance().currentUser?.uid != verifiedUid) return@LaunchedEffect
        Log.i("KMCNavPerf", "route=$label stage=top_observed")
        if (topRoute == KmcRoutes.Home) {
            // Report the measured geometry after the bounded correction window, independently of entry effects.
            delay(1200)
            withFrameNanos { }
            if (verifiedUid == null || backStack.lastOrNull() != KmcRoutes.Home || FirebaseAuth.getInstance().currentUser?.uid != verifiedUid) return@LaunchedEffect
            val anchor = homeRestore?.bookmark?.anchor
            val offset = anchor?.let { homeScrollState.offsetFor(it) }
            Log.i("KMCNavPerf", "route=home stage=home_sample home_index=${homeScrollState.firstVisibleItemIndex} home_offset=${homeScrollState.firstVisibleItemScrollOffset} anchor_index=${if (offset != null) anchor?.index ?: -1 else -1} anchor_offset=${offset ?: 0}")
        }
    }

    NavDisplay(
        modifier = modifier,
        backStack = backStack,
        onBack = goBack,
        entryProvider = entryProvider {
            entry<KmcRoutes.Splash> {
                KmcLoginScreen(
                    onSignedIn = completeLogin,
                    onRegister = openRegistration,
                    onForgotPassword = openForgotPassword,
                    onLanguageChange = onLanguageChange
                )
            }
            entry<KmcRoutes.Login> {
                KmcLoginScreen(
                    onSignedIn = completeLogin,
                    onRegister = openRegistration,
                    onForgotPassword = openForgotPassword,
                    onLanguageChange = onLanguageChange
                )
            }
            entry<KmcRoutes.Registration> {
                KmcRegistrationScreen(
                    onBack = goBack,
                    onRegistered = {
                        verifiedUid = null
                        replaceRoot(KmcRoutes.Login)
                    },
                    onLanguageChange = onLanguageChange
                )
            }
            entry<KmcRoutes.ForgotPassword> {
                KmcPasswordRecoveryScreen(
                    onBack = goBack,
                    onCompleted = {
                        verifiedUid = null
                        replaceRoot(KmcRoutes.Login)
                    }
                )
            }
            entry<KmcRoutes.Home> {
                val uid = verifiedUid
                if (uid != null) {
                    NavigationEntryProbe(KmcRoutes.Home, backStack.lastOrNull(), navigationProbe, homeScrollState)
                    KmcHomeScreen(
                        verifiedUid = uid,
                        homeScrollState = homeScrollState,
                        homeRestore = homeRestore,
                        homeActive = backStack.lastOrNull() == KmcRoutes.Home,
                        onHomeDrawn = onHomeDrawn,
                        onLanguageChange = onLanguageChange,
                        onProfile = { navigate(KmcRoutes.Profile) },
                        onCareerDirectory = {
                            navigate(KmcRoutes.SpecializedDirectory("career"))
                        },
                        onMatrimonialDirectory = {
                            navigate(KmcRoutes.SpecializedDirectory("matrimonial"))
                        },
                        onFeature = { section ->
                            if (section in setOf("jobs", "help", "emergency", "assistance", "publish", "family", "masjid", "members", "polls", "feedback", "updates", "settings", "safety")) {
                                navigate(KmcRoutes.MemberFeature(section))
                            }
                        },
                        onSignOut = logout
                    )
                } else {
                    KmcLoginScreen(
                        onSignedIn = completeLogin,
                        onRegister = openRegistration,
                        onForgotPassword = openForgotPassword,
                        onLanguageChange = onLanguageChange
                    )
                }
            }
            entry<KmcRoutes.SpecializedDirectory> { key ->
                if (verifiedUid != null) {
                    NavigationEntryProbe(key, backStack.lastOrNull(), navigationProbe, homeScrollState)
                    KmcSpecializedDirectoryScreen(
                        type = key.type,
                        onBack = goBack,
                        onHome = { replaceRoot(KmcRoutes.Home) },
                        onEditMatrimonial = { navigate(KmcRoutes.MemberFeature("matrimonialProfile")) }
                    )
                } else {
                    KmcLoginScreen(
                        onSignedIn = completeLogin,
                        onRegister = openRegistration,
                        onForgotPassword = openForgotPassword,
                        onLanguageChange = onLanguageChange
                    )
                }
            }
            entry<KmcRoutes.MemberFeature> { key ->
                val uid = verifiedUid
                if (uid != null) {
                    NavigationEntryProbe(key, backStack.lastOrNull(), navigationProbe, homeScrollState)
                    val home: () -> Unit = { replaceRoot(KmcRoutes.Home) }
                    when (key.section) {
                        "jobs" -> KmcJobsScreen(goBack, home,
                            onCandidates = { navigate(KmcRoutes.MemberFeature("careerProfile")) },
                            onPublish = { navigate(KmcRoutes.MemberFeature("publish")) })
                        "careerProfile" -> KmcMemberProfileScreen(uid, goBack, home, openCareer = true)
                        "matrimonialProfile" -> KmcMemberProfileScreen(uid, goBack, home, openMatrimonial = true)
                        "help" -> KmcHelpScreen(uid, goBack, home)
                        "emergency" -> KmcHelpScreen(uid, goBack, home, KmcHelpSection.EMERGENCY)
                        "assistance" -> KmcHelpScreen(uid, goBack, home, KmcHelpSection.ASSISTANCE)
                        "publish" -> KmcPublishScreen(uid, goBack, home)
                        "family" -> KmcFamilyTreeScreen(uid, goBack, home)
                        "masjid" -> KmcReligiousScreen(uid, goBack, home)
                        "members" -> KmcLeadershipScreen(goBack, home)
                        "polls" -> KmcPollsScreen(goBack, home)
                        "feedback" -> KmcFeedbackScreen(uid, goBack, home)
                        "updates" -> KmcUpdatesScreen(goBack, home)
                        "safety" -> KmcSafetyScreen(uid, goBack, home)
                        "admin" -> KmcAdminDeskScreen(uid, goBack, home)
                        "settings" -> KmcSettingsScreen(uid,
                            onProfile = { navigate(KmcRoutes.Profile) },
                            onSafety = { navigate(KmcRoutes.MemberFeature("safety")) },
                            onAdminDesk = { navigate(KmcRoutes.MemberFeature("admin")) },
                            onSignOut = logout,
                            onBack = goBack, onHome = home)
                        else -> KmcHomeScreen(
                            verifiedUid = uid, onLanguageChange = onLanguageChange,
                            onHomeDrawn = onHomeDrawn,
                            onProfile = { navigate(KmcRoutes.Profile) },
                            onCareerDirectory = { navigate(KmcRoutes.SpecializedDirectory("career")) },
                            onMatrimonialDirectory = { navigate(KmcRoutes.SpecializedDirectory("matrimonial")) },
                            onFeature = { section -> navigate(KmcRoutes.MemberFeature(section)) },
                            onSignOut = logout
                        )
                    }
                } else {
                    KmcLoginScreen(
                        onSignedIn = completeLogin,
                        onRegister = openRegistration,
                        onForgotPassword = openForgotPassword,
                        onLanguageChange = onLanguageChange
                    )
                }
            }
            entry<KmcRoutes.Profile> {
                val uid = verifiedUid
                if (uid != null) {
                    KmcMemberProfileScreen(
                        verifiedUid = uid,
                        onBack = goBack,
                        onHome = { replaceRoot(KmcRoutes.Home) },
                        onBrowseSpecialized = { type ->
                            if (type in listOf("career", "matrimonial")) {
                                navigate(KmcRoutes.SpecializedDirectory(type))
                            }
                        }
                    )
                } else {
                    KmcLoginScreen(
                        onSignedIn = completeLogin,
                        onRegister = openRegistration,
                        onForgotPassword = openForgotPassword,
                        onLanguageChange = onLanguageChange
                    )
                }
            }
        }
    )
}
