# KMC Feature Completion Pass 4 — Full copy/paste replacement source
Baseline: Pass 3 complete source. Every block is the **complete** content of that added or modified file. Paths are project-relative. No production deployment.

## `.github/workflows/kmc-verification.yml`
```yaml
# Runs entirely against checked-in source and a disposable demo Firebase Emulator project.
# Never deploys to the live Firebase project and never accesses a production service key.
name: KMC Kotlin and Firebase verification

on:
  workflow_dispatch:
  push:
    branches: [main, 'kmc/**']
  pull_request:

permissions:
  contents: read

jobs:
  source-and-security:
    runs-on: ubuntu-latest
    steps:
      - uses: actions/checkout@v4
      - uses: actions/setup-node@v4
        with:
          node-version: '22'
      - uses: actions/setup-python@v5
        with:
          python-version: '3.12'
      - name: Compose UI and login separation contract checks
        run: |
          python tools/verify_ui_separation.py
          python tools/step27_contract_test.py
          python tools/step28_login_ui_test.py
      - name: Node backend policy and syntax
        run: |
          npm --prefix functions test
          npm --prefix functions run check
      - name: Offline staging security rules checks
        run: npm --prefix security/staging/tests run test:offline
      - name: Step 22 revocation and CI regression checks
        run: node --test tools/step22_verification.test.cjs
      - name: Verify Android build toolchain configuration
        run: node --test tools/toolchain_consistency.test.cjs
      - name: Client Firestore access policy audit (strict release gate)
        run: |
          node --test tools/client_firestore_access.test.cjs
          node tools/audit_client_firestore_access.cjs --json > verification/ci_client_firestore_audit.json
          node tools/audit_client_firestore_access.cjs --strict
      - name: Publish staging client access audit
        uses: actions/upload-artifact@v4
        if: always()
        with:
          name: kmc-client-firestore-access-audit
          path: verification/ci_client_firestore_audit.json
          if-no-files-found: warn
      - name: Step 20 curated listing and publication contracts
        run: node --test tools/step20_contract.test.cjs
      - name: Feature completion source contracts
        run: node --test tools/step41_feature_completion_contract.test.cjs
      - name: Admin Desk staging/read-only source contracts
        run: node --test tools/feature_completion_pass2_contract.test.cjs
      - name: Two-person Admin role-management source contracts
        run: node --test tools/feature_completion_pass3_contract.test.cjs
      - name: Consent-based Safety staging source contracts
        run: node --test tools/feature_completion_pass4_contract.test.cjs
      - name: Kotlin-to-Cloud-Functions contract
        # Fails until all referenced local functions exist and are exported.
        run: node tools/check_callable_contract.cjs
      - name: Collect callable contract report
        if: always()
        run: |
          mkdir -p verification
          node tools/check_callable_contract.cjs --json --report-only > verification/ci_callable_contract.json
      - uses: actions/upload-artifact@v4
        if: always()
        with:
          name: kmc-callable-contract
          path: verification/ci_callable_contract.json

  firebase-emulator:
    runs-on: ubuntu-latest
    steps:
      - uses: actions/checkout@v4
      - uses: actions/setup-node@v4
        with:
          node-version: '22'
      - uses: actions/setup-java@v4
        with:
          distribution: temurin
          java-version: '21'
      - name: Install testing dependencies
        run: npm --prefix security/staging/tests install --no-audit --no-fund
      - name: Firestore and Storage Security Rules Emulator tests
        run: |
          set -o pipefail
          mkdir -p verification
          npm --prefix security/staging/tests run test:emulator 2>&1 | tee verification/ci_firebase_emulator.log
      - uses: actions/upload-artifact@v4
        if: always()
        with:
          name: kmc-firebase-emulator-log
          path: verification/ci_firebase_emulator.log
          if-no-files-found: warn

  android-build:
    runs-on: ubuntu-latest
    steps:
      - uses: actions/checkout@v4
      - uses: actions/setup-java@v4
        with:
          distribution: temurin
          java-version: '21'
      - uses: actions/setup-node@v4
        with:
          node-version: '22'
      - name: Preflight aligned Gradle and Android tools
        run: node --test tools/toolchain_consistency.test.cjs
      - uses: android-actions/setup-android@v3
      - uses: gradle/actions/setup-gradle@v4
      - name: Install Android API 37 SDK
        run: sdkmanager 'platforms;android-37' 'build-tools;36.0.0'
      - name: Assemble, test and bundle
        run: |
          set -o pipefail
          chmod +x gradlew
          mkdir -p verification
          ./gradlew :app:assembleDebug :app:testDebugUnitTest :app:bundleRelease --no-daemon --stacktrace 2>&1 | tee verification/ci_android_build.log
      - uses: actions/upload-artifact@v4
        if: always()
        with:
          name: kmc-android-build-log
          path: verification/ci_android_build.log
          if-no-files-found: warn
      - uses: actions/upload-artifact@v4
        if: success()
        with:
          name: kmc-unsigned-release-build
          path: |
            app/build/outputs/apk/debug/*.apk
            app/build/outputs/bundle/release/*.aab
          if-no-files-found: warn
```

## `app/src/main/java/com/kutchmuslim/enterprise/app/navigation/KmcNavigation.kt`
```kotlin
package com.kutchmuslim.enterprise.app.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.ui.NavDisplay
import com.kutchmuslim.enterprise.core.authentication.FirebaseSessionObserver
import com.kutchmuslim.enterprise.core.authentication.MemberLoginRepository
import com.kutchmuslim.enterprise.core.authentication.MemberLoginResult
import com.kutchmuslim.enterprise.core.authentication.MemberSession
import com.kutchmuslim.enterprise.core.database.KmcDatabase
import com.kutchmuslim.enterprise.core.database.PublicUpdatesCache
import com.kutchmuslim.enterprise.core.navigation.KmcRoutes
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

@Composable
fun KmcNavigation(
    onLanguageChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    // Preserve the established login, session restoration, and Navigation3 stack.
    val backStack = rememberNavBackStack(KmcRoutes.Login)
    val repository = remember { MemberLoginRepository() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var verifiedUid by remember { mutableStateOf<String?>(null) }

    val navigate: (NavKey) -> Unit = { route ->
        if (backStack.lastOrNull() != route) backStack.add(route)
    }
    val replaceRoot: (NavKey) -> Unit = { route ->
        backStack.clear()
        backStack.add(route)
    }
    val goBack: () -> Unit = {
        if (backStack.size > 1) backStack.removeAt(backStack.lastIndex)
    }
    val completeLogin: (String) -> Unit = { uid ->
        verifiedUid = uid
        replaceRoot(KmcRoutes.Home)
    }
    val openRegistration: () -> Unit = {
        if (verifiedUid == null) navigate(KmcRoutes.Registration)
    }
    val openForgotPassword: () -> Unit = {
        if (verifiedUid == null) navigate(KmcRoutes.ForgotPassword)
    }

    LaunchedEffect(Unit) {
        val result = repository.restoreVerifiedSession()
        if (verifiedUid == null) {
            if (result is MemberLoginResult.Success) {
                verifiedUid = result.uid
                replaceRoot(KmcRoutes.Home)
            } else {
                val current = backStack.lastOrNull()
                if (current != KmcRoutes.Registration &&
                    current != KmcRoutes.ForgotPassword
                ) replaceRoot(KmcRoutes.Login)
            }
        }
    }

    DisposableEffect(verifiedUid) {
        val observer = FirebaseSessionObserver()
        val registration = observer.observe { session ->
            if (session is MemberSession.SignedOut && verifiedUid != null) {
                verifiedUid = null
                replaceRoot(KmcRoutes.Login)
            }
        }
        onDispose { registration.close() }
    }

    val logout: () -> Unit = {
        scope.launch {
            repository.signOut()
            verifiedUid = null
            replaceRoot(KmcRoutes.Login)
            try {
                PublicUpdatesCache(
                    KmcDatabase.getInstance(context).publicUpdateDao()
                ).clearCloudUpdates()
            } catch (_: Exception) {
                // Sign-out has already completed.
            }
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
                    KmcHomeScreen(
                        verifiedUid = uid,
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
                    KmcSpecializedDirectoryScreen(
                        type = key.type,
                        onBack = goBack,
                        onHome = { replaceRoot(KmcRoutes.Home) }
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
                    val home: () -> Unit = { replaceRoot(KmcRoutes.Home) }
                    when (key.section) {
                        "jobs" -> KmcJobsScreen(goBack, home,
                            onCandidates = { navigate(KmcRoutes.SpecializedDirectory("career")) },
                            onPublish = { navigate(KmcRoutes.MemberFeature("publish")) })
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
                            onAdminDesk = { navigate(KmcRoutes.MemberFeature("admin")) },
                            onSignOut = logout,
                            onBack = goBack, onHome = home)
                        else -> KmcHomeScreen(
                            verifiedUid = uid, onLanguageChange = onLanguageChange,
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
```

## `app/src/main/java/com/kutchmuslim/enterprise/features/home/KmcHomeScreen.kt`
```kotlin
package com.kutchmuslim.enterprise.features.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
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
fun KmcHomeScreen(
    verifiedUid: String,
    onLanguageChange: (String) -> Unit,
    onProfile: () -> Unit,
    onCareerDirectory: () -> Unit,
    onMatrimonialDirectory: () -> Unit,
    onFeature: (String) -> Unit,
    onSignOut: () -> Unit
) {
    val gu = LocalKmcLanguage.current == "gu"
    val t: (String, String) -> String = { en, guText -> localized(gu, en, guText) }
    val repository = remember(verifiedUid) { HomeRepository() }
    val sessionValid = FirebaseAuth.getInstance().currentUser?.uid == verifiedUid

    var firstNameRecord by remember(verifiedUid) { mutableStateOf(BilingualText.fromInput("")) }
    var surnameRecord by remember(verifiedUid) { mutableStateOf(BilingualText.fromInput("")) }
    val name = firstNameRecord.display(if (gu) "gu" else "en")
    val surname = surnameRecord.display(if (gu) "gu" else "en")
    var updates by remember(verifiedUid) { mutableStateOf<List<HomeUpdate>>(emptyList()) }
    var newsLoading by remember(verifiedUid) { mutableStateOf(true) }
    var newsCached by remember(verifiedUid) { mutableStateOf(false) }
    var newsError by remember(verifiedUid) { mutableStateOf<String?>(null) }
    var stats by remember(verifiedUid) { mutableStateOf<CommunityNumbers?>(null) }
    var statsLoading by remember(verifiedUid) { mutableStateOf(true) }
    var statsRequestGeneration by remember(verifiedUid) { mutableIntStateOf(0) }
    var statsError by remember(verifiedUid) { mutableStateOf<String?>(null) }
    var filters by remember(verifiedUid) { mutableStateOf(CommunityFilters()) }
    var filtersOpen by remember { mutableStateOf(false) }
    var reload by remember { mutableIntStateOf(0) }
    var selectedUpdate by remember { mutableStateOf<HomeUpdate?>(null) }
    var notice by remember { mutableStateOf<String?>(null) }
    var logoutConfirm by remember { mutableStateOf(false) }
    var menuOpen by remember { mutableStateOf(false) }

    fun missing(featureEn: String, featureGu: String = featureEn) {
        notice = t(
            "$featureEn is not yet available in this native Android build.",
            "$featureGu સુવિધા હજી આ નેટિવ એન્ડ્રોઇડ એપમાં ઉપલબ્ધ નથી."
        )
    }

    DisposableEffect(verifiedUid, sessionValid) {
        if (!sessionValid) {
            newsLoading = false
            statsLoading = false
            newsError = "Sign in required"
            onDispose { }
        } else {
            val memberRegistration = repository.observeMember(verifiedUid) { first, last ->
                firstNameRecord = first
                surnameRecord = last
            }
            val newsRegistration = repository.observeApprovedNews(verifiedUid) { incoming, cached, error ->
                updates = incoming
                newsCached = cached
                newsLoading = false
                newsError = error
            }
            onDispose {
                memberRegistration.remove()
                newsRegistration.remove()
            }
        }
    }

    LaunchedEffect(verifiedUid, filters, reload, sessionValid) {
        if (sessionValid) {
            statsRequestGeneration += 1
            val activeRequest = statsRequestGeneration
            statsLoading = true
            statsError = null
            // Don't show the old Taluka/Samaj totals while a new filter is loading.
            stats = null
            repository.requestStatistics(verifiedUid, filters) { result, error ->
                // Firebase Tasks can complete out of order after a filter change.
                if (statsRequestGeneration == activeRequest &&
                    FirebaseAuth.getInstance().currentUser?.uid == verifiedUid
                ) {
                    stats = result
                    statsError = error
                    statsLoading = false
                }
            }
        }
    }

    Scaffold(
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
                                            "refresh" -> reload++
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
            modifier = Modifier.fillMaxSize().padding(inner).background(
                Brush.verticalGradient(
                    0f to Color(0xFFD4DAF0),
                    0.40f to Color.White,
                    1f to Color.White
                )
            ),
            contentPadding = PaddingValues(start = 14.dp, top = 15.dp, end = 14.dp, bottom = 100.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                HomeWelcome(gu, name, surname, reload) { onFeature("masjid") }
            }
            item {
                HomeNewsSection(gu, updates, newsLoading, newsCached, newsError) {
                    selectedUpdate = it
                }
            }
            item {
                HomeStatisticsSection(
                    gu = gu,
                    numbers = stats,
                    loading = statsLoading,
                    error = statsError,
                    filters = filters,
                    onFilters = { filtersOpen = true },
                    onRetry = { reload++ }
                )
            }
            item {
                HomeFeatureGrid(gu) { feature ->
                    when (feature.id) {
                        "matrimonial" -> onMatrimonialDirectory()
                        "jobs", "emergency", "assistance", "publish", "family", "masjid", "members" -> onFeature(feature.id)
                        // Financial modules are visible but intentionally deferred until their release milestone.
                        "loans", "donation" -> missing(feature.en, feature.gu)
                        else -> missing(feature.en, feature.gu)
                    }
                }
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
```

## `app/src/main/java/com/kutchmuslim/enterprise/features/safety/KmcSafetyScreen.kt`
```kotlin
package com.kutchmuslim.enterprise.features.safety

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import com.google.firebase.auth.FirebaseAuth
import com.kutchmuslim.enterprise.features.shared.bilingual
import com.kutchmuslim.enterprise.features.shared.isGujarati

/** Screen state only. No direct Firestore operations, location tracking or notifications. */
@Composable
fun KmcSafetyScreen(verifiedUid: String, onBack: () -> Unit, onHome: () -> Unit) {
    val gu = isGujarati()
    var memberId by remember(verifiedUid) { mutableStateOf("") }
    var records by remember(verifiedUid) { mutableStateOf(emptyList<SafetyRepository.Relationship>()) }
    var loading by remember(verifiedUid) { mutableStateOf(false) }
    var busy by remember(verifiedUid) { mutableStateOf(false) }
    var failed by remember(verifiedUid) { mutableStateOf(false) }
    var truncated by remember(verifiedUid) { mutableStateOf(false) }
    var notice by remember(verifiedUid) { mutableStateOf("") }
    var signalConfirmation by remember { mutableStateOf<String?>(null) }
    var generation by remember(verifiedUid) { mutableIntStateOf(0) }

    fun refresh() {
        if (FirebaseAuth.getInstance().currentUser?.uid != verifiedUid) return
        val current = ++generation
        loading = true
        SafetyRepository.load(verifiedUid) { result ->
            if (current == generation && FirebaseAuth.getInstance().currentUser?.uid == verifiedUid) {
                loading = false
                failed = result == null
                if (result != null) {
                    records = result.relationships
                    truncated = result.truncated
                } else {
                    records = emptyList()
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
    LaunchedEffect(verifiedUid) { refresh() }
    SafetyUi(
        gu = gu, targetMemberId = memberId, rows = records, busy = busy, loading = loading,
        failed = failed, truncated = truncated, notice = notice,
        onTargetChange = { memberId = it.filter(Char::isDigit).take(8) },
        onInvite = {
            val target = memberId
            mutate { done -> SafetyRepository.invite(verifiedUid, target) { ok ->
                if (ok) memberId = ""
                done(ok)
            } }
        },
        onDecide = { row, accepted -> mutate { done ->
            SafetyRepository.decide(verifiedUid, row.id, accepted, done)
        } },
        onRevoke = { row -> mutate { done -> SafetyRepository.revoke(verifiedUid, row.id, done) } },
        onSignal = { signalConfirmation = it }, onRefresh = ::refresh,
        onBack = onBack, onHome = onHome
    )
    signalConfirmation?.let { kind ->
        AlertDialog(
            onDismissRequest = { if (!busy) signalConfirmation = null },
            title = { Text(bilingual(gu, "Confirm private status?", "ખાનગી સ્થિતિની પુષ્ટિ કરો?")) },
            text = { Text(bilingual(gu,
                "This will store '${if (kind == "HELP") "Need help" else "Safe"}' in staging only. Approved watchers must refresh the app. No emergency services, SMS or push notifications are contacted. For immediate danger, call 112.",
                "આ સ્થિતિ ફક્ત સ્ટેજિંગમાં સાચવાશે. મંજૂર વ્યક્તિએ એપ રિફ્રેશ કરવી પડશે. કોઈ કટોકટી સેવા, એસએમએસ કે પુશ સૂચના મોકલાતી નથી. તાત્કાલિક જોખમમાં ૧૧૨ પર કૉલ કરો.")) },
            confirmButton = {
                TextButton(enabled = !busy, onClick = {
                    signalConfirmation = null
                    mutate { done -> SafetyRepository.signal(verifiedUid, kind, done) }
                }) { Text(bilingual(gu, "Record status", "સ્થિતિ નોંધો")) }
            },
            dismissButton = {
                TextButton(enabled = !busy, onClick = { signalConfirmation = null }) {
                    Text(bilingual(gu, "Cancel", "રદ કરો"))
                }
            }
        )
    }
}
```

## `app/src/main/java/com/kutchmuslim/enterprise/features/safety/SafetyRepository.kt`
```kotlin
package com.kutchmuslim.enterprise.features.safety

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.functions.FirebaseFunctions
import java.util.UUID

/** Network transport only. Safety membership and consent are authorized on the server. */
internal object SafetyRepository {
    data class Relationship(
        val id: String,
        val direction: String,
        val memberId: String,
        val status: String,
        val signal: String? = null
    )

    data class Snapshot(val relationships: List<Relationship>, val truncated: Boolean)

    private val functions by lazy { FirebaseFunctions.getInstance("asia-south1") }
    private fun signedIn(uid: String) = uid.isNotBlank() &&
        FirebaseAuth.getInstance().currentUser?.uid == uid

    private fun invoke(uid: String, name: String, args: Map<String, Any>,
        callback: (Map<*, *>?) -> Unit) {
        if (!signedIn(uid)) { callback(null); return }
        val callable = when (name) {
            "listMySafetyTrackingV2" -> functions.getHttpsCallable("listMySafetyTrackingV2")
            "requestSafetyTrackingV2" -> functions.getHttpsCallable("requestSafetyTrackingV2")
            "decideSafetyTrackingV2" -> functions.getHttpsCallable("decideSafetyTrackingV2")
            "revokeSafetyTrackingV2" -> functions.getHttpsCallable("revokeSafetyTrackingV2")
            "publishSafetySignalV2" -> functions.getHttpsCallable("publishSafetySignalV2")
            else -> { callback(null); return }
        }
        callable.call(args)
            .addOnSuccessListener { response ->
                callback(if (signedIn(uid)) response.data as? Map<*, *> else null)
            }
            .addOnFailureListener { callback(null) }
    }

    fun load(uid: String, done: (Snapshot?) -> Unit) {
        invoke(uid, "listMySafetyTrackingV2", emptyMap()) { data ->
            val rows = data?.get("relationships") as? List<*>
            if (rows == null) { done(null); return@invoke }
            done(Snapshot(rows.mapNotNull { item ->
                val row = item as? Map<*, *> ?: return@mapNotNull null
                val id = row["requestId"] as? String ?: return@mapNotNull null
                val memberId = row["memberId"] as? String ?: return@mapNotNull null
                val direction = row["direction"] as? String ?: return@mapNotNull null
                val status = row["status"] as? String ?: return@mapNotNull null
                if (!Regex("[0-9]{8}").matches(memberId) ||
                    !Regex("[a-fA-F0-9-]{36}").matches(id) ||
                    direction !in setOf("incoming", "outgoing") ||
                    status !in setOf("pending", "accepted", "rejected", "revoked", "expired"))
                    return@mapNotNull null
                Relationship(id, direction, memberId, status,
                    (row["signal"] as? String)?.takeIf { it in setOf("SAFE", "HELP") })
            }, data["truncated"] == true))
        }
    }

    fun invite(uid: String, memberId: String, done: (Boolean) -> Unit) {
        if (!Regex("[0-9]{8}").matches(memberId)) { done(false); return }
        invoke(uid, "requestSafetyTrackingV2", mapOf(
            "requestId" to UUID.randomUUID().toString(), "targetMemberId" to memberId
        )) { done(it?.get("submitted") == true) }
    }

    fun decide(uid: String, id: String, accept: Boolean, done: (Boolean) -> Unit) {
        invoke(uid, "decideSafetyTrackingV2",
            mapOf("requestId" to id, "decision" to if (accept) "accept" else "reject")) {
            done(it?.get("status") == if (accept) "accepted" else "rejected")
        }
    }

    fun revoke(uid: String, id: String, done: (Boolean) -> Unit) {
        invoke(uid, "revokeSafetyTrackingV2", mapOf("requestId" to id)) {
            done(it?.get("revoked") == true)
        }
    }

    fun signal(uid: String, kind: String, done: (Boolean) -> Unit) {
        if (kind !in setOf("SAFE", "HELP")) { done(false); return }
        invoke(uid, "publishSafetySignalV2", mapOf("kind" to kind)) {
            done(it?.get("recorded") == true && it["deliveryConfirmed"] == false)
        }
    }
}
```

## `app/src/main/java/com/kutchmuslim/enterprise/features/safety/SafetyUi.kt`
```kotlin
package com.kutchmuslim.enterprise.features.safety

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.kutchmuslim.enterprise.features.shared.*

/** Visual component: no Firebase calls, no background location, no automatic emergency dispatch. */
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
    onTargetChange: (String) -> Unit,
    onInvite: () -> Unit,
    onDecide: (SafetyRepository.Relationship, Boolean) -> Unit,
    onRevoke: (SafetyRepository.Relationship) -> Unit,
    onSignal: (String) -> Unit,
    onRefresh: () -> Unit,
    onBack: () -> Unit,
    onHome: () -> Unit
) {
    val context = LocalContext.current
    MemberScreen("Safety & SOS", "સુરક્ષા અને એસઓએસ", onBack, onHome) {
        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Panel {
                Heading(bilingual(gu, "Emergency help", "કટોકટીની મદદ"))
                Text(bilingual(gu,
                    "For an immediate emergency, call 112. This app does not contact the police, an ambulance or emergency responders.",
                    "તાત્કાલિક કટોકટીમાં ૧૧૨ પર કૉલ કરો. આ એપ પોલીસ, એમ્બ્યુલન્સ અથવા કટોકટી સેવાઓનો સંપર્ક કરતી નથી."),
                    color = KmcInk)
                ActionButton(bilingual(gu, "Call 112 (phone dialer)", "૧૧૨ પર કૉલ કરો (ફોન ડાયલર)"),
                    onClick = {
                        runCatching { context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:112"))) }
                    })
            }
            Panel {
                Heading(bilingual(gu, "My private safety circle (staging beta)", "મારું ખાનગી સુરક્ષા વર્તુળ (સ્ટેજિંગ બીટા)"))
                Text(bilingual(gu,
                    "Invite by Member ID. The member must explicitly accept before you can view their safety status. Revoke access any time. No live location is collected.",
                    "સભ્ય IDથી આમંત્રણ આપો. તેમની સુરક્ષા સ્થિતિ જોતા પહેલાં સભ્યની સ્પષ્ટ મંજૂરી જરૂરી છે. પ્રવેશ ગમે ત્યારે બંધ કરી શકાય છે. લાઇવ લોકેશન લેવામાં આવતું નથી."),
                    color = KmcMuted)
                EntryField(bilingual(gu, "Member ID (8 digits)", "સભ્ય ID (૮ અંક)"),
                    targetMemberId, onTargetChange, max = 8, number = true)
                ActionButton(bilingual(gu, "Request tracking consent", "ટ્રેકિંગ માટે મંજૂરી માગો"),
                    onInvite, !busy && !loading && targetMemberId.length == 8)
            }
            Panel {
                Heading(bilingual(gu, "Manual safety status", "મેન્યુઅલ સુરક્ષા સ્થિતિ"))
                Text(bilingual(gu,
                    "Status is stored privately in staging and visible only when approved watchers refresh. No push, SMS or emergency delivery is confirmed.",
                    "સ્થિતિ સ્ટેજિંગમાં ખાનગી રીતે સાચવાય છે અને મંજૂર વ્યક્તિ રિફ્રેશ કરે ત્યારે જ દેખાય છે. પુશ, એસએમએસ અથવા કટોકટી સંદેશ પહોંચ્યાની ખાતરી નથી."),
                    color = KmcMuted)
                ActionButton(bilingual(gu, "I'm safe", "હું સુરક્ષિત છું"),
                    onClick = { onSignal("SAFE") }, enabled = !busy && !loading)
                OutlinedButton(onClick = { onSignal("HELP") }, enabled = !busy && !loading,
                    modifier = Modifier.fillMaxWidth()) {
                    Text(bilingual(gu, "Record help request (not emergency dispatch)",
                        "મદદ માટે સ્થિતિ નોંધો (કટોકટી સેવા નથી)"))
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Heading(bilingual(gu, "Tracking consent", "ટ્રેકિંગ મંજૂરી"))
                Spacer(Modifier.weight(1f))
                TextButton(onClick = onRefresh, enabled = !busy && !loading) {
                    Text(bilingual(gu, "Refresh", "રિફ્રેશ"))
                }
            }
            if (loading) CircularProgressIndicator()
            if (failed) PageNotice(bilingual(gu,
                "Could not load safety records. Staging activation or network access may be unavailable.",
                "સુરક્ષા માહિતી લોડ થઈ નથી. સ્ટેજિંગ સક્રિયકરણ અથવા નેટવર્ક ઉપલબ્ધ ન હોઈ શકે."), onRefresh)
            if (notice.isNotEmpty()) Text(notice, color = KmcInk)
            if (truncated) Text(bilingual(gu,
                "Only the first 30 records per direction are shown.",
                "દરેક દિશામાં પ્રથમ ૩૦ નોંધો બતાવવામાં આવી છે."), color = KmcMuted)
            if (!loading && rows.isEmpty()) PageNotice(bilingual(gu,
                "No safety requests yet.", "હજી કોઈ સુરક્ષા વિનંતી નથી."))
            rows.forEach { row ->
                Panel {
                    Heading(if (row.direction == "incoming")
                        bilingual(gu, "Person requesting to track me", "મને ટ્રેક કરવા માંગતી વ્યક્તિ")
                        else bilingual(gu, "Person I requested to track", "જેમને ટ્રેક કરવા મેં મંજૂરી માગી છે"))
                    Detail(bilingual(gu, "Member ID", "સભ્ય ID"), row.memberId)
                    val status = when (row.status) {
                        "pending" -> bilingual(gu, "Awaiting consent", "મંજૂરી બાકી")
                        "accepted" -> bilingual(gu, "Accepted", "મંજૂર")
                        "rejected" -> bilingual(gu, "Rejected", "નામંજૂર")
                        "revoked" -> bilingual(gu, "Access revoked", "પ્રવેશ રદ")
                        else -> bilingual(gu, "Expired", "સમાપ્ત")
                    }
                    Detail(bilingual(gu, "Consent", "મંજૂરી"), status)
                    if (row.direction == "outgoing" && row.status == "accepted") {
                        row.signal?.let { kind ->
                            Detail(bilingual(gu, "Last status (expires after 12h)", "છેલ્લી સ્થિતિ (૧૨ કલાક પછી સમાપ્ત)"),
                                if (kind == "HELP") bilingual(gu, "Asked for help", "મદદ માંગી")
                                else bilingual(gu, "Safe", "સુરક્ષિત"))
                        }
                    }
                    if (row.direction == "incoming" && row.status == "pending") {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(enabled = !busy, onClick = { onDecide(row, true) }) {
                                Text(bilingual(gu, "Accept", "મંજૂર"))
                            }
                            OutlinedButton(enabled = !busy, onClick = { onDecide(row, false) }) {
                                Text(bilingual(gu, "Reject", "નામંજૂર"))
                            }
                        }
                    }
                    if (row.status in setOf("pending", "accepted")) {
                        OutlinedButton(enabled = !busy, onClick = { onRevoke(row) }) {
                            Text(bilingual(gu, "Withdraw / revoke", "પાછું લો / રદ કરો"))
                        }
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true, name = "Safety - English")
@Composable
private fun EnglishPreview() = SafetyUi(false, "", emptyList(), false, false, false,
    false, "", {}, {}, { _, _ -> }, {}, {}, {}, {}, {})

@Preview(showBackground = true, name = "Safety - Gujarati")
@Composable
private fun GujaratiPreview() = SafetyUi(true, "", emptyList(), false, false, false,
    false, "", {}, {}, { _, _ -> }, {}, {}, {}, {}, {})
```

## `functions/index.js`
```javascript

"use strict";

const { randomBytes, createHmac } = require("node:crypto");
const { onCall, HttpsError } = require("firebase-functions/v2/https");
const { defineSecret } = require("firebase-functions/params");
const logger = require("firebase-functions/logger");

const { initializeApp } = require("firebase-admin/app");
const { getAuth } = require("firebase-admin/auth");
const { getFirestore, Timestamp } = require("firebase-admin/firestore");

initializeApp();

// Step 31: bilingual text suggestions, strictly staging-only and App-Check protected.
exports.suggestCommunityBilingualTextV2 = require("./bilingual_translation").createBilingualSuggestionCallable();

// Step 36: reviewed, bilingual Masjid/Madresa directory and staging-only change requests.
exports.listCommunityInstitutionsV2 = require("./institutions").createListInstitutionsCallable();
exports.submitInstitutionChangeV2 = require("./institutions").createSubmitInstitutionChangeCallable();
exports.reviewInstitutionChangeV2 = require("./institutions").createReviewInstitutionChangeCallable();
exports.listPendingInstitutionChangesV2 = require("./institutions").createListPendingInstitutionChangesCallable();
exports.listMyInstitutionChangesV2 = require("./institutions").createListMyInstitutionChangesCallable();
exports.getMyInstitutionContactConsentV2 = require("./institutions").createGetMyInstitutionContactConsentCallable();
exports.setMyInstitutionContactConsentV2 = require("./institutions").createSetMyInstitutionContactConsentCallable();

// Feature completion Pass 2: read-only, scoped Admin Desk (isolated staging only).
exports.listMyScopedAdminsV2 = require("./admin_desk").createAdminDeskListCallable();

// Feature completion Pass 3: two-person, transaction-backed role management.
const adminRoleManagement = require("./admin_roles").createAdminRoleCallables();
exports.proposeAdminRoleChangeV2 = adminRoleManagement.propose;
exports.listPendingAdminRoleChangesV2 = adminRoleManagement.list;
exports.decideAdminRoleChangeV2 = adminRoleManagement.decide;

// Feature completion Pass 4: consent-based Safety signal beta, STAGING ONLY.
const safety = require("./safety").createSafetyCallables();
exports.requestSafetyTrackingV2 = safety.request;
exports.decideSafetyTrackingV2 = safety.decide;
exports.revokeSafetyTrackingV2 = safety.revoke;
exports.listMySafetyTrackingV2 = safety.list;
exports.publishSafetySignalV2 = safety.publish;

// Step 25: owner-only feedback submission and paginated ticket history.
exports.submitMyFeedbackV2 = require("./member_feedback").createSubmitFeedbackCallable();
exports.listMyFeedbackV2 = require("./member_feedback").createListMyFeedbackCallable();

// Step 20: staging-only, allowlisted registration catalogs and approved
// Help/Jobs projections. No direct Android reads of private source datasets.
exports.listCommunityRegistrationCatalogV2 = require("./registration_catalog_directory").createListRegistrationCatalogCallable();
exports.listCommunityPublicListingsV2 = require("./public_listings").createListPublicListingsCallable();
exports.requestCommunityAmbulanceV2 = require("./public_listings").createAmbulanceBookingCallable();

// Step 16: staging-only, consent- and scope-controlled community polling.
exports.listPolls = require("./polls").createListPollsCallable();
exports.getPollResults = require("./polls").createGetPollResultsCallable();
exports.votePoll = require("./polls").createVotePollCallable();
exports.createCommunityPollV2 = require("./polls").createPublishPollCallable();
exports.closeCommunityPollV2 = require("./polls").createClosePollCallable();

// Step 21: scoped publication reviewers, audited decisions and atomic
// approved Home/Jobs projections. Disabled outside an isolated staging project.
exports.listPendingCommunityPublicationsV2 = require("./publication_review").createListPendingPublicationsCallable();
exports.reviewCommunityPublicationV2 = require("./publication_review").createReviewPublicationCallable();

// Step 20: owner-authorized, pending-review publication operations.
exports.submitCommunityPublicationV2 = require("./community_publication").createSubmitPublicationCallable();
exports.listMyCommunitySubmissionsV2 = require("./community_publication").createListMySubmissionsCallable();
exports.deleteCommunityPublicationV2 = require("./community_publication").createRemovePublicationCallable();
exports.attachCommunityPublicationPhotoV2 = require("./community_publication").createAttachPublicationPhotoCallable();

// Step 10: isolated staging-only, privacy-reviewed member lookup and leadership list.
exports.lookupCommunityMemberV2 = require("./member_directory").createMemberReferenceLookupCallable();
exports.listCommunityLeadershipV2 = require("./member_directory").createLeadershipDirectoryCallable();

// Step 11: staging-only privacy controls, consent-based Family Tree and
// two-person, scoped approval for official leadership publication.
exports.setMemberPrivacyConsentV2 = require("./member_privacy").createMemberPrivacyCallable();
// Step 12: server-authorized, eligibility-checked Profile quick preferences.
exports.setMyQuickPreferenceV2 = require("./member_preferences").createQuickPreferenceCallable();
// Step 13: single atomic, server-validated main and private specialized save.
exports.saveMyProfileV2 = require("./profile_save").createSaveMyProfileCallable();
// Step 14: owner-validated private CV/photo metadata and explicit matrimonial visibility.
exports.updateMyPrivateSpecializedMediaV2 = require("./specialized_writes").createPrivateMediaCallable();
exports.setMyMatrimonialVisibilityV2 = require("./specialized_writes").createMatrimonialVisibilityCallable();
exports.getMyFamilyTreeV2 = require("./family_tree").createMyFamilyTreeCallable();
exports.proposeLeadershipAppointmentV2 = require("./leadership_publication").createProposeLeadershipCallable();
exports.approveLeadershipAppointmentV2 = require("./leadership_publication").createApproveLeadershipCallable();
exports.revokeLeadershipAppointmentV2 = require("./leadership_publication").createRevokeLeadershipCallable();

// Disabled by default in member_activation.js until staging rules and backfill pass.
exports.activateExistingMemberV2 = require("./member_activation").createMemberActivationCallable();
exports.getMemberSignInStatusV2 = require("./member_sign_in_status").createMemberSignInStatusCallable();

// Staging-only census intake and reviewer-controlled approval; OFF unless the
// project ID and explicit environment gate match the isolated staging project.
exports.submitCensusIntakeV2 = require("./census_registration").createCensusSubmissionCallable();
exports.approveCensusIntakeV2 = require("./census_registration").createCensusApprovalCallable();
// STAGING ONLY: approved census member phone OTP -> one existing phone UID.
exports.activateApprovedCensusMemberV2 = require("./census_member_activation").createCensusMemberActivationCallable();

const db = getFirestore();
const RECOVERY_KEY = defineSecret("KMC_RECOVERY_KEY");

const REGION = "asia-south1";
const SESSION_MS = 10 * 60 * 1000;
const RATE_WINDOW_MS = 15 * 60 * 1000;

// Safety lock. Keep false until the backend, database
// permissions, and Android integration are tested.
const ENABLE_PASSWORD_UPDATES = false;

// Password reset through the normal screen is prohibited
// for the protected Founder account.
const PROTECTED_FOUNDER_ID = "10527658";

const MEMBER_ID_PATTERN = /^[0-9]{8}$/;
const MOBILE_PATTERN = /^[0-9]{10}$/;
const SESSION_PATTERN = /^[a-f0-9]{64}$/i;

const SESSION_COLLECTION = "enterpriseRecoverySessionsV2";
const RATE_COLLECTION = "enterpriseRecoveryLimitsV2";

const OPTIONS = {
  region: REGION,
  memory: "256MiB",
  timeoutSeconds: 30,
  maxInstances: 5,
  secrets: [RECOVERY_KEY],

  // Enable App Check enforcement before production use,
  // after installing App Check in the Android application.
  enforceAppCheck: false
};

function hash(value) {
  const key = RECOVERY_KEY.value();

  if (!key || key.length < 32) {
    throw new Error("Recovery signing key is not configured.");
  }

  return createHmac("sha256", key)
    .update(value, "utf8")
    .digest("hex");
}

function sessionReference(token) {
  return db
    .collection(SESSION_COLLECTION)
    .doc(hash(`session:${token}`));
}

function invalidRecovery() {
  return new HttpsError(
    "failed-precondition",
    "Recovery details could not be verified."
  );
}

function validDateOfBirth(value) {
  if (typeof value !== "string") return false;
  if (!/^[0-9]{2}\/[0-9]{2}\/[0-9]{4}$/.test(value)) {
    return false;
  }

  const [day, month, year] = value.split("/").map(Number);

  if (year < 1900 || year > new Date().getUTCFullYear()) {
    return false;
  }

  const date = new Date(Date.UTC(year, month - 1, day));

  return (
    date.getUTCFullYear() === year &&
    date.getUTCMonth() === month - 1 &&
    date.getUTCDate() === day
  );
}

async function checkAndRecordRateLimits(request, memberId, mobile) {
  const ip = String(request.rawRequest?.ip || "unknown");

  const limits = [
    {
      ref: db.collection(RATE_COLLECTION).doc(
        hash(`member:${memberId}`)
      ),
      max: 5
    },
    {
      ref: db.collection(RATE_COLLECTION).doc(
        hash(`mobile:${mobile}`)
      ),
      max: 5
    },
    {
      ref: db.collection(RATE_COLLECTION).doc(
        hash(`ip:${ip}`)
      ),
      max: 25
    }
  ];

  const now = Date.now();

  await db.runTransaction(async (transaction) => {
    const snapshots = [];

    // Firestore transactions read before writing.
    for (const item of limits) {
      snapshots.push(await transaction.get(item.ref));
    }

    const updates = [];

    for (let i = 0; i < limits.length; i++) {
      const previous = snapshots[i].data() || {};

      const windowStart = Number(previous.windowStartMs || 0);

      const currentCount =
        now - windowStart < RATE_WINDOW_MS
          ? Number(previous.count || 0)
          : 0;

      if (currentCount >= limits[i].max) {
        throw new HttpsError(
          "resource-exhausted",
          "Too many recovery attempts. Please try later."
        );
      }

      updates.push({
        ref: limits[i].ref,
        count: currentCount + 1,
        windowStartMs:
          currentCount === 0 ? now : windowStart
      });
    }

    for (const update of updates) {
      transaction.set(
        update.ref,
        {
          count: update.count,
          windowStartMs: update.windowStartMs,
          expireAt: Timestamp.fromMillis(
            update.windowStartMs + RATE_WINDOW_MS
          )
        },
        { merge: true }
      );
    }
  });
}

// STEP 1
// Validate member details and create an opaque,
// short-lived recovery session.
//
// The client supplies the mobile number.
// The function never discloses the registered number.

exports.beginMemberPasswordRecoveryV2 = onCall(
  OPTIONS,
  async (request) => {
    const data = request.data || {};

    const memberId =
      typeof data.memberId === "string"
        ? data.memberId.trim()
        : "";

    const dob =
      typeof data.dob === "string"
        ? data.dob.trim()
        : "";

    const mobile =
      typeof data.mobile === "string"
        ? data.mobile.trim()
        : "";

    if (
      !MEMBER_ID_PATTERN.test(memberId) ||
      !validDateOfBirth(dob) ||
      !MOBILE_PATTERN.test(mobile)
    ) {
      throw new HttpsError(
        "invalid-argument",
        "Enter valid recovery details."
      );
    }

    await checkAndRecordRateLimits(
      request,
      memberId,
      mobile
    );

    const token = randomBytes(32).toString("hex");
    let eligible = false;
    let memberUid = null;

    // Never allow ordinary recovery for the Founder.
    if (memberId !== PROTECTED_FOUNDER_ID) {
      const users = await db
        .collection("users")
        .where("memberId", "==", memberId)
        .limit(2)
        .get();

      // Require exactly one matching member.
      if (users.size === 1) {
        const document = users.docs[0];
        const profile = document.data() || {};

        const storedDob = String(profile.dob || "").trim();
        const storedMobile = String(
          profile.mobile || ""
        ).trim();

        if (
          storedDob === dob &&
          storedMobile === mobile &&
          profile.disabled !== true &&
          profile.suspended !== true
        ) {
          try {
            const authUser = await getAuth().getUser(document.id);

            if (!authUser.disabled) {
              eligible = true;
              memberUid = document.id;
            }
          } catch (error) {
            // Missing or inconsistent Auth records cannot
            // be recovered through this flow.
            logger.warn("Recovery Auth lookup failed", {
              code: String(error.code || "unknown")
            });
          }
        }
      }
    }

    if (eligible && memberUid) {
      const now = Date.now();

      await sessionReference(token).create({
        uid: memberUid,
        memberHash: hash(`member:${memberId}`),
        dobHash: hash(`dob:${dob}`),
        phoneHash: hash(`phone:+91${mobile}`),
        status: "ready",
        failedAttempts: 0,
        createdAt: Timestamp.fromMillis(now),
        expiresAt: Timestamp.fromMillis(now + SESSION_MS),
        expiresAtMs: now + SESSION_MS
      });
    }

    // Always return the same response shape, including
    // when details do not match an account.
    // An invalid recovery token has no session document.
    return {
      sessionId: token,
      expiresInSeconds: 600
    };
  }
);

// STEP 2
// Require Firebase-verified phone ownership, validate
// the server-side session, and update only the linked
// member account.
//
// Real password updates are disabled by the safety lock
// at the top of this file until end-to-end testing.

exports.completeMemberPasswordRecoveryV2 = onCall(
  OPTIONS,
  async (request) => {
    if (!ENABLE_PASSWORD_UPDATES) {
      throw new HttpsError(
        "failed-precondition",
        "Password updates are not enabled yet."
      );
    }

    const auth = request.auth;

    if (
      !auth ||
      !auth.token ||
      typeof auth.token.phone_number !== "string" ||
      auth.token.firebase?.sign_in_provider !== "phone"
    ) {
      throw new HttpsError(
        "unauthenticated",
        "Phone verification is required."
      );
    }

    const data = request.data || {};
    const token = data.sessionId;
    const newPassword = data.newPassword;

    if (
      typeof token !== "string" ||
      !SESSION_PATTERN.test(token) ||
      typeof newPassword !== "string"
    ) {
      throw new HttpsError(
        "invalid-argument",
        "Invalid recovery request."
      );
    }

    // A minimum-strength password, rather than the
    // default mobile-number-only password.
    if (
      newPassword.length < 10 ||
      newPassword.length > 128 ||
      !/[A-Za-z]/.test(newPassword) ||
      !/[0-9]/.test(newPassword)
    ) {
      throw new HttpsError(
        "invalid-argument",
        "Use at least 10 characters with letters and numbers."
      );
    }

    const verifiedPhone = auth.token.phone_number;
    const sessionRef = sessionReference(token);

    // Claim the session atomically so it cannot be
    // used twice, even with simultaneous requests.
    const targetUid = await db.runTransaction(
      async (transaction) => {
        const sessionSnapshot =
          await transaction.get(sessionRef);

        if (!sessionSnapshot.exists) {
          throw invalidRecovery();
        }

        const session = sessionSnapshot.data() || {};

        if (
          session.status !== "ready" ||
          !session.uid ||
          Number(session.expiresAtMs || 0) <= Date.now()
        ) {
          throw invalidRecovery();
        }

        const profileRef = db
          .collection("users")
          .doc(session.uid);

        const profileSnapshot =
          await transaction.get(profileRef);

        if (!profileSnapshot.exists) {
          throw invalidRecovery();
        }

        const profile = profileSnapshot.data() || {};

        const currentMemberId =
          String(profile.memberId || "").trim();

        const currentDob =
          String(profile.dob || "").trim();

        const currentMobile =
          String(profile.mobile || "").trim();

        if (
          currentMemberId === PROTECTED_FOUNDER_ID ||
          !MEMBER_ID_PATTERN.test(currentMemberId) ||
          !validDateOfBirth(currentDob) ||
          !MOBILE_PATTERN.test(currentMobile) ||
          profile.disabled === true ||
          profile.suspended === true ||
          session.memberHash !==
            hash(`member:${currentMemberId}`) ||
          session.dobHash !== hash(`dob:${currentDob}`) ||
          session.phoneHash !==
            hash(`phone:+91${currentMobile}`) ||
          session.phoneHash !==
            hash(`phone:${verifiedPhone}`)
        ) {
          throw invalidRecovery();
        }

        transaction.update(sessionRef, {
          status: "used",
          usedAt: Timestamp.now()
        });

        return session.uid;
      }
    );

    try {
      const user = await getAuth().getUser(targetUid);

      if (user.disabled) {
        throw new Error("Account disabled.");
      }

      await getAuth().updateUser(targetUid, {
        password: newPassword
      });

      await getAuth().revokeRefreshTokens(targetUid);

      return { success: true };

    } catch (error) {
      // Do not expose user IDs, passwords, phone numbers
      // or recovery tokens in logs.
      logger.error("Enterprise password recovery failed", {
        code: String(error.code || "internal")
      });

      throw new HttpsError(
        "internal",
        "Password update could not be completed."
      );
    }
  }
);

// Privacy-filtered native specialized-profile directory.
Object.assign(exports, require("./specialized_directory"));
// Consent-controlled contact requests and temporary approved photo access.
Object.assign(exports, require("./specialized_contact"));

// Enterprise Community Statistics V2 (coexists with the Flutter callable).
Object.assign(exports, require("./community_statistics"));
```

## `functions/package.json`
```json
{
  "name": "kmc-enterprise-recovery",
  "version": "1.0.0",
  "private": true,
  "description": "Kutch Muslim Community Enterprise Password Recovery",
  "main": "index.js",
  "engines": {
    "node": "22"
  },
  "scripts": {
    "check": "node --check index.js && node --check specialized_directory.js && node --check specialized_projection.js && node --check specialized_contact_policy.js && node --check specialized_contact.js && node --check community_statistics_policy.js && node --check community_statistics.js && node --check backfill_community_statistics_v2.js && node --check member_activation.js && node --check member_activation_policy.js && node --check audit_member_id_claims_v2.js && node --check member_sign_in_status.js && node --check member_sign_in_policy.js && node --check census_registration_policy.js && node --check census_registration.js && node --check community_statistics_sources.js && node --check census_member_activation_policy.js && node --check census_member_activation.js && node --check member_directory_policy.js && node --check member_directory.js && node --check member_privacy.js && node --check member_privacy_policy.js && node --check family_tree.js && node --check family_tree_policy.js && node --check leadership_publication.js && node --check leadership_publication_policy.js && node --check member_preferences.js && node --check member_preferences_policy.js && node --check profile_save_policy.js && node --check profile_save.js && node --check specialized_writes.js && node --check specialized_write_policy.js && node --check polls_policy.js && node --check polls.js && node --check polls_callable.test.js && node --check registration_catalog_directory.js && node --check public_listing_policy.js && node --check public_listings.js && node --check registration_catalog_directory_policy.js && node --check community_publication_policy.js && node --check community_publication.js && node --check publication_review_policy.js && node --check publication_review.js && node --check publication_review_callable.test.js && node --check census_member_activation_callable.test.js && node --check member_feedback_policy.js && node --check member_feedback.js && node --check member_feedback_callable.test.js && node --check bilingual_translation_policy.js && node --check bilingual_translation.js && node --check bilingual_translation_policy.test.js && node --check bilingual_translation_callable.test.js && node --check profile_bilingual_save.test.js && node --check profile_bilingual_callable.test.js && node --check publication_bilingual_policy.js && node --check publication_bilingual_policy.test.js && node --check bilingual_entry_policy.js && node --check step35_bilingual_workflows.test.js && node --check institution_policy.js && node --check institutions.js && node --check institution_policy.test.js && node --check institutions_callable.test.js && node --check institution_review_queue.test.js && node --check institution_history_consent.test.js && node --check admin_desk_policy.js && node --check admin_desk.js && node --check admin_desk.test.js && node --check admin_roles_policy.js && node --check admin_roles.js && node --check admin_roles.test.js && node --check safety_policy.js && node --check safety.js && node --check safety.test.js",
    "test": "node --test specialized_projection.test.js specialized_contact_policy.test.js community_statistics_policy.test.js member_activation_policy.test.js member_sign_in_policy.test.js census_registration_policy.test.js community_statistics_sources.test.js census_member_activation_policy.test.js member_directory_policy.test.js member_privacy_policy.test.js family_tree_policy.test.js leadership_publication_policy.test.js member_preferences_policy.test.js profile_save_policy.test.js specialized_write_policy.test.js polls_policy.test.js polls_callable.test.js registration_catalog_directory.test.js public_listing_policy.test.js community_publication_policy.test.js publication_review_policy.test.js publication_review_callable.test.js census_member_activation_callable.test.js member_feedback_policy.test.js member_feedback_callable.test.js bilingual_translation_policy.test.js bilingual_translation_callable.test.js profile_bilingual_save.test.js profile_bilingual_callable.test.js publication_bilingual_policy.test.js step35_bilingual_workflows.test.js institution_policy.test.js institutions_callable.test.js institution_review_queue.test.js institution_history_consent.test.js admin_desk.test.js admin_roles.test.js safety.test.js"
  },
  "dependencies": {
    "firebase-admin": "14.5.0",
    "firebase-functions": "7.4.0"
  }
}
```

## `functions/safety.js`
```javascript
"use strict";

const {onCall, HttpsError} = require("firebase-functions/v2/https");
const {getAuth} = require("firebase-admin/auth");
const {getFirestore, Timestamp} = require("firebase-admin/firestore");
const {activePrivacyOwner} = require("./member_privacy_policy");
const P = require("./safety_policy");

const REL = "enterpriseSafetyRelationshipsV2";
const SIGNAL = "enterpriseSafetySignalsV2";
const SIGNAL_AUDIT = "enterpriseSafetySignalAuditV2";
const BUDGET = "enterpriseSafetyLimitsV2";
const OPTIONS = {region: "asia-south1", memory: "256MiB", timeoutSeconds: 30,
  maxInstances: 5, enforceAppCheck: true};
function fail(code, reason) {throw new HttpsError(code, reason);}
function enabled(env) {
  if (!P.safetyStagingAllowed(env)) fail("failed-precondition", "Safety is unavailable outside approved staging.");
}
async function active(uid, db, auth) {
  if (!uid) fail("unauthenticated", "Sign in required.");
  const [profile, user] = await Promise.all([
    db.collection("users").doc(uid).get(), auth.getUser(uid).catch(() => null)
  ]);
  if (!activePrivacyOwner(uid, profile.data(), user))
    fail("permission-denied", "Verified, activated membership required.");
  return profile.data();
}
async function consumeBudget(db, uid, type, max, windowMs, now) {
  const ref = db.collection(BUDGET).doc(`${type}_${uid}`);
  await db.runTransaction(async tx => {
    const snap = await tx.get(ref);
    const previous = snap.data() || {};
    const start = Number.isFinite(previous.startMs) && now - previous.startMs < windowMs ? previous.startMs : now;
    const count = start === previous.startMs ? (previous.count || 0) + 1 : 1;
    if (count > max) fail("resource-exhausted", "Safety request limit reached.");
    tx.set(ref, {startMs: start, count, expireAt: Timestamp.fromMillis(start + windowMs)});
  });
}
function createSafetyCallables({db = getFirestore(), auth = getAuth(), env = process.env,
  clock = () => Date.now()} = {}) {
  const call = handler => onCall(OPTIONS, async request => {
    enabled(env);
    return handler(request);
  });
  const request = call(async request => {
    const payload = P.parseRequest(request.data);
    if (!payload) fail("invalid-argument", "Invalid tracking request.");
    const uid = request.auth?.uid;
    const requester = await active(uid, db, auth);
    if (requester.memberId === payload.targetMemberId)
      fail("invalid-argument", "Cannot track yourself.");
    const [claim, registry] = await Promise.all([
      db.collection("enterpriseMemberIdClaimsV2").doc(payload.targetMemberId).get(),
      db.collection("enterpriseCensusMembersV2").doc(payload.targetMemberId).get()
    ]);
    const targetUid = claim.data()?.uid;
    if (!targetUid || targetUid !== registry.data()?.uid || targetUid === uid)
      fail("failed-precondition", "Tracking invitation could not be delivered.");
    const target = await active(targetUid, db, auth).catch(() => null);
    if (target?.memberId !== payload.targetMemberId)
      fail("failed-precondition", "Tracking invitation could not be delivered.");
    // Bound both inbox abuse and repeat requests even when callers rotate UUIDs.
    const [inbox, existing] = await Promise.all([
      db.collection(REL).where("targetUid", "==", targetUid).limit(P.MAX_RELATIONSHIPS).get(),
      db.collection(REL).where("requesterUid", "==", uid).limit(P.MAX_RELATIONSHIPS).get()
    ]);
    if (inbox.docs.length >= P.MAX_RELATIONSHIPS ||
        existing.docs.some(doc => doc.data()?.targetUid === targetUid &&
          ["pending", "accepted"].includes(doc.data()?.status)))
      fail("resource-exhausted", "Safety invitation not available for this member.");
    const now = clock();
    await consumeBudget(db, uid, "invite", 10, 24 * 60 * 60 * 1000, now);
    const ref = db.collection(REL).doc(payload.requestId);
    await db.runTransaction(async tx => {
      if ((await tx.get(ref)).exists) fail("already-exists", "Duplicate invitation ID.");
      tx.create(ref, {requestId: payload.requestId, requesterUid: uid,
        targetUid, requesterMemberId: requester.memberId, targetMemberId: target.memberId,
        status: "pending", createdAtMs: now, expiresAtMs: now + P.REQUEST_LIFETIME_MS,
        expireAt: Timestamp.fromMillis(now + P.REQUEST_LIFETIME_MS + 30 * 24 * 60 * 60 * 1000)});
    });
    return {submitted: true};
  });
  const decide = call(async request => {
    const payload = P.parseDecision(request.data);
    if (!payload) fail("invalid-argument", "Invalid decision.");
    const uid = request.auth?.uid;
    await active(uid, db, auth);
    const now = clock();
    const ref = db.collection(REL).doc(payload.requestId);
    await db.runTransaction(async tx => {
      const row = (await tx.get(ref)).data();
      if (!row || row.targetUid !== uid) fail("permission-denied", "Only invited member may decide.");
      if (row.status !== "pending" || now > row.expiresAtMs)
        fail("failed-precondition", "Invitation is no longer pending.");
      tx.update(ref, {status: payload.decision === "accept" ? "accepted" : "rejected",
        decidedAtMs: now, approvedAtMs: payload.decision === "accept" ? now : null});
    });
    return {status: payload.decision === "accept" ? "accepted" : "rejected"};
  });
  const revoke = call(async request => {
    const payload = P.parseRevoke(request.data);
    if (!payload) fail("invalid-argument", "Invalid request ID.");
    const uid = request.auth?.uid;
    await active(uid, db, auth);
    const ref = db.collection(REL).doc(payload.requestId);
    await db.runTransaction(async tx => {
      const row = (await tx.get(ref)).data();
      if (!row || (row.targetUid !== uid && row.requesterUid !== uid))
        fail("permission-denied", "Not your relationship.");
      if (row.status === "revoked") return;
      tx.update(ref, {status: "revoked", revokedAtMs: clock()});
    });
    return {revoked: true};
  });
  const list = call(async request => {
    if (!P.parseEmpty(request.data)) fail("invalid-argument", "Invalid list request.");
    const uid = request.auth?.uid;
    await active(uid, db, auth);
    const [incoming, outgoing] = await Promise.all([
      db.collection(REL).where("targetUid", "==", uid).limit(P.MAX_RELATIONSHIPS).get(),
      db.collection(REL).where("requesterUid", "==", uid).limit(P.MAX_RELATIONSHIPS).get()
    ]);
    const now = clock();
    const dedup = new Map();
    for (const doc of [...incoming.docs, ...outgoing.docs]) {
      const row = doc.data();
      if (row && row.requestId === doc.id && (row.targetUid === uid || row.requesterUid === uid))
        dedup.set(doc.id, P.publicRelation(row, uid, now));
    }
    // Only active, consented watchers may see the latest signal. Each watched
    // member is reverified on every read so a suspended account is hidden.
    const records = [...dedup.values()].slice(0, 2 * P.MAX_RELATIONSHIPS);
    const withSignals = await Promise.all(records.map(async row => {
      if (row.direction !== "outgoing" || row.status !== "accepted") return row;
      const relation = outgoing.docs.find(d => d.id === row.requestId)?.data();
      if (!P.canReadSignal(relation, uid, relation?.targetUid, now)) return row;
      const checked = await active(relation.targetUid, db, auth).catch(() => null);
      if (!checked || checked.memberId !== row.memberId) return row;
      const signal = (await db.collection(SIGNAL).doc(relation.targetUid).get()).data();
      return P.freshSignal(signal, relation.targetUid, now) &&
        signal.atMs >= relation.approvedAtMs ?
        {...row, signal: signal.kind, signalAtMs: signal.atMs} : row;
    }));
    return {relationships: withSignals, truncated: incoming.docs.length === P.MAX_RELATIONSHIPS ||
      outgoing.docs.length === P.MAX_RELATIONSHIPS};
  });
  const publish = call(async request => {
    const payload = P.parseSignal(request.data);
    if (!payload) fail("invalid-argument", "Invalid signal.");
    const uid = request.auth?.uid;
    await active(uid, db, auth);
    const now = clock();
    const rows = await db.collection(REL).where("targetUid", "==", uid)
      .limit(P.MAX_RELATIONSHIPS).get();
    const approved = rows.docs.filter(doc => doc.data()?.status === "accepted" &&
      doc.data()?.targetUid === uid);
    const currentWatchers = await Promise.all(approved.map(async doc =>
      active(doc.data().requesterUid, db, auth).then(() => true).catch(() => false)));
    const count = currentWatchers.filter(Boolean).length;
    if (!count) fail("failed-precondition", "You have no approved watchers.");
    await consumeBudget(db, uid, "signal", 10, 60 * 60 * 1000, now);
    const event = db.collection(SIGNAL_AUDIT).doc();
    await db.runTransaction(async tx => {
      tx.set(db.collection(SIGNAL).doc(uid), {ownerUid: uid, kind: payload.kind,
        atMs: now, expireAt: Timestamp.fromMillis(now + P.SIGNAL_LIFETIME_MS)});
      tx.create(event, {ownerUid: uid, kind: payload.kind, atMs: now,
        expireAt: Timestamp.fromMillis(now + 30 * 24 * 60 * 60 * 1000)});
    });
    // Important: NO push notification, SMS, emergency dispatch or delivery receipt.
    // This is a staging-only private event visible to approved watchers on refresh.
    return {recorded: true, watcherCount: count, deliveryConfirmed: false};
  });
  return {request, decide, revoke, list, publish};
}
module.exports = {createSafetyCallables};
```

## `functions/safety.test.js`
```javascript
"use strict";
const {test} = require("node:test");
const assert = require("node:assert/strict");
const Module = require("node:module");
const P = require("./safety_policy");
const UID = {a:"activated-user-00001", b:"activated-user-00002", c:"activated-user-00003"};
const MID = {a:"34567890", b:"34567891", c:"34567892"};
const UUID = n => `eeeeeeee-eeee-4eee-8eee-${String(n).padStart(12, "0")}`;
const NOW = 1_900_000_000_000;
function mockApi() {
  const old = Module._load;
  class HttpsError extends Error {constructor(code, message) {super(message); this.code = code;}}
  Module._load = function(id, parent, main) {
    if (id === "firebase-functions/v2/https") return {onCall: (_, handler) => handler, HttpsError};
    if (id === "firebase-admin/auth") return {getAuth: () => {throw Error("inject auth")}};
    if (id === "firebase-admin/firestore") return {getFirestore: () => {throw Error("inject db")},
      Timestamp: {fromMillis: ms => ({ms})}};
    return old.call(this, id, parent, main);
  };
  try {delete require.cache[require.resolve("./safety")]; return require("./safety");}
  finally {Module._load = old;}
}
const api = mockApi();
function setup(time = NOW) {
  let now = time;
  const docs = new Map();
  const accounts = new Map(); let nextId = 0;
  for (const [key, uid] of Object.entries(UID)) {
    const memberId = MID[key];
    docs.set(`users/${uid}`, {uid, memberId, mobile:"9876543210",
      accountStatus:"active", accountActivated:true, phoneOwnershipVerified:true});
    docs.set(`enterpriseMemberIdClaimsV2/${memberId}`, {uid});
    docs.set(`enterpriseCensusMembersV2/${memberId}`, {uid});
    accounts.set(uid, {uid, email:`${memberId}@kutchmuslim.com`,
      phoneNumber:"+919876543210", disabled:false});
  }
  const snap = path => ({id:path.split("/").at(-1),exists:docs.has(path),data:()=>docs.get(path)});
  const ref = path => ({path,id:path.split("/").at(-1),get:async()=>snap(path)});
  const query = (name, filters=[], max=200) => ({
    where:(key,op,value)=>{assert.equal(op,"==");return query(name,[...filters,[key,value]],max);},
    limit:n=>query(name,filters,n),
    get:async()=>({docs:[...docs].filter(([path,row]) => path.startsWith(`${name}/`) &&
      filters.every(([k,v])=>row?.[k]===v))
      .sort(([a],[b])=>a.localeCompare(b)).slice(0,max).map(([path])=>({...snap(path)}))})
  });
  const db = {collection:name=>({doc:id=>ref(`${name}/${id || `auto-${++nextId}`}`),
    where:(key,op,value)=>query(name).where(key,op,value)}),
  runTransaction: async fn => {
    const writes=[];
    const tx = {get:async r=>snap(r.path),
      create:(r,row)=>writes.push(()=>{if (docs.has(r.path))throw Error("exists"); docs.set(r.path,{...row});}),
      set:(r,row)=>writes.push(()=>docs.set(r.path,{...row})),
      update:(r,changes)=>writes.push(()=>docs.set(r.path,{...docs.get(r.path),...changes}))};
    const result=await fn(tx); writes.forEach(w=>w());return result;
  }};
  const auth = {getUser:async uid=>{if(!accounts.has(uid))throw Error("missing");return accounts.get(uid);}};
  const env = {GCLOUD_PROJECT:"private-test-staging", KMC_SAFETY_STAGING_PROJECT_ID:"private-test-staging",
    KMC_ENABLE_SAFETY_V2:"true"};
  const callables = api.createSafetyCallables({db,auth,env,clock:()=>now});
  const call = (type, member, data={}) => callables[type]({auth:member?{uid:UID[member]}:null,data});
  const invite = (requester="a", target="b", id=UUID(1)) =>
    call("request",requester,{requestId:id,targetMemberId:MID[target]});
  return {docs,accounts,env,call,invite,advance:delta=>{now+=delta;}};
}
const rejects = (promise, code) => assert.rejects(promise, err=>err.code===code);

test("safety policy rejects production and mismatched staging environment",()=>{
  assert.equal(P.safetyStagingAllowed({GCLOUD_PROJECT:"kutchmuslimcommunity-12f45",
    KMC_ENABLE_SAFETY_V2:"true",KMC_SAFETY_STAGING_PROJECT_ID:"kutchmuslimcommunity-12f45"}),false);
  assert.equal(P.safetyStagingAllowed({GCLOUD_PROJECT:"other",KMC_ENABLE_SAFETY_V2:"true",
    KMC_SAFETY_STAGING_PROJECT_ID:"private"}),false);
  assert.equal(P.safetyStagingAllowed({GCLOUD_PROJECT:"private",KMC_ENABLE_SAFETY_V2:"true",
    KMC_SAFETY_STAGING_PROJECT_ID:"private"}),true);
});
test("payloads must use exact allowlisted fields",()=>{
  assert.equal(P.parseRequest({requestId:UUID(1),targetMemberId:MID.b,uid:"other"}),null);
  assert.equal(P.parseDecision({requestId:UUID(1),decision:"approve"}),null);
  assert.equal(P.parseRevoke({requestId:"not-uuid"}),null);
  assert.equal(P.parseSignal({kind:"HELP",latitude:12}),null);
  assert.equal(P.parseEmpty({uid:"evil"}),null);
});
test("unauthenticated and nonactivated accounts cannot request or list",async()=>{
  const f=setup();
  await rejects(f.call("list",null),"unauthenticated");
  f.docs.set(`users/${UID.a}`,{...f.docs.get(`users/${UID.a}`),accountActivated:false});
  await rejects(f.invite(),"permission-denied");
  await rejects(f.call("list","a"),"permission-denied");
});
test("invitation cannot be self targeted or sent to census-only account",async()=>{
  const f=setup();
  await rejects(f.invite("a","a"),"invalid-argument");
  f.docs.delete(`enterpriseMemberIdClaimsV2/${MID.b}`);
  await rejects(f.invite(),"failed-precondition");
});
test("requester can invite, only invited target can approve; no auto opt-in",async()=>{
  const f=setup();
  assert.deepEqual(await f.invite(),{submitted:true});
  const before=await f.call("list","a");
  assert.equal(before.relationships[0].status,"pending");
  assert.equal(before.relationships[0].signal,undefined);
  await rejects(f.call("decide","a",{requestId:UUID(1),decision:"accept"}),"permission-denied");
  assert.equal((await f.call("decide","b",{requestId:UUID(1),decision:"accept"})).status,"accepted");
  assert.equal((await f.call("list","a")).relationships[0].status,"accepted");
});
test("unrelated account cannot reject or revoke another member's consent",async()=>{
  const f=setup(); await f.invite();
  await rejects(f.call("decide","c",{requestId:UUID(1),decision:"reject"}),"permission-denied");
  await rejects(f.call("revoke","c",{requestId:UUID(1)}),"permission-denied");
});
test("rejected request cannot be approved later",async()=>{
  const f=setup(); await f.invite();
  await f.call("decide","b",{requestId:UUID(1),decision:"reject"});
  await rejects(f.call("decide","b",{requestId:UUID(1),decision:"accept"}),"failed-precondition");
});
test("replay ID and forged extra input are rejected",async()=>{
  const f=setup(); await f.invite();
  await rejects(f.invite("a","b",UUID(2)),"resource-exhausted");
  await f.call("revoke","a",{requestId:UUID(1)});
  await rejects(f.invite(),"already-exists");
  await rejects(f.call("request","a",{requestId:UUID(2),targetMemberId:MID.b,
    approved:true}),"invalid-argument");
});
test("pending consent expires and late acceptance fails",async()=>{
  const f=setup();await f.invite();
  f.docs.set(`enterpriseSafetyRelationshipsV2/${UUID(1)}`,{
    ...f.docs.get(`enterpriseSafetyRelationshipsV2/${UUID(1)}`),expiresAtMs:NOW-1});
  assert.equal((await f.call("list","b")).relationships[0].status,"expired");
  await rejects(f.call("decide","b",{requestId:UUID(1),decision:"accept"}),"failed-precondition");
});
test("manual HELP status requires consent, no emergency delivery claimed",async()=>{
  const f=setup();
  await rejects(f.call("publish","b",{kind:"HELP"}),"failed-precondition");
  await f.invite();
  await f.call("decide","b",{requestId:UUID(1),decision:"accept"});
  const result=await f.call("publish","b",{kind:"HELP"});
  assert.equal(result.recorded,true);
  assert.equal(result.deliveryConfirmed,false);
  assert.equal(result.watcherCount,1);
  assert.equal((await f.call("list","a")).relationships[0].signal,"HELP");
  assert.equal((await f.call("list","c")).relationships.length,0);
});
test("watcher cannot read a status after either side revokes",async()=>{
  const f=setup();await f.invite();await f.call("decide","b",{requestId:UUID(1),decision:"accept"});
  await f.call("publish","b",{kind:"HELP"});
  await f.call("revoke","b",{requestId:UUID(1)});
  assert.equal((await f.call("list","a")).relationships[0].signal,undefined);
  assert.equal((await f.call("list","a")).relationships[0].status,"revoked");
});
test("withdrawal by watcher is allowed but reapproval fails",async()=>{
  const f=setup();await f.invite();await f.call("revoke","a",{requestId:UUID(1)});
  await rejects(f.call("decide","b",{requestId:UUID(1),decision:"accept"}),"failed-precondition");
});
test("disabled watched member is not exposed by stale approved consent",async()=>{
  const f=setup();await f.invite();await f.call("decide","b",{requestId:UUID(1),decision:"accept"});
  await f.call("publish","b",{kind:"HELP"});
  f.accounts.set(UID.b,{...f.accounts.get(UID.b),disabled:true});
  assert.equal((await f.call("list","a")).relationships[0].signal,undefined);
});
test("rate limiting bounds invitation and signal frequency",async()=>{
  const f=setup();
  for (let i=1;i<=10;i++) {
    await f.invite("a","b",UUID(i));
    await f.call("revoke","a",{requestId:UUID(i)});
  }
  await rejects(f.invite("a","b",UUID(11)),"resource-exhausted");
  await f.invite("c","b",UUID(20));
  await f.call("decide","b",{requestId:UUID(20),decision:"accept"});
  for (let i=0;i<10;i++) await f.call("publish","b",{kind:"SAFE"});
  await rejects(f.call("publish","b",{kind:"HELP"}),"resource-exhausted");
});
test("safety cannot be used in live project even when enabled",async()=>{
  const f=setup();f.env.GCLOUD_PROJECT="kutchmuslimcommunity-12f45";
  f.env.KMC_SAFETY_STAGING_PROJECT_ID="kutchmuslimcommunity-12f45";
  await rejects(f.call("list","a"),"failed-precondition");
});

test("new watchers cannot read status recorded before their consent",async()=>{
  const f=setup(); await f.invite();
  await f.call("decide","b",{requestId:UUID(1),decision:"accept"});
  await f.call("publish","b",{kind:"HELP"});
  f.advance(2000);
  await f.invite("c","b",UUID(2));
  await f.call("decide","b",{requestId:UUID(2),decision:"accept"});
  assert.equal((await f.call("list","a")).relationships[0].signal,"HELP");
  assert.equal((await f.call("list","c")).relationships[0].signal,undefined);
});
test("the target inbox has a finite capacity",async()=>{
  const f=setup();
  for(let i=1;i<=P.MAX_RELATIONSHIPS;i++) {
    f.docs.set(`enterpriseSafetyRelationshipsV2/${UUID(i)}`,
      {requestId:UUID(i),targetUid:UID.b,requesterUid:`other-${i}`,status:"pending"});
  }
  await rejects(f.invite("a","b",UUID(100)),"resource-exhausted");
});
```

## `functions/safety_policy.js`
```javascript
"use strict";

// Safety relationships are opt-in. The watcher requests; the person being watched
// decides. Nobody, including admins, may approve consent on another user's behalf.
const MEMBER_ID = /^[0-9]{8}$/;
const UUID = /^[a-f0-9]{8}-[a-f0-9]{4}-4[a-f0-9]{3}-[89ab][a-f0-9]{3}-[a-f0-9]{12}$/i;
const MAX_RELATIONSHIPS = 30;
const REQUEST_LIFETIME_MS = 7 * 24 * 60 * 60 * 1000;
const SIGNAL_LIFETIME_MS = 12 * 60 * 60 * 1000;

function safetyStagingAllowed(env) {
  const id = env.GCLOUD_PROJECT || env.GOOGLE_CLOUD_PROJECT;
  return !!id && id !== "kutchmuslimcommunity-12f45" &&
    env.KMC_ENABLE_SAFETY_V2 === "true" && env.KMC_SAFETY_STAGING_PROJECT_ID === id;
}
function exact(raw, fields) {
  return !!raw && typeof raw === "object" && !Array.isArray(raw) &&
    Object.keys(raw).length === fields.length &&
    fields.every(key => Object.prototype.hasOwnProperty.call(raw, key));
}
function parseRequest(raw) {
  if (!exact(raw, ["requestId", "targetMemberId"]) ||
      !UUID.test(raw.requestId) || !MEMBER_ID.test(raw.targetMemberId)) return null;
  return {requestId: raw.requestId.toLowerCase(), targetMemberId: raw.targetMemberId};
}
function parseDecision(raw) {
  if (!exact(raw, ["requestId", "decision"]) || !UUID.test(raw.requestId) ||
    !["accept", "reject"].includes(raw.decision)) return null;
  return {requestId: raw.requestId.toLowerCase(), decision: raw.decision};
}
function parseRevoke(raw) {
  return exact(raw, ["requestId"]) && UUID.test(raw.requestId) ?
    {requestId: raw.requestId.toLowerCase()} : null;
}
function parseSignal(raw) {
  return exact(raw, ["kind"]) && ["SAFE", "HELP"].includes(raw.kind) ?
    {kind: raw.kind} : null;
}
function parseEmpty(raw) {return exact(raw || {}, []) ? {} : null;}
function canReadSignal(relation, watcherUid, targetUid, now) {
  return relation?.requesterUid === watcherUid && relation?.targetUid === targetUid &&
    relation.status === "accepted" && relation?.approvedAtMs > 0 &&
    Number.isFinite(relation.approvedAtMs) && relation.approvedAtMs <= now;
}
function freshSignal(signal, ownerUid, now) {
  return signal?.ownerUid === ownerUid && ["SAFE", "HELP"].includes(signal.kind) &&
    Number.isFinite(signal.atMs) && signal.atMs <= now &&
    now - signal.atMs <= SIGNAL_LIFETIME_MS;
}
function publicRelation(record, uid, now) {
  const incoming = record.targetUid === uid;
  const otherId = incoming ? record.requesterMemberId : record.targetMemberId;
  return {requestId: record.requestId, direction: incoming ? "incoming" : "outgoing",
    memberId: otherId,
    status: record.status === "pending" && now > record.expiresAtMs ? "expired" : record.status};
}
module.exports = {MEMBER_ID, UUID, MAX_RELATIONSHIPS, REQUEST_LIFETIME_MS,
  SIGNAL_LIFETIME_MS, safetyStagingAllowed, parseRequest, parseDecision,
  parseRevoke, parseSignal, parseEmpty, canReadSignal, freshSignal, publicRelation};
```

## `security/staging/firestore.rules`
```javascript
rules_version = '2';
service cloud.firestore {
  match /databases/{database}/documents {
    // COMPLETE, ISOLATED STAGING RULESET — NEVER merge fragments into live rules.
    // Firebase Admin SDK bypasses client rules; privileged callables must still
    // authenticate/authorize every caller and be protected by IAM/App Check.

    function signedIn() {
      return request.auth != null;
    }

    function activeProfile(profile) {
      return profile.get('accountStatus', '') == 'active'
        && profile.get('accountActivated', false) == true
        && profile.get('phoneOwnershipVerified', false) == true
        && profile.get('suspended', false) != true
        && profile.get('disabled', false) != true
        && profile.get('mobile', '') is string
        // Phone OTP activation tokens have phone_number. Later email/password
        // sessions may carry email rather than phone_number. Both are bound
        // to the same already-activated Firebase UID and server-owned profile.
        && (request.auth.token.get('phone_number', '') == '+91' + profile.get('mobile', '')
          || request.auth.token.get('email', '') == profile.get('memberId', '') + '@kutchmuslim.com');
    }

    function activeOwner(uid) {
      return signedIn() && request.auth.uid == uid
        && exists(/databases/$(database)/documents/users/$(uid))
        && activeProfile(get(/databases/$(database)/documents/users/$(uid)).data);
    }

    function activeMember() {
      return signedIn() && activeOwner(request.auth.uid);
    }

    function selfEditOnly() {
      return request.resource.data.diff(resource.data).affectedKeys().hasOnly([
        // Identity, consent, discovery and statistics edits need server checks.
        'bio', 'profilePhotoUrl', 'updatedAt'
      ]);
    }

    match /users/{uid} {
      // A Phone Auth UID alone is not an active community account.
      // NOTE: encrypted/PIN-protected data require a separate solution;
      // a guessed mobile-number password is still a high-risk credential.
      allow get: if activeOwner(uid);
      allow list, create, delete: if false;
      allow update: if activeOwner(uid) && selfEditOnly()
        && request.resource.data.get('bio', '') is string
        && request.resource.data.get('bio', '').size() <= 2000;

      match /specializedProfiles/{type} {
        // All specialized records are PRIVATE. Search uses a server-generated
        // allowlisted projection, not a client query of these documents.
        allow get, list: if activeOwner(uid);
        // ALL mutations are server-controlled. Profile Save, attachment
        // metadata and Matrimonial visibility use separately authorized
        // callables. Owner-only reads remain permitted.
        allow create, update, delete: if false;
      }
    }

    match /news/{id} {
      // Client queries must include whereEqualTo('status','Approved').
      // Firestore rules do not filter out pending records automatically.
      allow get, list: if activeMember() && resource.data.status == 'Approved';
      allow create, update, delete: if false;
    }

    match /feedback_tickets/{id} {
      // Server-owned identity, assignee, replies and status. A client must not
      // forge moderator routing, member details, or admin responses.
      // submitMyFeedbackV2/listMyFeedbackV2 expose only owner-approved fields.
      allow read, write: if false;
    }
    match /enterpriseMemberFeedbackLimitsV2/{uid} { allow read, write: if false; }


    // Admin SDK/Cloud Functions ONLY. Client-created submissions are NEVER
    // accepted; unauthenticated intake is restricted to the callable.
    // Server-approved opt-in leadership projections + lookup throttling state.
    // Step 11: all consent changes and appointment approvals are server-owned.
    match /enterpriseMemberPrivacyAuditV2/{id} { allow read, write: if false; }
    match /enterpriseMemberPreferenceAuditV2/{id} { allow read, write: if false; }
    match /enterpriseMemberProfileAuditV2/{id} { allow read, write: if false; }
    match /enterpriseSpecializedMediaAuditV2/{id} { allow read, write: if false; }
    match /enterpriseMatrimonialVisibilityAuditV2/{id} { allow read, write: if false; }
    match /enterpriseLeadershipAppointmentsV2/{id} { allow read, write: if false; }
    match /enterpriseLeadershipReviewerScopesV2/{id} { allow read, write: if false; }
    match /enterpriseLeadershipPublicationAuditV2/{id} { allow read, write: if false; }
    match /enterprisePublicLeadershipV2/{id} { allow read, write: if false; }
    match /enterpriseMemberDirectoryRateLimitsV2/{id} { allow read, write: if false; }
    // Step 16: poll publishing scopes, poll identities, ballots, aggregates and
    // rate budgets are server-owned. No client may enumerate vote/identity docs.
    match /enterpriseCommunityPollsV2/{pollId} {
      allow read, write: if false;
      match /votes/{uid} { allow read, write: if false; }
      match /voteShards/{shard} { allow read, write: if false; }
    }
    match /enterprisePollPublisherScopesV2/{uid} { allow read, write: if false; }
    match /enterprisePollPublishingAuditV2/{id} { allow read, write: if false; }
    match /enterprisePollRequestLimitsV2/{uid} { allow read, write: if false; }
    match /enterpriseCensusSubmissionsV2/{id} { allow read, write: if false; }
    match /enterpriseCensusMembersV2/{id} { allow read, write: if false; }
    match /enterpriseMemberIdClaimsV2/{id} { allow read, write: if false; }
    match /enterpriseCensusSubmissionLimitsV2/{id} { allow read, write: if false; }
    match /enterpriseCensusReviewAuditV2/{id} { allow read, write: if false; }
    match /enterpriseCensusActivationAuditV2/{id} { allow read, write: if false; }
    match /enterpriseRecoverySessionsV2/{id} { allow read, write: if false; }
    match /enterpriseRecoveryLimitsV2/{id} { allow read, write: if false; }
    match /enterprise_specialized_directory/{id} { allow read, write: if false; }
    match /enterprise_specialized_contact_requests/{id} { allow read, write: if false; }
    match /community_statistics_member_index_v2/{id} { allow read, write: if false; }
    match /community_statistics_rollups_v2/{id}/shards/{shard} { allow read, write: if false; }
    match /community_statistics_config_v2/{id} { allow read, write: if false; }

    // Step 20: moderated public listings, booking requests and catalogs are
    // Admin SDK-only. Only allowlisted Cloud Functions return approved fields.
    match /enterpriseCommunitySubmissionsV2/{id} { allow read, write: if false; }
    match /enterpriseCommunitySubmissionLimitsV2/{id} { allow read, write: if false; }
    match /enterprisePublicationReviewerScopesV2/{uid} { allow read, write: if false; }
    match /enterprisePublicationReviewAuditV2/{id} { allow read, write: if false; }
    match /enterprisePublicListingRateLimitsV2/{id} { allow read, write: if false; }
    match /enterprisePublicListingsV2/{id} { allow read, write: if false; }
    match /enterpriseAmbulanceRequestsV2/{id} { allow read, write: if false; }
    match /enterpriseAmbulanceRequestLimitsV2/{id} { allow read, write: if false; }
    // Step 36: private moderation and audit documents. Legacy institution
    // collections stay closed; authorized callables serve approved projections.
    match /enterpriseInstitutionSubmissionsV2/{id} { allow read, write: if false; }
    match /enterpriseInstitutionRequestLimitsV2/{id} { allow read, write: if false; }
    match /enterpriseInstitutionReviewerScopesV2/{id} { allow read, write: if false; }
    match /enterpriseInstitutionReviewAuditV2/{id} { allow read, write: if false; }
    match /masjids/{id} { allow read, write: if false; }
    match /madresas/{id} { allow read, write: if false; }
    // Step 41: reviewed Trusts are returned only by authenticated, allowlisted callables.
    match /trusts/{id} { allow read, write: if false; }
    match /registration_catalogs/{id} { allow read, write: if false; }
    match /catalogs/{id} { allow read, write: if false; }

    // Administration source is backend-only. No mobile client can self-appoint.
    match /enterpriseAdminAuthorityV2/{uid} { allow read, write: if false; }
    match /enterpriseAdminProposalsV2/{id} { allow read, write: if false; }
    match /enterpriseAdminAuditV2/{id} { allow read, write: if false; }
    match /enterpriseAdminRequestLimitsV2/{id} { allow read, write: if false; }

    // Safety consent and check-in signals: only callable APIs perform authorization.
    // Do not expose UID pairs, emergency status, or tracking relationships through Firestore.
    match /enterpriseSafetyRelationshipsV2/{id} { allow read, write: if false; }
    match /enterpriseSafetySignalsV2/{id} { allow read, write: if false; }
    match /enterpriseSafetySignalAuditV2/{id} { allow read, write: if false; }
    match /enterpriseSafetyLimitsV2/{id} { allow read, write: if false; }

    // All other collections (including old public directories and admin_roles)
    // remain closed until explicit, privacy-reviewed contracts are implemented.
    match /{document=**} { allow read, write: if false; }
  }
}
```

## `tools/feature_completion_pass4_contract.test.cjs`
```javascript
"use strict";
const {test} = require("node:test");
const assert = require("node:assert/strict");
const fs = require("node:fs");
const path = require("node:path");
const root = path.resolve(__dirname, "..");
const read = file => fs.readFileSync(path.join(root,file), "utf8");
const base = "app/src/main/java/com/kutchmuslim/enterprise/features/safety/";

test("Safety button is wired to authorized member navigation",()=>{
  const home = read("app/src/main/java/com/kutchmuslim/enterprise/features/home/KmcHomeScreen.kt");
  const nav = read("app/src/main/java/com/kutchmuslim/enterprise/app/navigation/KmcNavigation.kt");
  assert.match(home,/onClick = \{ onFeature\("safety"\) \}/);
  assert.match(nav,/"safety" -> KmcSafetyScreen\(uid, goBack, home\)/);
  assert.match(nav,/import com\.kutchmuslim\.enterprise\.features\.safety\.KmcSafetyScreen/);
});
test("Safety presentation, controller and Firebase transport are separated",()=>{
  const ui = read(base + "SafetyUi.kt");
  const control = read(base + "KmcSafetyScreen.kt");
  const repository = read(base + "SafetyRepository.kt");
  assert.match(ui,/Safety - English/);
  assert.match(ui,/Safety - Gujarati/);
  assert.match(ui,/not emergency dispatch/);
  assert.doesNotMatch(ui,/FirebaseAuth|FirebaseFunctions|FirebaseFirestore|getHttpsCallable/);
  assert.doesNotMatch(repository,/@Composable|Modifier|AlertDialog|LocationManager/);
  assert.match(control,/SafetyRepository\.decide/);
  assert.match(control,/SafetyRepository\.revoke/);
  assert.match(control,/SafetyRepository\.signal/);
});
test("Server limits Safety to staging, App Check and allowlisted calls",()=>{
  const policy=read("functions/safety_policy.js");
  const api=read("functions/safety.js");
  assert.match(policy,/id !== "kutchmuslimcommunity-12f45"/);
  assert.match(policy,/KMC_SAFETY_STAGING_PROJECT_ID === id/);
  assert.match(api,/enforceAppCheck: true/);
  assert.match(api,/activePrivacyOwner/);
  assert.match(api,/consumeBudget/);
  assert.match(api,/row\.targetUid !== uid/);
  assert.match(api,/signal\.atMs >= relation\.approvedAtMs/);
  assert.match(api,/deliveryConfirmed: false/);
  assert.doesNotMatch(api,/sendMulticast|sendEachForMulticast|sendToDevice|\.send\(/);
});
test("Private Safety collections are all closed to direct Firestore access",()=>{
  const rules=read("security/staging/firestore.rules");
  for(const coll of ["enterpriseSafetyRelationshipsV2", "enterpriseSafetySignalsV2",
    "enterpriseSafetySignalAuditV2", "enterpriseSafetyLimitsV2"])
    assert.ok(rules.includes(`match /${coll}/{id} { allow read, write: if false; }`));
});
test("Safety callables are exported, tested and bilingual coverage is honest",()=>{
  const exports=read("functions/index.js");
  const repository=read(base+"SafetyRepository.kt");
  for(const name of ["requestSafetyTrackingV2", "decideSafetyTrackingV2",
    "revokeSafetyTrackingV2", "listMySafetyTrackingV2", "publishSafetySignalV2"]) {
    assert.match(exports, new RegExp(`exports\\.${name}`));
    assert.ok(repository.includes(`"${name}"`));
  }
  assert.ok(read("functions/package.json").includes("safety.test.js"));
  const safety=JSON.parse(read("tools/ui_bilingual_coverage.json")).screens.find(row=>row.id==="safety");
  assert.equal(safety.uiSeparated,true);
  assert.equal(safety.bilingualView,true);
  assert.equal(safety.bilingualEntry,"partial");
  assert.match(safety.remaining,/GPS location/);
  assert.match(read(".github/workflows/kmc-verification.yml"),/feature_completion_pass4_contract\.test\.cjs/);
});
```

## `tools/ui_bilingual_coverage.json`
```json
{
  "description": "Source-level screen checklist; presence of a UI file is not proof of runtime function. All required screens must be verified before release.",
  "version": 43,
  "screens": [
    {
      "id": "login",
      "label": "Login",
      "scope": "required",
      "uiSeparated": true,
      "bilingualView": true,
      "bilingualEntry": "not-applicable",
      "remaining": "First-login OTP and ordinary password flow require real-device verification"
    },
    {
      "id": "recovery",
      "label": "Password Recovery",
      "scope": "required",
      "uiSeparated": true,
      "bilingualView": true,
      "bilingualEntry": "not-applicable",
      "remaining": "Password recovery backend is disabled"
    },
    {
      "id": "registration",
      "label": "Registration",
      "scope": "required",
      "uiSeparated": true,
      "bilingualView": true,
      "bilingualEntry": "partial",
      "remaining": "Beyond eight name fields, remaining applicable free-text and dependent entry fields need bilingual saving"
    },
    {
      "id": "home",
      "label": "Home / Nearby Masjid / Latest Updates",
      "scope": "required",
      "uiSeparated": "partial",
      "bilingualView": true,
      "bilingualEntry": "not-applicable",
      "remaining": "Main Home Scaffold/controller separation and language/visual device regression tests"
    },
    {
      "id": "updates",
      "label": "All Latest Updates",
      "scope": "required",
      "uiSeparated": true,
      "bilingualView": true,
      "bilingualEntry": "not-applicable",
      "remaining": "Firebase/staging query verification"
    },
    {
      "id": "profile",
      "label": "Main Profile",
      "scope": "required",
      "uiSeparated": "partial",
      "bilingualView": "partial",
      "bilingualEntry": "partial",
      "remaining": "Extract large Profile UI, complete applicable fields and verify server save contract"
    },
    {
      "id": "specialized",
      "label": "Specialized Profiles / Directories",
      "scope": "required",
      "uiSeparated": false,
      "bilingualView": "partial",
      "bilingualEntry": "partial",
      "remaining": "Career/Matrimonial/Medical/Legal/Official form layout extraction and full bilingual record mapping"
    },
    {
      "id": "jobs",
      "label": "Jobs / Careers",
      "scope": "required",
      "uiSeparated": true,
      "bilingualView": true,
      "bilingualEntry": "partial",
      "remaining": "Job listing view is bilingual; remaining candidate/editor fields and live query verification"
    },
    {
      "id": "family",
      "label": "Family Tree",
      "scope": "required",
      "uiSeparated": true,
      "bilingualView": true,
      "bilingualEntry": "partial",
      "remaining": "Relative add/edit bilingual inputs and runtime graph verification"
    },
    {
      "id": "help",
      "label": "Emergency / Assistance",
      "scope": "required",
      "uiSeparated": true,
      "bilingualView": true,
      "bilingualEntry": true,
      "remaining": "Independent Lawyers and Legal Aid tabs now use distinct approved-only, owner-consented source categories; actual provider onboarding, staging records, SOS/phone and real-device QA remain pending."
    },
    {
      "id": "feedback",
      "label": "Feedback",
      "scope": "required",
      "uiSeparated": true,
      "bilingualView": "partial",
      "bilingualEntry": true,
      "remaining": "Member feedback message input and ticket display now bilingual; replies and authorized reviewer workflows still need separate bilingual integration plus real staging QA"
    },
    {
      "id": "members",
      "label": "Members / Leadership",
      "scope": "required",
      "uiSeparated": true,
      "bilingualView": true,
      "bilingualEntry": "not-applicable",
      "remaining": "Leadership publication/update admin form verification"
    },
    {
      "id": "polls",
      "label": "Polls",
      "scope": "required",
      "uiSeparated": true,
      "bilingualView": true,
      "bilingualEntry": "partial",
      "remaining": "Question and option bilingual metadata validated and displayed with canonical voting keys; authorized poll publisher UI, edited input and live staging tests still pending"
    },
    {
      "id": "publish",
      "label": "Publish / Review",
      "scope": "required",
      "uiSeparated": true,
      "bilingualView": true,
      "bilingualEntry": "partial",
      "remaining": "Certain form location fields and approval/device tests"
    },
    {
      "id": "religious",
      "label": "Masjid / Madresa / Trust",
      "scope": "required",
      "uiSeparated": true,
      "bilingualView": true,
      "bilingualEntry": true,
      "remaining": "Trust has staged approval/submission/history/directory source and bilingual UI, but needs approved-source onboarding, real Firestore indexes/rules/Emulator/device integration. Masjid/Madresa privacy QA and durable phone-consent revocation remain pending."
    },
    {
      "id": "admin",
      "label": "Admin Desk and Management",
      "scope": "required",
      "uiSeparated": "partial",
      "bilingualView": true,
      "bilingualEntry": "partial",
      "remaining": "Two-person Admin appointment/revocation request, review and staged audit source present. Needs real Firebase Emulator integration, race/identity and on-device QA, recovery/reconciliation operations, editable localized jurisdiction catalogs, and signed release."
    },
    {
      "id": "safety",
      "label": "Consent Safety / Tracking",
      "scope": "required",
      "uiSeparated": true,
      "bilingualView": true,
      "bilingualEntry": "partial",
      "remaining": "Consent request/approval/revocation and manual SAFE/HELP staging status implemented with bilingual UI and server auth. GPS location, background foreground-service timeline, geofences, FCM/SMS dispatch, confirmed SOS delivery, physical-device UX and isolated Firebase staging tests remain pending."
    },
    {
      "id": "settings",
      "label": "Settings / Notifications",
      "scope": "required",
      "uiSeparated": true,
      "bilingualView": true,
      "bilingualEntry": "not-applicable",
      "remaining": "Basic account/privacy navigation and Android notification-settings shortcut implemented; community push delivery, permissions subscription, secure recovery/phone update, and staging/physical-device verification remain pending."
    },
    {
      "id": "loan",
      "label": "Loan",
      "scope": "deferred",
      "uiSeparated": false,
      "bilingualView": false,
      "bilingualEntry": false,
      "remaining": "Deferred by product decision"
    },
    {
      "id": "donations",
      "label": "Donations",
      "scope": "deferred",
      "uiSeparated": false,
      "bilingualView": false,
      "bilingualEntry": false,
      "remaining": "Deferred by product decision"
    }
  ]
}
```
