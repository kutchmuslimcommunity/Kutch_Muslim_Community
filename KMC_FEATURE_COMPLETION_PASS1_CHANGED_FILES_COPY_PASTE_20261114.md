# KMC Feature Completion Pass 1 — Full changed-file contents

Baseline: complete Step 40 native ZIP. Paths are relative to project root. Each section contains the entire file, not a patch.

Removed file: `app/src/main/java/com/kutchmuslim/enterprise/features/religious/TrustDirectoryUi.kt` (unavailable placeholder).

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
                            if (section in setOf("jobs", "help", "emergency", "assistance", "publish", "family", "masjid", "members", "polls", "feedback", "updates", "settings")) {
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
                        "settings" -> KmcSettingsScreen(uid,
                            onProfile = { navigate(KmcRoutes.Profile) }, onSignOut = logout,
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

## `app/src/main/java/com/kutchmuslim/enterprise/features/help/HelpModels.kt`

```kotlin
package com.kutchmuslim.enterprise.features.help

import com.kutchmuslim.enterprise.core.common.bilingual.BilingualText

/** Firebase-independent, privacy-reviewed Help directory presentation record. */
internal data class HelpDirectoryItem(
    val id: String,
    val name: String = "",
    val bloodGroup: String = "",
    val gender: String = "",
    val age: String = "",
    val location: String = "",
    val phone: String = "",
    val service: String = "",
    val specialization: String = "",
    val organisation: String = "",
    val timings: String = "",
    val verified: Boolean = false
)

/** Input validation and UI state shared by Help without any Firebase dependency. */
internal data class AmbulanceRequestDraft(
    val patientName: String = "",
    val mobile: String = "",
    val pickupLocation: String = "",
    val destination: String = "",
    val requiredDateTime: String = "",
    val notes: String = ""
)

internal object HelpRequestPolicy {
    private val mobilePattern = Regex("[6-9][0-9]{9}")

    fun valid(draft: AmbulanceRequestDraft): Boolean =
        draft.patientName.trim().isNotEmpty() && draft.patientName.length <= 120 &&
        mobilePattern.matches(draft.mobile) &&
        draft.pickupLocation.trim().isNotEmpty() && draft.pickupLocation.length <= 180 &&
        draft.destination.trim().isNotEmpty() && draft.destination.length <= 180 &&
        draft.requiredDateTime.trim().isNotEmpty() && draft.requiredDateTime.length <= 60 &&
        draft.notes.length <= 300
}


/** UI grouping: existing server categories and ambulance booking logic are unchanged. */
enum class KmcHelpSection { ALL, EMERGENCY, ASSISTANCE }

internal enum class HelpCategory(val serverTab: Int, val en: String, val gu: String) {
    BLOOD(0, "Blood", "રક્ત"),
    AMBULANCE(1, "Ambulance", "એમ્બ્યુલન્સ"),
    DOCTORS(2, "Doctors", "ડૉક્ટરો"),
    LAWYERS(3, "Lawyers", "વકીલો"),
    LEGAL(4, "Legal", "કાનૂની સેવા")
}

internal fun KmcHelpSection.categories(): List<HelpCategory> = when (this) {
    KmcHelpSection.ALL -> listOf(HelpCategory.BLOOD, HelpCategory.AMBULANCE,
        HelpCategory.DOCTORS, HelpCategory.LAWYERS, HelpCategory.LEGAL)
    KmcHelpSection.EMERGENCY -> listOf(HelpCategory.BLOOD, HelpCategory.AMBULANCE)
    KmcHelpSection.ASSISTANCE -> listOf(HelpCategory.DOCTORS, HelpCategory.LAWYERS,
        HelpCategory.LEGAL)
}

/** Only user-entered descriptive fields are bilingual; phone and time remain canonical. */
internal object AmbulanceBilingualPolicy {
    val kinds = mapOf("patientName" to "name", "pickupLocation" to "place",
        "dropLocation" to "place", "notes" to "description")

    fun canonical(draft: AmbulanceRequestDraft, key: String): String = when (key) {
        "patientName" -> draft.patientName.trim()
        "pickupLocation" -> draft.pickupLocation.trim()
        "dropLocation" -> draft.destination.trim()
        "notes" -> draft.notes.trim()
        else -> ""
    }

    fun payload(draft: AmbulanceRequestDraft, states: Map<String, BilingualText>): Map<String, Map<String, String>>? {
        val result = mutableMapOf<String, Map<String, String>>()
        for ((key, state) in states) {
            if (key !in kinds || state.originalText != canonical(draft, key)) return null
            if (state.originalText.isBlank() || state.sourceLanguage !in setOf("en", "gu")) continue
            val target = if (state.sourceLanguage == "en") "gu" else "en"
            if (state.counterpart.isNotBlank() && BilingualText.detectLanguage(state.counterpart) != target) return null
            result[key] = state.toPayload()
        }
        return result
    }
}
```

## `app/src/main/java/com/kutchmuslim/enterprise/features/help/KmcHelpScreen.kt`

```kotlin
package com.kutchmuslim.enterprise.features.help

import androidx.compose.runtime.*
import com.kutchmuslim.enterprise.core.common.bilingual.BilingualText
import com.kutchmuslim.enterprise.features.bilingual.BilingualConversionRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.kutchmuslim.enterprise.features.registration.RegistrationCatalog
import com.kutchmuslim.enterprise.features.shared.CallablePages
import com.kutchmuslim.enterprise.features.shared.isGujarati

/** Screen coordinator: no visual layout or Firebase transport logic. */
@Composable
fun KmcHelpScreen(
    verifiedUid: String,
    onBack: () -> Unit,
    onHome: () -> Unit,
    section: KmcHelpSection = KmcHelpSection.ALL
) {
    val language = if (isGujarati()) "gu" else "en"
    val categories = remember(section) { section.categories() }
    var tab by remember(section) { mutableIntStateOf(0) }
    val backendTab = categories[tab].serverTab
    var bloodGroup by remember { mutableStateOf("") }
    var taluka by remember { mutableStateOf("") }
    val donors = remember(bloodGroup, taluka) {
        CallablePages("listCommunityPublicListingsV2", {
            buildMap<String, Any> {
                put("category", "blood")
                if (bloodGroup.isNotBlank()) put("bloodGroup", bloodGroup)
                if (taluka.isNotBlank()) put("taluka", taluka)
            }
        })
    }
    val ambulances = remember {
        CallablePages("listCommunityPublicListingsV2", { mapOf("category" to "ambulance") })
    }
    val doctors = remember {
        CallablePages("listCommunityPublicListingsV2", { mapOf("category" to "doctor") })
    }
    val lawyers = remember {
        CallablePages("listCommunityPublicListingsV2", { mapOf("category" to "lawyer") })
    }
    val legal = remember {
        CallablePages("listCommunityPublicListingsV2", { mapOf("category" to "legal") })
    }
    val repository = remember { HelpRepository() }
    var bookingService by remember { mutableStateOf<HelpDirectoryItem?>(null) }
    var bookingBusy by remember { mutableStateOf(false) }
    var bookingDone by remember { mutableStateOf(false) }
    var bookingError by remember { mutableStateOf(false) }
    // Stable across a retry of the same dialog to avoid duplicate requests.
    var bookingRequestId by remember { mutableStateOf("") }
    var bookingDraft by remember { mutableStateOf(AmbulanceRequestDraft()) }
    val bookingBilingual = remember { mutableStateMapOf<String, BilingualText>() }
    val translator = remember { BilingualConversionRepository() }
    val conversionScope = rememberCoroutineScope()
    val translationJobs = remember { mutableMapOf<String, Job>() }

    fun changeBooking(key: String, text: String) {
        bookingDraft = when (key) {
            "patientName" -> bookingDraft.copy(patientName = text)
            "mobile" -> bookingDraft.copy(mobile = text)
            "pickupLocation" -> bookingDraft.copy(pickupLocation = text)
            "dropLocation" -> bookingDraft.copy(destination = text)
            "requiredDateTime" -> bookingDraft.copy(requiredDateTime = text)
            "notes" -> bookingDraft.copy(notes = text)
            else -> bookingDraft
        }
        translationJobs.remove(key)?.cancel()
        val kind = AmbulanceBilingualPolicy.kinds[key] ?: return
        val next = BilingualText.fromInput(text)
        bookingBilingual[key] = next
        if (next.originalText.length < 2 || next.originalText.length > 800 ||
            next.sourceLanguage !in setOf("en", "gu")) return
        translationJobs[key] = conversionScope.launch {
            delay(650)
            val suggestion = translator.suggest(next.originalText, kind)
            if (bookingBilingual[key] == next) bookingBilingual[key] =
                if (suggestion == null) next.copy(counterpartStatus = "unavailable")
                else next.withSuggestion(suggestion)
        }
    }

    fun resetBooking() {
        translationJobs.values.forEach { it.cancel() }
        translationJobs.clear()
        bookingBilingual.clear()
        bookingDraft = AmbulanceRequestDraft()
    }

    LaunchedEffect(backendTab, donors) {
        when (backendTab) {
            0 -> donors.load()
            1 -> ambulances.load()
            2 -> doctors.load()
            3 -> lawyers.load()
            else -> legal.load()
        }
    }
    val page = when (backendTab) {
        0 -> donors
        1 -> ambulances
        2 -> doctors
        3 -> lawyers
        else -> legal
    }

    HelpPageUi(
        section = section, tab = tab, backendTab = backendTab, onTabChange = { tab = it }, bloodGroup = bloodGroup,
        onBloodGroupChange = { bloodGroup = it }, taluka = taluka,
        onTalukaChange = { taluka = it },
        talukaOptions = listOf("") + RegistrationCatalog.taluka.map { it.id },
        records = page.rows.map { it.asHelpDirectoryItem(backendTab, language) }, loading = page.loading, more = page.more,
        error = page.error, onRefresh = page::refresh, onLoadMore = page::load,
        bookingService = bookingService, bookingBusy = bookingBusy,
        bookingDraft = bookingDraft, bookingBilingual = bookingBilingual,
        onBookingValueChange = ::changeBooking,
        onBookingCounterpartChange = { key, text ->
            translationJobs.remove(key)?.cancel()
            bookingBilingual[key] = (bookingBilingual[key]
                ?: BilingualText.fromInput(AmbulanceBilingualPolicy.canonical(bookingDraft, key)))
                .withManualCounterpart(text)
        },
        bookingDone = bookingDone, bookingError = bookingError,
        onOpenBooking = { service ->
            resetBooking()
            bookingService = service
            bookingRequestId = repository.newRequestId()
            bookingBusy = false; bookingDone = false; bookingError = false
        },
        onCloseBooking = { bookingService = null; resetBooking() },
        onSubmitBooking = { draft ->
            val service = bookingService
            if (!bookingBusy && !bookingDone && service != null && HelpRequestPolicy.valid(draft)) {
                bookingBusy = true; bookingError = false
                repository.requestAmbulance(verifiedUid, service.id, draft,
                    bookingBilingual.toMap(), bookingRequestId,
                    onSuccess = { bookingBusy = false; bookingDone = true },
                    onFailure = { bookingBusy = false; bookingError = true })
            } else if (!HelpRequestPolicy.valid(draft)) {
                bookingError = true
            }
        },
        onBack = onBack, onHome = onHome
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
                onClick = { missing("Safety Tracking", "સુરક્ષા ટ્રેકિંગ") },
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

## `app/src/main/java/com/kutchmuslim/enterprise/features/religious/InstitutionBilingualFields.kt`

```kotlin
package com.kutchmuslim.enterprise.features.religious

/** Translation policy only; immutable identifiers, numeric values and prayer times are not translated. */
internal object InstitutionBilingualFields {
    val specs: Map<String, Pair<String, Int>> = mapOf(
        "name" to ("name" to 120),
        "cityVillage" to ("place" to 120),
        "area" to ("place" to 160),
        "imamName" to ("name" to 120),
        "mutawalliName" to ("name" to 120),
        "maulanaName" to ("name" to 120),
        "courses" to ("description" to 500),
        "madresaType" to ("description" to 120),
        "facilities" to ("description" to 500),
        "trustType" to ("description" to 120),
        "chairpersonName" to ("name" to 120),
        "secretaryName" to ("name" to 120),
        "address" to ("place" to 500),
        "services" to ("description" to 500)
    )
    fun allows(collection: String, key: String): Boolean = key in when (collection) {
        "masjids" -> setOf("name", "cityVillage", "area", "imamName", "mutawalliName")
        "madresas" -> setOf("name", "cityVillage", "maulanaName", "courses", "madresaType", "facilities")
        "trusts" -> setOf("name", "cityVillage", "trustType", "chairpersonName",
            "secretaryName", "address", "services")
        else -> emptySet()
    }
    fun spec(key: String) = specs[key]
}
```

## `app/src/main/java/com/kutchmuslim/enterprise/features/religious/InstitutionHistoryUi.kt`

```kotlin
package com.kutchmuslim.enterprise.features.religious

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.tooling.preview.Preview
import com.kutchmuslim.enterprise.features.shared.*

/** Presentation only: the server restricts the history query to the signed-in UID. */
@Composable
internal fun InstitutionHistoryUi(
    gu: Boolean,
    tab: Int,
    records: List<PublicRecord>,
    loading: Boolean,
    more: Boolean,
    error: String?,
    notice: String,
    onTab: (Int) -> Unit,
    onRefresh: () -> Unit,
    onMore: () -> Unit,
    onContact: (PublicRecord) -> Unit,
    onBack: () -> Unit,
    onHome: () -> Unit
) {
    MemberScreen("My institution submissions", "મારી સંસ્થાની અરજીઓ", onBack, onHome) {
        Tabs(listOf(bilingual(gu, "Masjid", "મસ્જિદ"),
            bilingual(gu, "Madresa", "મદ્રેસા"),
            bilingual(gu, "Trust", "ટ્રસ્ટ")), tab, onTab)
        if (notice.isNotBlank()) Text(notice, modifier = Modifier.padding(12.dp), color = KmcMuted)
        PublicList(records, loading, more, error, onRefresh, onMore) { record ->
            val status = record.text("status")
            Panel {
                Heading(record.localizedText("name", if (gu) "gu" else "en"))
                Detail(bilingual(gu, "Taluka", "તાલુકો"), record.text("taluka"))
                Detail(bilingual(gu, "Village", "ગામ"),
                    record.localizedText("cityVillage", if (gu) "gu" else "en"))
                Detail(bilingual(gu, "Status", "સ્થિતિ"), when (status) {
                    "Pending" -> bilingual(gu, "Pending review", "સમીક્ષા બાકી")
                    "Approved" -> bilingual(gu, "Approved", "મંજૂર")
                    "Rejected" -> bilingual(gu, "Rejected", "નામંજૂર")
                    else -> bilingual(gu, "Unavailable", "ઉપલબ્ધ નથી")
                })
                if (status == "Rejected") {
                    val reason = when (record.text("rejectReason")) {
                        "DUPLICATE" -> bilingual(gu, "Duplicate", "પુનરાવર્તિત નોંધ")
                        "INVALID" -> bilingual(gu, "Invalid details", "ખોટી વિગતો")
                        "UNVERIFIED" -> bilingual(gu, "Unverified", "અચકાસાયેલ")
                        "INAPPROPRIATE" -> bilingual(gu, "Inappropriate", "અયોગ્ય")
                        else -> ""
                    }
                    Detail(bilingual(gu, "Reason", "કારણ"), reason)
                }
                if (status == "Approved" && record.text("institutionId").isNotBlank()) {
                    OutlinedButton(onClick = { onContact(record) }) {
                        Text(bilingual(gu, "Manage public phone visibility", "જાહેર ફોનની ગોપનીયતા"))
                    }
                }
            }
        }
    }
}

@Composable
internal fun InstitutionContactConsentUi(
    gu: Boolean,
    contact: InstitutionHistoryRepository.ContactConsent?,
    loading: Boolean,
    busy: Boolean,
    error: String,
    onPublish: (Boolean) -> Unit,
    onClose: () -> Unit
) {
    AlertDialog(
        onDismissRequest = { if (!busy) onClose() },
        title = { Text(bilingual(gu, "Institution phone privacy", "સંસ્થાના ફોનની ગોપનીયતા")) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (loading) LinearProgressIndicator(Modifier.fillMaxWidth())
                if (contact != null) {
                    Text(bilingual(gu,
                        if (contact.publicConsent && !contact.verifiedContact)
                            "Public visibility is suspended: your verified account phone no longer matches. Choose Hide phone number to withdraw the old consent."
                        else if (contact.publicConsent) "Institution phone is currently public."
                        else "Institution phone is currently hidden.",
                        if (contact.publicConsent && !contact.verifiedContact)
                            "જાહેર દેખાવ અટકાવ્યો છે: તમારા ચકાસાયેલા ખાતાનો ફોન હવે મેળ ખાતો નથી. અગાઉની સંમતિ પાછી ખેંચવા ફોન નંબર છુપાવો પસંદ કરો."
                        else if (contact.publicConsent) "સંસ્થાનો ફોન હાલમાં જાહેર છે."
                        else "સંસ્થાનો ફોન હાલમાં ખાનગી છે."))
                    if (!contact.verifiedContact) Text(bilingual(gu,
                        "Public display can only be enabled when the institution number matches your OTP-verified account number. Other numbers require a separate verification process.",
                        "સંસ્થાનો નંબર તમારા OTP દ્વારા ચકાસાયેલા ખાતાના નંબર સાથે મેળ ખાતો હોય તો જ જાહેર કરી શકાય. અન્ય નંબર માટે અલગ ચકાસણી જરૂરી છે."), color = KmcMuted)
                    if (!contact.hasContact) Text(bilingual(gu,
                        "No valid institution phone is recorded.", "સંસ્થાનો માન્ય ફોન નંબર નોંધાયેલ નથી."))
                    if (contact.publicConsent) ActionButton(
                        bilingual(gu, "Hide phone number", "ફોન નંબર છુપાવો"),
                        { onPublish(false) }, enabled = !busy)
                    else ActionButton(
                        bilingual(gu, "Publish verified phone", "ચકાસાયેલ ફોન જાહેર કરો"),
                        { onPublish(true) }, enabled = !busy && contact.verifiedContact)
                }
                if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error)
            }
        },
        confirmButton = {
            TextButton(onClick = onClose, enabled = !busy) {
                Text(bilingual(gu, "Close", "બંધ કરો"))
            }
        }
    )
}

@Preview(showBackground = true, name = "History English")
@Composable private fun InstitutionHistoryEnglishPreview() {
    InstitutionHistoryUi(false, 0, listOf(PublicRecord("sample", mapOf(
        "name" to "Noor Masjid", "status" to "Pending", "taluka" to "Bhuj"))),
        false, false, null, "", {}, {}, {}, {}, {}, {})
}

@Preview(showBackground = true, name = "History Gujarati")
@Composable private fun InstitutionHistoryGujaratiPreview() {
    InstitutionHistoryUi(true, 0, listOf(PublicRecord("sample", mapOf(
        "name" to "નૂર મસ્જિદ", "status" to "Rejected", "rejectReason" to "UNVERIFIED"))),
        false, false, null, "", {}, {}, {}, {}, {}, {})
}
```

## `app/src/main/java/com/kutchmuslim/enterprise/features/religious/InstitutionReviewUi.kt`

```kotlin
package com.kutchmuslim.enterprise.features.religious

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.tooling.preview.Preview
import com.kutchmuslim.enterprise.features.shared.*

/** Visual-only reviewer interface: no Firebase, credentials, or business rules. */
@Composable
internal fun InstitutionReviewUi(
    gu: Boolean,
    tab: Int,
    rows: List<PublicRecord>,
    loading: Boolean,
    more: Boolean,
    error: String?,
    notice: String,
    busy: Boolean,
    onTab: (Int) -> Unit,
    onRefresh: () -> Unit,
    onMore: () -> Unit,
    onDecision: (PublicRecord, String) -> Unit,
    onBack: () -> Unit,
    onHome: () -> Unit
) {
    MemberScreen("Institution Review", "સંસ્થાની સમીક્ષા", onBack, onHome) {
        Tabs(listOf(bilingual(gu, "Masjid", "મસ્જિદ"),
            bilingual(gu, "Madresa", "મદ્રેસા"),
            bilingual(gu, "Trust", "ટ્રસ્ટ")), tab, onTab)
        Text(bilingual(gu,
            "Only authorized reviewers can approve changes. Verify institution details independently.",
            "માત્ર અધિકૃત સમીક્ષક ફેરફારો મંજૂર કરી શકે છે. સંસ્થાની વિગતો અલગથી ચકાસો."),
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            color = KmcMuted)
        if (notice.isNotBlank()) Text(notice, modifier = Modifier.padding(horizontal = 12.dp))
        PublicList(rows, loading, more, error, onRefresh, onMore) { row ->
            Panel {
                Heading(row.localizedText("name", if (gu) "gu" else "en")
                    .ifBlank { bilingual(gu, "Name unavailable", "નામ ઉપલબ્ધ નથી") })
                Detail(bilingual(gu, "Change type", "ફેરફારનો પ્રકાર"),
                    if (row.text("institutionId").isBlank())
                        bilingual(gu, "New institution", "નવી સંસ્થા")
                    else bilingual(gu, "Update existing institution", "હાલની સંસ્થામાં સુધારો"))
                Detail(bilingual(gu, "Taluka", "તાલુકો"), row.text("taluka"))
                Detail(bilingual(gu, "Village", "ગામ"),
                    row.localizedText("cityVillage", if (gu) "gu" else "en"))
                Detail(bilingual(gu, "Other-language name", "બીજી ભાષામાં નામ"),
                    row.localizedText("name", if (gu) "en" else "gu"))
                Detail(bilingual(gu, "Waqf registration", "વકફ નોંધણી"), row.text("waqfNo"))
                Detail(bilingual(gu, "Trust registration", "ટ્રસ્ટ નોંધણી"), row.text("registrationNo"))
                if (row.text("contactProvided") == "true" || row.text("emailProvided") == "true") {
                    Text(bilingual(gu,
                        "Private contact information is hidden in this queue.",
                        "ખાનગી સંપર્ક માહિતી આ યાદીમાં છુપાવેલી છે."), color = KmcMuted)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(enabled = !busy, onClick = { onDecision(row, "approve") }) {
                        Text(bilingual(gu, "Review & approve", "ચકાસી મંજૂર કરો"))
                    }
                    OutlinedButton(enabled = !busy, onClick = { onDecision(row, "reject") }) {
                        Text(bilingual(gu, "Reject", "નામંજૂર"))
                    }
                }
            }
        }
    }
}

@Composable
internal fun InstitutionReviewDecisionUi(
    gu: Boolean,
    record: PublicRecord,
    action: String,
    reason: String,
    acknowledged: Boolean,
    busy: Boolean,
    onReason: (String) -> Unit,
    onAcknowledged: (Boolean) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val approve = action == "approve"
    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text(bilingual(gu,
            if (approve) "Approve institution change?" else "Reject institution change?",
            if (approve) "સંસ્થાનો ફેરફાર મંજૂર કરવો?" else "સંસ્થાનો ફેરફાર નામંજૂર કરવો?")) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Text(record.localizedText("name", if (gu) "gu" else "en"))
                Detail(bilingual(gu, "Taluka", "તાલુકો"), record.text("taluka"))
                Detail(bilingual(gu, "Village", "ગામ"),
                    record.localizedText("cityVillage", if (gu) "gu" else "en"))
                Detail(bilingual(gu, "Area", "વિસ્તાર"),
                    record.localizedText("area", if (gu) "gu" else "en"))
                Detail(bilingual(gu, "Imam", "ઇમામ"),
                    record.localizedText("imamName", if (gu) "gu" else "en"))
                Detail(bilingual(gu, "Mutawalli", "મુતવલ્લી"),
                    record.localizedText("mutawalliName", if (gu) "gu" else "en"))
                Detail(bilingual(gu, "Maulana", "મૌલાના"),
                    record.localizedText("maulanaName", if (gu) "gu" else "en"))
                Detail(bilingual(gu, "Courses", "અભ્યાસક્રમ"),
                    record.localizedText("courses", if (gu) "gu" else "en"))
                Detail(bilingual(gu, "Facilities", "સુવિધાઓ"),
                    record.localizedText("facilities", if (gu) "gu" else "en"))
                Detail(bilingual(gu, "Trust registration", "ટ્રસ્ટ નોંધણી"), record.text("registrationNo"))
                Detail(bilingual(gu, "Trust type", "ટ્રસ્ટનો પ્રકાર"),
                    record.localizedText("trustType", if (gu) "gu" else "en"))
                Detail(bilingual(gu, "Chairperson", "પ્રમુખ"),
                    record.localizedText("chairpersonName", if (gu) "gu" else "en"))
                Detail(bilingual(gu, "Secretary", "મંત્રી"),
                    record.localizedText("secretaryName", if (gu) "gu" else "en"))
                Detail(bilingual(gu, "Address", "સરનામું"),
                    record.localizedText("address", if (gu) "gu" else "en"))
                Detail(bilingual(gu, "Services", "સેવાઓ"),
                    record.localizedText("services", if (gu) "gu" else "en"))
                if (record.text("category") == "masjids") {
                    Heading(bilingual(gu, "Proposed Azan / Jamat times", "સૂચિત અઝાન / જમાત સમય"))
                    institutionPrayers.forEach { prayer ->
                        Detail(prayerLabel(prayer, gu),
                            record.text("${prayer}Azan") + " / " + record.text("${prayer}Jamat"))
                    }
                }
                if (!approve) {
                    Text(bilingual(gu, "Reason for rejection", "નામંજૂરીનું કારણ"))
                    listOf(
                        "UNVERIFIED" to bilingual(gu, "Unverified", "અચકાસાયેલ"),
                        "INVALID" to bilingual(gu, "Invalid details", "ખોટી વિગતો"),
                        "DUPLICATE" to bilingual(gu, "Duplicate", "પુનરાવર્તિત નોંધ"),
                        "INAPPROPRIATE" to bilingual(gu, "Inappropriate", "અયોગ્ય")
                    ).forEach { (value, label) ->
                        Row {
                            RadioButton(selected = reason == value, enabled = !busy,
                                onClick = { onReason(value) })
                            Text(label)
                        }
                    }
                }
                Row {
                    Checkbox(checked = acknowledged, enabled = !busy,
                        onCheckedChange = onAcknowledged)
                    Text(bilingual(gu,
                        if (approve) "I verified the submitted information before approval"
                        else "I reviewed the submission before rejection",
                        if (approve) "મેં મંજૂરી પહેલાં રજૂ કરેલી માહિતી ચકાસી છે"
                        else "મેં નામંજૂરી પહેલાં નોંધની સમીક્ષા કરી છે"))
                }
            }
        },
        confirmButton = {
            TextButton(enabled = acknowledged && !busy, onClick = onConfirm) {
                Text(bilingual(gu, "Confirm", "પુષ્ટિ કરો"))
            }
        },
        dismissButton = {
            TextButton(enabled = !busy, onClick = onDismiss) {
                Text(bilingual(gu, "Cancel", "રદ કરો"))
            }
        }
    )
}

@Preview(showBackground = true, name = "Institution review — English")
@Composable
private fun InstitutionReviewEnglishPreview() {
    InstitutionReviewUi(false, 0,
        listOf(PublicRecord("preview-only", mapOf("name" to "Noor Masjid", "taluka" to "Bhuj",
            "cityVillage" to "Madhapar", "category" to "masjids", "revision" to 1))),
        false, false, null, "", false,
        onTab = {}, onRefresh = {}, onMore = {}, onDecision = { _, _ -> },
        onBack = {}, onHome = {})
}

@Preview(showBackground = true, name = "Institution review — Gujarati")
@Composable
private fun InstitutionReviewGujaratiPreview() {
    InstitutionReviewUi(true, 0,
        listOf(PublicRecord("preview-only", mapOf("name" to "નૂર મસ્જિદ", "taluka" to "Bhuj",
            "cityVillage" to "માધાપર", "category" to "masjids", "revision" to 1))),
        false, false, null, "", false,
        onTab = {}, onRefresh = {}, onMore = {}, onDecision = { _, _ -> },
        onBack = {}, onHome = {})
}
```

## `app/src/main/java/com/kutchmuslim/enterprise/features/religious/KmcInstitutionHistoryScreen.kt`

```kotlin
package com.kutchmuslim.enterprise.features.religious

import androidx.compose.runtime.*
import com.kutchmuslim.enterprise.features.shared.CallablePages
import com.kutchmuslim.enterprise.features.shared.PublicRecord
import com.kutchmuslim.enterprise.features.shared.bilingual
import com.kutchmuslim.enterprise.features.shared.isGujarati

/** Screen state only; all private reads and writes use owner-authorized callables. */
@Composable
internal fun KmcInstitutionHistoryScreen(onBack: () -> Unit, onHome: () -> Unit) {
    val gu = isGujarati()
    var tab by remember { mutableIntStateOf(0) }
    val category = when (tab) { 0 -> "masjids"; 1 -> "madresas"; else -> "trusts" }
    val pages = remember(category) {
        CallablePages("listMyInstitutionChangesV2", { mapOf("category" to category) })
    }
    var notice by remember { mutableStateOf("") }
    var selected by remember { mutableStateOf<PublicRecord?>(null) }
    var consent by remember { mutableStateOf<InstitutionHistoryRepository.ContactConsent?>(null) }
    var consentLoading by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var consentError by remember { mutableStateOf("") }
    var requestGeneration by remember { mutableIntStateOf(0) }

    LaunchedEffect(pages) { pages.load() }

    fun close() {
        requestGeneration++
        selected = null
        consent = null
        consentLoading = false
        consentError = ""
    }

    InstitutionHistoryUi(gu, tab, pages.rows, pages.loading, pages.more, pages.error,
        notice = notice,
        onTab = { next ->
            if (!busy) { close(); tab = next; notice = "" }
        },
        onRefresh = pages::refresh,
        onMore = pages::load,
        onContact = { record ->
            if (!busy) {
                selected = record
                consent = null
                consentLoading = true
                consentError = ""
                val generation = ++requestGeneration
                InstitutionHistoryRepository.getConsent(category, record.text("institutionId")) { value, ok ->
                    if (generation == requestGeneration) {
                        consentLoading = false
                        consent = value
                        if (!ok) consentError = bilingual(gu,
                            "Unable to access this institution. You must be its owner.",
                            "આ સંસ્થા ઉપલબ્ધ નથી. તમે તેના માલિક હોવા જરૂરી છે.")
                    }
                }
            }
        },
        onBack = onBack, onHome = onHome)

    selected?.let { record ->
        InstitutionContactConsentUi(gu, consent, consentLoading, busy, consentError,
            onPublish = { publish ->
                val current = consent
                if (!busy && current != null) {
                    busy = true
                    consentError = ""
                    val generation = requestGeneration
                    InstitutionHistoryRepository.saveConsent(category, record.text("institutionId"),
                        current, publish) { ok ->
                        if (generation == requestGeneration) {
                            busy = false
                            if (ok) {
                                close()
                                notice = bilingual(gu, "Phone visibility updated", "ફોનની ગોપનીયતા સુધારાઈ")
                                ReligiousData.invalidate(category)
                            } else consentError = bilingual(gu,
                                "Unable to save. Refresh and verify ownership or consent status.",
                                "સાચવી શકાયું નથી. માલિકી અથવા સંમતિ ફરી તપાસો.")
                        }
                    }
                }
            },
            onClose = { if (!busy) close() })
    }
}
```

## `app/src/main/java/com/kutchmuslim/enterprise/features/religious/KmcInstitutionReviewScreen.kt`

```kotlin
package com.kutchmuslim.enterprise.features.religious

import androidx.compose.runtime.*
import com.kutchmuslim.enterprise.features.shared.CallablePages
import com.kutchmuslim.enterprise.features.shared.PublicRecord
import com.kutchmuslim.enterprise.features.shared.bilingual
import com.kutchmuslim.enterprise.features.shared.isGujarati

/** State/controller only. Review decisions are server-authorized and revision-checked. */
@Composable
internal fun KmcInstitutionReviewScreen(onBack: () -> Unit, onHome: () -> Unit) {
    val gu = isGujarati()
    var tab by remember { mutableIntStateOf(0) }
    val category = when (tab) { 0 -> "masjids"; 1 -> "madresas"; else -> "trusts" }
    val pages = remember(category) {
        CallablePages("listPendingInstitutionChangesV2", { mapOf("category" to category) })
    }
    var selected by remember { mutableStateOf<Pair<PublicRecord, String>?>(null) }
    var rejectionReason by remember { mutableStateOf("UNVERIFIED") }
    var acknowledged by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var notice by remember { mutableStateOf("") }

    LaunchedEffect(pages) { pages.load() }

    InstitutionReviewUi(
        gu = gu, tab = tab, rows = pages.rows, loading = pages.loading,
        more = pages.more, error = pages.error, notice = notice, busy = busy,
        onTab = { if (!busy) { tab = it; selected = null; notice = "" } },
        onRefresh = pages::refresh, onMore = pages::load,
        onDecision = { row, action ->
            if (!busy) {
                selected = row to action
                acknowledged = false
                rejectionReason = "UNVERIFIED"
            }
        },
        onBack = onBack, onHome = onHome
    )
    selected?.let { (record, action) ->
        InstitutionReviewDecisionUi(
            gu = gu, record = record, action = action,
            reason = rejectionReason, acknowledged = acknowledged, busy = busy,
            onReason = { rejectionReason = it },
            onAcknowledged = { acknowledged = it },
            onConfirm = {
                if (!busy && acknowledged) {
                    busy = true
                    notice = ""
                    val revision = (record.fields["revision"] as? Number)?.toInt() ?: 0
                    InstitutionReviewRepository.decide(
                        id = record.id, revision = revision, action = action,
                        reason = if (action == "reject") rejectionReason else null
                    ) { success ->
                        busy = false
                        if (success) {
                            selected = null
                            pages.refresh()
                            notice = bilingual(gu, "Decision recorded", "નિર્ણય નોંધાયો")
                        } else {
                            notice = bilingual(gu,
                                "Decision could not be saved. Refresh and check your permission.",
                                "નિર્ણય સાચવી શકાયો નથી. રિફ્રેશ કરો અને અધિકાર તપાસો.")
                        }
                    }
                }
            },
            onDismiss = { if (!busy) selected = null }
        )
    }
}
```

## `app/src/main/java/com/kutchmuslim/enterprise/features/religious/KmcReligiousScreen.kt`

```kotlin
package com.kutchmuslim.enterprise.features.religious

import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.functions.FirebaseFunctions
import com.kutchmuslim.enterprise.core.common.bilingual.BilingualText
import com.kutchmuslim.enterprise.features.bilingual.BilingualConversionRepository
import com.kutchmuslim.enterprise.features.shared.*
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.UUID

/** Screen coordinator only. All composable content lives in ReligiousUi.kt. */
@Composable
fun KmcReligiousScreen(uid: String, onBack: () -> Unit, onHome: () -> Unit) {
    val gu = isGujarati()
    val context = LocalContext.current
    var tab by remember { mutableIntStateOf(0) }
    var taluka by remember { mutableStateOf("") }
    var village by remember { mutableStateOf("") }
    var search by remember { mutableStateOf("") }
    var rows by remember(tab) { mutableStateOf<List<PublicRecord>>(emptyList()) }
    var loading by remember(tab) { mutableStateOf(true) }
    var error by remember(tab) { mutableStateOf<String?>(null) }
    var nextCursor by remember(tab) { mutableStateOf<String?>(null) }
    var reload by remember { mutableIntStateOf(0) }
    var selected by remember { mutableStateOf<PublicRecord?>(null) }
    var editing by remember { mutableStateOf<PublicRecord?>(null) }
    var editorOpen by remember { mutableStateOf(false) }
    var notice by remember { mutableStateOf("") }
    var reviewMode by remember { mutableStateOf(false) }
    var historyMode by remember { mutableStateOf(false) }
    var canReview by remember(uid) { mutableStateOf(false) }
    LaunchedEffect(uid) {
        FirebaseAuth.getInstance().currentUser?.getIdTokenResult(true)
            ?.addOnSuccessListener { token ->
                if (FirebaseAuth.getInstance().currentUser?.uid == uid) {
                    canReview = token.claims["communityInstitutionReviewer"] == true
                }
            }
    }


    // All three categories use the same staging-only, reviewer-approved service.
    val collection: String? = when (tab) { 0 -> "masjids"; 1 -> "madresas"; 2 -> "trusts"; else -> null }
    DisposableEffect(collection, reload) {
        if (collection == null) {
            rows = emptyList(); error = null; nextCursor = null; loading = false
            onDispose { }
        } else {
            var active = true
            rows = emptyList(); nextCursor = null; loading = true; error = null
            ReligiousData.load(collection, force = reload > 0) { result, cursor, problem ->
                if (active) {
                    rows = result.orEmpty(); nextCursor = cursor
                    error = problem; loading = false
                }
            }
            onDispose { active = false }
        }
    }
    val shown = rows.filter {
        (taluka.isBlank() || it.text("taluka") == taluka) &&
            (village.isBlank() || it.text("cityVillage") == village) &&
            it.matchesAnyLanguage(search, "name", "area", "address", "services")
    }
    if (historyMode) {
        KmcInstitutionHistoryScreen(onBack = { historyMode = false }, onHome = onHome)
        return
    }
    if (reviewMode) {
        KmcInstitutionReviewScreen(onBack = { reviewMode = false }, onHome = onHome)
        return
    }
    ReligiousDirectoryUi(gu, tab, taluka, village, search, rows, shown, loading, error,
        notice = notice,
        hasMore = nextCursor != null,
        onMore = {
            val cursor = nextCursor
            val requestedCategory = collection
            if (!loading && cursor != null && requestedCategory != null) {
                loading = true
                ReligiousData.load(requestedCategory, cursor) { page, next, problem ->
                    if ((when (tab) { 0 -> "masjids"; 1 -> "madresas"; 2 -> "trusts"; else -> null }) == requestedCategory) {
                        if (page != null) {
                            val seen = rows.map { it.id }.toHashSet()
                            rows = rows + page.filter { seen.add(it.id) }
                        }
                        nextCursor = next
                        error = problem; loading = false
                    }
                }
            }
        },
        onTabChange = { tab = it; selected = null; editorOpen = false; notice = "" },
        onTalukaChange = { taluka = it; village = "" },
        onVillageChange = { village = it },
        onSearchChange = { search = it },
        onRefresh = { collection?.let(ReligiousData::invalidate); reload++; notice = "" },
        onDetails = { selected = it },
        onAdd = { editing = null; editorOpen = true },
        onBack = onBack,
        onHome = onHome,
        canReview = canReview,
        onReview = { reviewMode = true; selected = null; editorOpen = false },
        onHistory = { historyMode = true; selected = null; editorOpen = false })
    selected?.let { record ->
        InstitutionDetailUi(record, tab, gu,
            onClose = { selected = null },
            onEdit = { editing = record; selected = null; editorOpen = true },
            onDirections = { lat, lon ->
                runCatching {
                    context.startActivity(Intent(Intent.ACTION_VIEW,
                        Uri.parse("https://www.google.com/maps/dir/?api=1&destination=$lat,$lon")))
                }
            })
    }
    if (editorOpen && collection != null) {
        InstitutionEditor(uid, collection, editing, gu, { editorOpen = false }) {
            // A submitted change remains pending; do not imply it is published yet.
            editorOpen = false
            notice = bilingual(gu,
                "Submitted for approval. The directory changes only after review.",
                "મંજૂરી માટે મોકલ્યું. ચકાસણી પછી જ માહિતી યાદીમાં દેખાશે.")
        }
    }
}

/** Holds temporary form state and calls one validated, staging-only server submission. */
@Composable
private fun InstitutionEditor(
    uid: String, collection: String, existing: PublicRecord?, gu: Boolean,
    close: () -> Unit, saved: () -> Unit
) {
    val coroutineScope = rememberCoroutineScope()
    val conversion = remember { BilingualConversionRepository() }
    val jobs = remember { mutableMapOf<String, Job>() }
    val requestId = remember(collection, existing?.id) { UUID.randomUUID().toString() }
    val fields = institutionCommonFields.filter { collection != "trusts" || it.key != "waqfNo" } + when (collection) {
        "masjids" -> institutionMasjidFields
        "madresas" -> institutionMadresaFields
        "trusts" -> institutionTrustFields
        else -> emptyList()
    }
    val keys = listOf("name", "taluka", "cityVillage") + fields.map { it.key } +
        (if (collection == "masjids") institutionPrayers.flatMap { listOf("${it}Azan", "${it}Jamat") }
        else emptyList())
    val values = remember(existing?.id, collection) {
        mutableStateMapOf<String, String>().apply {
            keys.forEach { put(it, existing?.text(it).orEmpty()) }
        }
    }
    val drafts = remember(existing?.id, collection) {
        mutableStateMapOf<String, BilingualText>().apply {
            for (key in keys) if (InstitutionBilingualFields.allows(collection, key)) {
                put(key, BilingualText.fromDocument(existing?.fields.orEmpty(), key))
            }
        }
    }
    DisposableEffect(collection, existing?.id) {
        onDispose { jobs.values.forEach { it.cancel() }; jobs.clear() }
    }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var requestedTime by remember { mutableStateOf<String?>(null) }
    fun value(key: String) = values[key].orEmpty()
    fun onChange(key: String, text: String) {
        values[key] = text
        if (key == "taluka") values["cityVillage"] = ""
        if (!InstitutionBilingualFields.allows(collection, key)) return
        jobs.remove(key)?.cancel()
        val original = BilingualText.fromInput(text)
        drafts[key] = original
        val spec = InstitutionBilingualFields.spec(key) ?: return
        if (original.sourceLanguage !in setOf("en", "gu") || original.originalText.length < 2 ||
            original.originalText.length > spec.second) return
        jobs[key] = coroutineScope.launch {
            delay(650)
            val suggestion = conversion.suggest(original.originalText, spec.first)
            if (drafts[key] == original) {
                drafts[key] = if (suggestion == null) original.copy(counterpartStatus = "unavailable")
                else original.withSuggestion(suggestion)
            }
        }
    }
    fun save() {
        if (busy) return
        if (FirebaseAuth.getInstance().currentUser?.uid != uid) {
            error = bilingual(gu, "Sign in again", "ફરી લૉગિન કરો"); return
        }
        if (listOf("name", "taluka", "cityVillage").any { value(it).isBlank() }) {
            error = bilingual(gu, "Name, Taluka and Village are required", "નામ, તાલુકો અને ગામ જરૂરી છે"); return
        }
        if ((value("latitude").isNotBlank() || value("longitude").isNotBlank()) &&
            coordinates(PublicRecord("", mapOf("latitude" to value("latitude"),
                "longitude" to value("longitude")))) == null) {
            error = bilingual(gu, "Enter valid coordinates", "સાચા અક્ષાંશ અને રેખાંશ દાખલ કરો"); return
        }
        if (value("contactNo").isNotBlank() && !MigrationRules.validPhone(value("contactNo"))) {
            error = bilingual(gu, "Enter a 10-digit contact number", "૧૦ અંકનો સંપર્ક નંબર દાખલ કરો"); return
        }
        val bilingualPairs = mutableMapOf<String, Map<String, String>>()
        for ((key, draft) in drafts) {
            if (value(key).isBlank() || draft.originalText != value(key).trim()) continue
            val target = if (draft.sourceLanguage == "en") "gu" else "en"
            if (draft.counterpart.isNotBlank() && BilingualText.detectLanguage(draft.counterpart) != target) {
                error = bilingual(gu, "Check the other-language spelling", "બીજી ભાષાની જોડણી તપાસો"); return
            }
            if (draft.sourceLanguage in setOf("en", "gu")) bilingualPairs[key] = draft.toPayload()
        }
        busy = true
        error = ""
        val payload = mutableMapOf<String, Any>(
            "category" to collection,
            "requestId" to requestId,
            "values" to values.mapValues { it.value.trim() },
            "bilingualFields" to bilingualPairs
        )
        if (existing != null) {
            payload["institutionId"] = existing.id
            payload["baseRevision"] = existing.text("revision").toIntOrNull() ?: 0
        }
        FirebaseFunctions.getInstance("asia-south1")
            .getHttpsCallable("submitInstitutionChangeV2")
            .call(payload)
            .addOnSuccessListener { busy = false; saved() }
            .addOnFailureListener {
                busy = false
                error = it.localizedMessage ?: bilingual(gu, "Unable to submit", "મોકલવામાં સમસ્યા")
            }
    }
    InstitutionEditorUi(collection, existing, gu, values, drafts, busy, error,
        onValueChange = ::onChange,
        onCounterpartChange = { key, counterpart ->
            val existingDraft = drafts[key] ?: BilingualText.fromInput(value(key))
            drafts[key] = existingDraft.withManualCounterpart(counterpart)
            jobs.remove(key)?.cancel()
        },
        onTime = { requestedTime = it },
        onSave = ::save,
        onClose = close)
    InstitutionTimePickerUi(
        field = requestedTime,
        initialMinute = requestedTime?.let { prayerMinute(value(it)) } ?: 360,
        onPicked = { field, formatted -> values[field] = formatted; requestedTime = null },
        onDismiss = { requestedTime = null }
    )
}
```

## `app/src/main/java/com/kutchmuslim/enterprise/features/religious/ReligiousData.kt`

```kotlin
package com.kutchmuslim.enterprise.features.religious

import com.google.firebase.functions.FirebaseFunctions
import com.kutchmuslim.enterprise.features.shared.PublicRecord
import java.util.Calendar
import java.util.Locale
import kotlin.math.*

/** Paginated, privacy-reviewed institution directory. No direct Firestore client access. */
internal object ReligiousData {
    private const val CACHE_MS = 7L * 24 * 60 * 60 * 1000
    private data class Page(val savedAt: Long, val rows: List<PublicRecord>, val next: String?)
    private val cache = mutableMapOf<String, Page>()

    fun load(
        collection: String,
        cursor: String = "",
        force: Boolean = false,
        done: (List<PublicRecord>?, String?, String?) -> Unit
    ) {
        if (collection !in setOf("masjids", "madresas", "trusts")) {
            done(null, null, "Institution category is unavailable")
            return
        }
        val key = "$collection:$cursor"
        val prior = cache[key]
        if (!force && prior != null && System.currentTimeMillis() - prior.savedAt < CACHE_MS) {
            done(prior.rows, prior.next, null)
            return
        }
        FirebaseFunctions.getInstance("asia-south1")
            .getHttpsCallable("listCommunityInstitutionsV2")
            .call(mapOf("category" to collection, "cursor" to cursor, "limit" to 30))
            .addOnSuccessListener { result ->
                val payload = result.data as? Map<*, *>
                val raw = payload?.get("records") as? List<*>
                if (raw == null) {
                    done(null, null, "Invalid institution directory response")
                    return@addOnSuccessListener
                }
                val records = raw.mapNotNull { item ->
                    val row = item as? Map<*, *> ?: return@mapNotNull null
                    val id = row["id"] as? String ?: return@mapNotNull null
                    val fields = row.entries.mapNotNull { (k, v) ->
                        if (k is String) k to v else null
                    }.toMap()
                    PublicRecord(id, fields)
                }
                val next = payload["cursor"] as? String
                cache[key] = Page(System.currentTimeMillis(), records, next)
                done(records, next, null)
            }
            .addOnFailureListener { error ->
                done(prior?.rows, prior?.next, error.localizedMessage ?: "Institution directory unavailable")
            }
    }

    fun invalidate(collection: String) { cache.keys.removeAll { it.startsWith("$collection:") } }
}

internal fun coordinates(record: PublicRecord): Pair<Double, Double>? {
    val lat = record.text("latitude").toDoubleOrNull() ?: return null
    val lon = record.text("longitude").toDoubleOrNull() ?: return null
    return if (lat.isFinite() && lon.isFinite() && lat in -90.0..90.0 && lon in -180.0..180.0)
        lat to lon else null
}

internal fun distanceMeters(a: Double, b: Double, c: Double, d: Double): Double {
    val x = Math.toRadians(c - a)
    val y = Math.toRadians(d - b)
    val h = sin(x / 2).pow(2) + cos(Math.toRadians(a)) * cos(Math.toRadians(c)) * sin(y / 2).pow(2)
    return 6371000 * 2 * atan2(sqrt(h.coerceIn(0.0, 1.0)), sqrt((1 - h).coerceIn(0.0, 1.0)))
}

internal fun prayerMinute(raw: String): Int? {
    val match = Regex("^(\\d{1,2}):(\\d{2})\\s*(AM|PM)?$", RegexOption.IGNORE_CASE)
        .matchEntire(raw.trim()) ?: return null
    var hour = match.groupValues[1].toInt()
    val minute = match.groupValues[2].toInt()
    val suffix = match.groupValues[3].uppercase(Locale.ROOT)
    if (minute !in 0..59 || (suffix.isEmpty() && hour !in 0..23) ||
        (suffix.isNotEmpty() && hour !in 1..12)) return null
    if (suffix.isNotEmpty()) hour = hour % 12 + if (suffix == "PM") 12 else 0
    return hour * 60 + minute
}

internal fun nextPrayer(record: PublicRecord, now: Calendar = Calendar.getInstance()): Pair<String, String>? {
    val current = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE)
    for (offset in 0..1) {
        val day = (now.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, offset) }
        val keys = listOf("fajr", if (day.get(Calendar.DAY_OF_WEEK) == Calendar.FRIDAY) "juma" else "zuhr",
            "asr", "maghrib", "isha")
        val next = keys.mapNotNull { key ->
            prayerMinute(record.text("${key}Jamat"))?.let {
                Triple(key, it, record.text("${key}Jamat"))
            }
        }.filter { offset > 0 || it.second > current }.minByOrNull { it.second }
        if (next != null) return next.first to next.third
    }
    return null
}

internal fun prayerLabel(key: String, gu: Boolean) = if (!gu) key.replaceFirstChar(Char::uppercase) else when (key) {
    "fajr" -> "ફજર"; "zuhr" -> "ઝુહર"; "asr" -> "અસર"
    "maghrib" -> "મગરિબ"; "isha" -> "ઇશા"; else -> "જુમા"
}
```

## `app/src/main/java/com/kutchmuslim/enterprise/features/religious/ReligiousUi.kt`

```kotlin
package com.kutchmuslim.enterprise.features.religious

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.kutchmuslim.enterprise.features.registration.RegistrationCatalog
import com.kutchmuslim.enterprise.features.bilingual.BilingualEntryUi
import com.kutchmuslim.enterprise.core.common.bilingual.BilingualText
import com.kutchmuslim.enterprise.features.shared.*

internal val institutionPrayers = listOf("fajr", "zuhr", "asr", "maghrib", "isha", "juma")
internal data class InstitutionField(val key: String, val en: String, val gu: String, val numeric: Boolean = false)
internal val institutionCommonFields = listOf(
    InstitutionField("waqfNo", "Waqf number", "વકફ નંબર"),
    InstitutionField("contactNo", "Contact number", "સંપર્ક નંબર"),
    InstitutionField("latitude", "Latitude", "અક્ષાંશ"),
    InstitutionField("longitude", "Longitude", "રેખાંશ")
)
internal val institutionMasjidFields = listOf(
    InstitutionField("area", "Area", "વિસ્તાર"),
    InstitutionField("imamName", "Imam", "ઇમામ"),
    InstitutionField("mutawalliName", "Mutawalli", "મુતવલ્લી"),
    InstitutionField("capacity", "Capacity", "ક્ષમતા", true)
)
internal val institutionTrustFields = listOf(
    InstitutionField("registrationNo", "Trust registration number", "ટ્રસ્ટ નોંધણી નંબર"),
    InstitutionField("trustType", "Trust type", "ટ્રસ્ટનો પ્રકાર"),
    InstitutionField("chairpersonName", "Chairperson", "પ્રમુખ"),
    InstitutionField("secretaryName", "Secretary", "મંત્રી"),
    InstitutionField("address", "Address", "સરનામું"),
    InstitutionField("services", "Services / activities", "સેવાઓ / પ્રવૃત્તિઓ"),
    InstitutionField("email", "Email", "ઇમેઇલ"),
    InstitutionField("website", "Website", "વેબસાઇટ")
)
internal val institutionMadresaFields = listOf(
    InstitutionField("maulanaName", "Maulana", "મૌલાના"),
    InstitutionField("courses", "Courses", "અભ્યાસક્રમ"),
    InstitutionField("totalStudents", "Total students", "કુલ વિદ્યાર્થીઓ", true),
    InstitutionField("madresaType", "Madresa type", "મદ્રેસાનો પ્રકાર"),
    InstitutionField("timings", "Timings", "સમય"),
    InstitutionField("morningTimings", "Morning timings", "સવારનો સમય"),
    InstitutionField("eveningTimings", "Evening timings", "સાંજનો સમય"),
    InstitutionField("email", "Email", "ઇમેઇલ"),
    InstitutionField("website", "Website", "વેબસાઇટ"),
    InstitutionField("facilities", "Facilities", "સુવિધાઓ")
)

/** Directory presentation, completely independent of Firebase and Android platform dialogs. */
@Composable
internal fun ReligiousDirectoryUi(
    gu: Boolean,
    tab: Int,
    taluka: String,
    village: String,
    search: String,
    rows: List<PublicRecord>,
    shown: List<PublicRecord>,
    loading: Boolean,
    error: String?,
    notice: String,
    hasMore: Boolean,
    onMore: () -> Unit,
    onTabChange: (Int) -> Unit,
    onTalukaChange: (String) -> Unit,
    onVillageChange: (String) -> Unit,
    onSearchChange: (String) -> Unit,
    onRefresh: () -> Unit,
    onDetails: (PublicRecord) -> Unit,
    onAdd: () -> Unit,
    onBack: () -> Unit,
    onHome: () -> Unit,
    canReview: Boolean = false,
    onReview: () -> Unit = {},
    onHistory: () -> Unit = {}
) {
    MemberScreen("Masjid / Madresa / Trust", "મસ્જિદ / મદ્રેસા / ટ્રસ્ટ", onBack, onHome,
        actions = {
            TextButton(onClick = onAdd) { Text("＋", color = KmcWhite) }
        }) {
        Tabs(listOf(bilingual(gu, "Masjid", "મસ્જિદ"), bilingual(gu, "Madresa", "મદ્રેસા"),
            bilingual(gu, "Trust", "ટ્રસ્ટ")), tab, onTabChange)
        OutlinedButton(onClick = onHistory, modifier = Modifier.padding(horizontal = 12.dp)) {
            Text(bilingual(gu, "My institution submissions", "મારી સંસ્થાની અરજીઓ"))
        }
        if (canReview) {
            OutlinedButton(onClick = onReview, modifier = Modifier.padding(horizontal = 12.dp)) {
                Text(bilingual(gu, "Review pending institution changes", "સંસ્થાના બાકી ફેરફારોની સમીક્ષા"))
            }
        }
        // Shared approved-only directory, including Trust.
        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.weight(1f)) {
                    SelectEntry(bilingual(gu, "Taluka", "તાલુકો"), taluka,
                        listOf("") + rows.map { it.text("taluka") }
                            .filter(String::isNotBlank).distinct().sorted(), onTalukaChange)
                }
                Box(Modifier.weight(1f)) {
                    SelectEntry(bilingual(gu, "Village", "ગામ"), village,
                        listOf("") + rows.filter { taluka.isBlank() || it.text("taluka") == taluka }
                            .map { it.text("cityVillage") }.filter(String::isNotBlank)
                            .distinct().sorted(), onVillageChange)
                }
            }
            EntryField(bilingual(gu, "Search name / area / services", "નામ / વિસ્તાર / સેવાઓ શોધો"),
                search, onSearchChange, 80)
            Text(bilingual(gu, "Loaded: ${shown.size} shown / ${rows.size} fetched",
                "લોડ થયેલ: ${shown.size} દર્શાવેલ / ${rows.size} મેળવેલ"), color = KmcMuted)
        }
        if (notice.isNotBlank()) {
            Text(notice, color = KmcMuted, modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp))
        }
        PublicList(shown, loading, hasMore, error, onRefresh, onMore) { record ->
            Panel {
                Heading(record.localizedText("name", if (gu) "gu" else "en"))
                Detail(bilingual(gu, "Location", "સ્થળ"),
                    listOf(record.localizedText("taluka", if (gu) "gu" else "en"),
                        record.localizedText("cityVillage", if (gu) "gu" else "en"),
                        record.localizedText("area", if (gu) "gu" else "en"),
                        record.localizedText("address", if (gu) "gu" else "en"))
                        .filter(String::isNotBlank).joinToString(" · "))
                if (tab == 0) nextPrayer(record)?.let {
                    Detail(bilingual(gu, "Next Jamat", "આગામી જમાત"),
                        prayerLabel(it.first, gu) + " · " + it.second)
                }
                OutlinedButton(onClick = { onDetails(record) }) {
                    Text(bilingual(gu, if (tab == 0) "Details & timings" else "Details",
                        if (tab == 0) "વિગતો અને સમય" else "વિગતો"))
                }
            }
        }
    }
}

@Composable
internal fun InstitutionDetailUi(
    record: PublicRecord,
    tab: Int,
    gu: Boolean,
    onClose: () -> Unit,
    onEdit: () -> Unit,
    onDirections: (Double, Double) -> Unit
) {
    AlertDialog(onDismissRequest = onClose, containerColor = KmcWhite,
        title = { Heading(record.localizedText("name", if (gu) "gu" else "en")) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(9.dp)) {
                Detail(bilingual(gu, "Taluka", "તાલુકો"), record.localizedText("taluka", if (gu) "gu" else "en"))
                Detail(bilingual(gu, "Village", "ગામ"), record.localizedText("cityVillage", if (gu) "gu" else "en"))
                (institutionCommonFields.filter { tab != 2 || it.key != "waqfNo" } + when (tab) {
                    0 -> institutionMasjidFields
                    1 -> institutionMadresaFields
                    2 -> institutionTrustFields
                    else -> emptyList()
                }).forEach { field ->
                    Detail(bilingual(gu, field.en, field.gu),
                        if (field.key in setOf("area", "imamName", "mutawalliName", "maulanaName",
                                "courses", "madresaType", "facilities", "trustType",
                                "chairpersonName", "secretaryName", "address", "services"))
                            record.localizedText(field.key, if (gu) "gu" else "en")
                        else record.text(field.key))
                }
                if (tab == 0) {
                    Heading(bilingual(gu, "Prayer · Azan · Jamat", "નમાઝ · અઝાન · જમાત"))
                    institutionPrayers.forEach { key ->
                        Detail(prayerLabel(key, gu),
                            "${record.text("${key}Azan").ifBlank { "—" }}  ·  " +
                                record.text("${key}Jamat").ifBlank { "—" })
                    }
                }
                PhoneDial(record.text("contactNo"))
                coordinates(record)?.let { (lat, lon) ->
                    OutlinedButton(onClick = { onDirections(lat, lon) }) {
                        Text(bilingual(gu, "Directions", "દિશા"))
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onEdit) { Text(bilingual(gu, "Suggest an update", "સુધારો સૂચવો")) }
        },
        dismissButton = {
            TextButton(onClick = onClose) { Text(bilingual(gu, "Close", "બંધ કરો")) }
        }
    )
}

@Composable
internal fun InstitutionEditorUi(
    collection: String,
    existing: PublicRecord?,
    gu: Boolean,
    values: Map<String, String>,
    drafts: Map<String, BilingualText>,
    busy: Boolean,
    error: String,
    onValueChange: (String, String) -> Unit,
    onCounterpartChange: (String, String) -> Unit,
    onTime: (String) -> Unit,
    onSave: () -> Unit,
    onClose: () -> Unit
) {
    val fields = institutionCommonFields.filter { collection != "trusts" || it.key != "waqfNo" } + when (collection) {
        "masjids" -> institutionMasjidFields
        "madresas" -> institutionMadresaFields
        "trusts" -> institutionTrustFields
        else -> emptyList()
    }
    fun value(key: String) = values[key].orEmpty()
    AlertDialog(onDismissRequest = { if (!busy) onClose() }, containerColor = KmcWhite,
        title = {
            Heading(bilingual(gu, if (existing == null) "Add institution" else "Update institution",
                if (existing == null) "સંસ્થા ઉમેરો" else "સંસ્થા સુધારો"))
        },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                BilingualEntryUi(
                    bilingual(gu, "Name", "નામ"), value("name"), drafts["name"], gu, 120,
                    onOriginalChange = { onValueChange("name", it) },
                    onCounterpartChange = { onCounterpartChange("name", it) }
                )
                SelectEntry(bilingual(gu, "Taluka", "તાલુકો"), value("taluka"),
                    RegistrationCatalog.taluka.map { it.id }) { onValueChange("taluka", it) }
                BilingualEntryUi(
                    bilingual(gu, "City / Village", "શહેર / ગામ"), value("cityVillage"),
                    drafts["cityVillage"], gu, 120,
                    onOriginalChange = { onValueChange("cityVillage", it) },
                    onCounterpartChange = { onCounterpartChange("cityVillage", it) }
                )
                fields.forEach { field ->
                    val label = bilingual(gu, field.en, field.gu)
                    if (InstitutionBilingualFields.allows(collection, field.key)) {
                        BilingualEntryUi(label, value(field.key), drafts[field.key], gu,
                            InstitutionBilingualFields.spec(field.key)?.second ?: 250,
                            multiline = field.key in setOf("courses", "facilities", "address", "services"),
                            onOriginalChange = { onValueChange(field.key, it) },
                            onCounterpartChange = { onCounterpartChange(field.key, it) })
                    } else {
                        EntryField(label, value(field.key),
                            { onValueChange(field.key, it) },
                            max = when (field.key) {
                                "contactNo" -> 10
                                "latitude", "longitude" -> 32
                                "waqfNo", "registrationNo" -> 90
                                "email" -> 160
                                "website" -> 250
                                "capacity", "totalStudents" -> 7
                                "timings", "morningTimings", "eveningTimings" -> 120
                                else -> 250
                            }, number = field.numeric)
                    }
                }
                if (collection == "masjids") institutionPrayers.forEach { key ->
                    Heading(prayerLabel(key, gu))
                    listOf("Azan", "Jamat").forEach { kind ->
                        val field = key + kind
                        Row {
                            TextButton(onClick = { onTime(field) }, modifier = Modifier.weight(1f)) {
                                Text((if (gu) if (kind == "Azan") "અઝાન" else "જમાત" else kind) +
                                    ": " + value(field).ifBlank { "—" })
                            }
                            TextButton(onClick = { onValueChange(field, "") }) { Text("×") }
                        }
                    }
                }
                if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error)
                Text(bilingual(gu,
                    "Changes are submitted for approval before appearing in the directory.",
                    "યાદીમાં ફેરફાર દેખાતા પહેલાં મંજૂરી માટે મોકલવામાં આવશે."),
                    color = KmcMuted)
            }
        },
        confirmButton = {
            Button(enabled = !busy, onClick = onSave) {
                Text(bilingual(gu, if (busy) "Submitting…" else "Submit for approval",
                    if (busy) "મોકલાઈ રહ્યું છે…" else "મંજૂરી માટે મોકલો"))
            }
        },
        dismissButton = {
            TextButton(enabled = !busy, onClick = onClose) {
                Text(bilingual(gu, "Cancel", "રદ કરો"))
            }
        }
    )
}
```

## `app/src/main/java/com/kutchmuslim/enterprise/features/settings/KmcSettingsScreen.kt`

```kotlin
package com.kutchmuslim.enterprise.features.settings

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import com.google.firebase.auth.FirebaseAuth
import com.kutchmuslim.enterprise.features.shared.bilingual
import com.kutchmuslim.enterprise.features.shared.isGujarati

/** State and OS integration only. No direct member-data writes. */
@Composable
fun KmcSettingsScreen(
    verifiedUid: String,
    onProfile: () -> Unit,
    onSignOut: () -> Unit,
    onBack: () -> Unit,
    onHome: () -> Unit
) {
    val gu = isGujarati()
    val context = LocalContext.current
    var logoutConfirm by remember { mutableStateOf(false) }
    var notice by remember { mutableStateOf("") }

    SettingsUi(
        gu = gu,
        notificationNotice = notice,
        showLogoutConfirmation = logoutConfirm,
        onProfile = {
            if (FirebaseAuth.getInstance().currentUser?.uid == verifiedUid) onProfile()
        },
        onNotifications = {
            val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                    putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                }
            } else {
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.parse("package:${context.packageName}"))
            }
            val opened = runCatching { context.startActivity(intent) }.isSuccess
            notice = if (opened) "" else bilingual(gu,
                "Android settings could not be opened.",
                "એન્ડ્રોઇડ સેટિંગ્સ ખોલી શકાયાં નથી.")
        },
        onRequestLogout = { logoutConfirm = true },
        onCancelLogout = { logoutConfirm = false },
        onConfirmLogout = {
            logoutConfirm = false
            onSignOut()
        },
        onBack = onBack,
        onHome = onHome
    )
}
```

## `app/src/main/java/com/kutchmuslim/enterprise/features/settings/SettingsUi.kt`

```kotlin
package com.kutchmuslim.enterprise.features.settings

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.kutchmuslim.enterprise.features.shared.*

/** UI-only Settings; account permissions are never determined by client toggles. */
@Composable
internal fun SettingsUi(
    gu: Boolean,
    notificationNotice: String,
    showLogoutConfirmation: Boolean,
    onProfile: () -> Unit,
    onNotifications: () -> Unit,
    onRequestLogout: () -> Unit,
    onCancelLogout: () -> Unit,
    onConfirmLogout: () -> Unit,
    onBack: () -> Unit,
    onHome: () -> Unit
) {
    MemberScreen("Settings", "સેટિંગ્સ", onBack, onHome) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Panel {
                Heading(bilingual(gu, "Account & privacy", "ખાતું અને ગોપનીયતા"))
                Text(bilingual(gu,
                    "Manage your profile and explicit directory-sharing permissions. Changes are verified by the server.",
                    "તમારી પ્રોફાઇલ અને જાહેર યાદીની સંમતિ સંભાળો. ફેરફારો સર્વર દ્વારા ચકાસવામાં આવે છે."),
                    color = KmcMuted)
                ActionButton(bilingual(gu, "Open my profile and privacy", "મારી પ્રોફાઇલ અને ગોપનીયતા"), onProfile)
            }
            Panel {
                Heading(bilingual(gu, "Device notifications", "ફોનની સૂચનાઓ"))
                Text(bilingual(gu,
                    "Open Android settings to control this app's notifications. Community push alerts and notification subscriptions are not enabled yet.",
                    "આ એપની સૂચનાઓ માટે એન્ડ્રોઇડ સેટિંગ્સ ખોલો. સમુદાયની પુશ સૂચનાઓ અને સભ્યપદ હજી ચાલુ નથી."),
                    color = KmcMuted)
                OutlinedButton(onClick = onNotifications) {
                    Text(bilingual(gu, "Open Android notification settings", "એન્ડ્રોઇડ સૂચના સેટિંગ્સ ખોલો"), color = KmcBlue)
                }
                if (notificationNotice.isNotBlank()) Text(notificationNotice, color = KmcMuted)
            }
            Panel {
                Heading(bilingual(gu, "Account security", "ખાતાની સુરક્ષા"))
                Text(bilingual(gu,
                    "Password recovery and phone-number changes are not enabled for self-service. Do not send your Member ID, OTP or password to anyone.",
                    "પાસવર્ડ પુનઃપ્રાપ્તિ અને ફોન નંબરના ફેરફારની સ્વસેવા હજી ચાલુ નથી. તમારો સભ્ય નંબર, OTP કે પાસવર્ડ કોઈને ન આપો."),
                    color = KmcMuted)
                OutlinedButton(onClick = onRequestLogout) {
                    Text(bilingual(gu, "Sign out", "લૉગઆઉટ"), color = KmcBlue)
                }
            }
        }
    }
    if (showLogoutConfirmation) AlertDialog(
        onDismissRequest = onCancelLogout,
        title = { Text(bilingual(gu, "Sign out?", "લૉગઆઉટ કરવું છે?")) },
        text = { Text(bilingual(gu,
            "Your active session will end on this device.",
            "આ ફોન પર તમારું હાલનું સેશન બંધ થશે.")) },
        confirmButton = {
            TextButton(onClick = onConfirmLogout) { Text(bilingual(gu, "Sign out", "લૉગઆઉટ")) }
        },
        dismissButton = {
            TextButton(onClick = onCancelLogout) { Text(bilingual(gu, "Cancel", "રદ કરો")) }
        }
    )
}

@Preview(showBackground = true, name = "Settings English")
@Composable
private fun SettingsEnglishPreview() = SettingsUi(false, "", false,
    {}, {}, {}, {}, {}, {}, {})

@Preview(showBackground = true, name = "Settings Gujarati")
@Composable
private fun SettingsGujaratiPreview() = SettingsUi(true, "", false,
    {}, {}, {}, {}, {}, {}, {})
```

## `app/src/test/java/com/kutchmuslim/enterprise/features/help/HelpSectionTest.kt`

```kotlin
package com.kutchmuslim.enterprise.features.help

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HelpSectionTest {
    @Test fun emergencyIncludesBloodAndAmbulanceOnly() {
        assertEquals(listOf(HelpCategory.BLOOD, HelpCategory.AMBULANCE), KmcHelpSection.EMERGENCY.categories())
    }

    @Test fun assistanceTabsMatchApprovedOrder() {
        assertEquals(listOf(HelpCategory.DOCTORS, HelpCategory.LAWYERS, HelpCategory.LEGAL),
            KmcHelpSection.ASSISTANCE.categories())
    }

    @Test fun lawyerAndLegalHaveSeparateDirectoryTabs() {
        assertEquals(3, HelpCategory.LAWYERS.serverTab)
        assertEquals(4, HelpCategory.LEGAL.serverTab)
    }

    @Test fun helpShowsAllFiveIndependentServices() {
        assertEquals(5, KmcHelpSection.ALL.categories().size)
        assertTrue(KmcHelpSection.ALL.categories().contains(HelpCategory.DOCTORS))
    }
}
```

## `functions/institution_history_consent.test.js`

```javascript
"use strict";
const {test} = require("node:test");
const assert = require("node:assert/strict");
const Module = require("node:module");
const {parseInstitutionHistoryRequest, institutionHistoryProjection,
  parseInstitutionContactRequest, verifiedInstitutionContact,
  institutionProjection} = require("./institution_policy");

const OWNER = "member-uid-100";
const OTHER = "member-uid-200";
class HttpsError extends Error {
  constructor(code, message) {super(message); this.code = code;}
}
const original = Module._load;
Module._load = function(id, parent, isMain) {
  if (id === "firebase-functions/v2/https") return {onCall: (_, handler) => handler, HttpsError};
  if (id === "firebase-admin/auth") return {getAuth: () => {throw Error("Test inject auth");}};
  if (id === "firebase-admin/firestore") return {getFirestore: () => {throw Error("Test inject DB");},
    FieldValue: {serverTimestamp: () => "NOW"}, FieldPath: {documentId: () => "__name__"}};
  return original.call(this, id, parent, isMain);
};
let api;
try {delete require.cache[require.resolve("./institutions")]; api = require("./institutions");}
finally {Module._load = original;}
const saved = Object.fromEntries(["GCLOUD_PROJECT", "KMC_ENABLE_INSTITUTIONS_V2",
  "KMC_INSTITUTIONS_STAGING_PROJECT_ID"].map(key => [key, process.env[key]]));
process.env.GCLOUD_PROJECT = "kmc-isolated-step38";
process.env.KMC_ENABLE_INSTITUTIONS_V2 = "true";
process.env.KMC_INSTITUTIONS_STAGING_PROJECT_ID = "kmc-isolated-step38";
process.on("exit", () => {for (const [key, value] of Object.entries(saved)) {
  if (value === undefined) delete process.env[key]; else process.env[key] = value;
}});
function profile(uid) {
  return {uid, memberId: uid === OWNER ? "12345678" : "12345679",
    mobile: "9876543210", accountStatus: "active", accountActivated: true,
    phoneOwnershipVerified: true};
}
function identity(uid) {
  return {uid, disabled: false, email: `${uid === OWNER ? "12345678" : "12345679"}@kutchmuslim.com`,
    phoneNumber: "+919876543210", customClaims: {}};
}
function submission(uid, status = "Pending") {
  return {uid, category: "masjids", status, revision: 1,
    values: {name: "Noor Masjid", taluka: "Bhuj", cityVillage: "Madhapar",
      contactNo: "9876543210", email: "private@example.com"},
    bilingualFields: {}, rejectReason: status === "Rejected" ? "INVALID" : null};
}
function institution(uid = OWNER) {
  return {name: "Noor Masjid", taluka: "Bhuj", cityVillage: "Madhapar",
    status: "Approved", revision: 1, ownerUid: uid, contactNo: "9876543210",
    email: "private@example.com", publicContactConsent: false};
}
function fixture() {
  const rows = new Map([
    [`users/${OWNER}`, profile(OWNER)], [`users/${OTHER}`, profile(OTHER)],
    ["enterpriseInstitutionSubmissionsV2/one", submission(OWNER)],
    ["enterpriseInstitutionSubmissionsV2/two", submission(OTHER)],
    ["enterpriseInstitutionSubmissionsV2/three", submission(OWNER, "Rejected")],
    ["masjids/community-one", institution()]
  ]);
  const doc = path => ({id: path.split("/").at(-1), path, get: async () => snapshot(path)});
  const snapshot = path => ({id: path.split("/").at(-1), exists: rows.has(path), data: () => rows.get(path)});
  const query = (collection, after = "", limit = 40, predicates = []) => ({
    where: (field, op, value) => {
      assert.equal(op, "=="); return query(collection, after, limit, [...predicates, [field, value]]);
    },
    orderBy: () => query(collection, after, limit, predicates),
    startAfter: cursor => query(collection, cursor, limit, predicates),
    limit: n => query(collection, after, n, predicates),
    get: async () => {
      const docs = [...rows].filter(([path, item]) => path.startsWith(`${collection}/`) &&
        path.slice(collection.length + 1) > after &&
        predicates.every(([field, expected]) => field.split(".").reduce((v, key) => v?.[key], item) === expected))
        .sort(([a], [b]) => a.localeCompare(b)).slice(0, limit)
        .map(([path, item]) => ({id: path.split("/").at(-1), data: () => item}));
      return {docs, size: docs.length};
    }
  });
  const db = {
    collection: name => ({doc: id => doc(`${name}/${id}`), where: (field, op, v) => query(name).where(field, op, v)}),
    runTransaction: async fn => fn({get: async ref => snapshot(ref.path),
      update: (ref, patch) => rows.set(ref.path, {...rows.get(ref.path), ...patch})})
  };
  const auth = {getUser: async uid => identity(uid)};
  const history = api.createListMyInstitutionChangesCallable({db, auth});
  const get = api.createGetMyInstitutionContactConsentCallable({db, auth});
  const set = api.createSetMyInstitutionContactConsentCallable({db, auth});
  const request = (uid, data) => ({auth: uid ? {uid} : null, data});
  return {rows, request, history, get, set};
}

test("owner history validates category, cursor, limit and disallows client-selected UID", () => {
  assert.equal(parseInstitutionHistoryRequest({category: "users", limit: 20}), null);
  assert.equal(parseInstitutionHistoryRequest({category: "masjids", limit: 21}), null);
  assert.equal(parseInstitutionHistoryRequest({category: "masjids", limit: 10, uid: OTHER}), null);
  assert.equal(parseInstitutionHistoryRequest({category: "masjids", limit: 10, cursor: "../"}), null);
  assert.equal(parseInstitutionHistoryRequest({category: "masjids", limit: 20}).limit, 20);
});
test("history projection omits phone, email, reviewer and owner UIDs", () => {
  const item = {...submission(OWNER, "Rejected"), reviewedByUid: OTHER};
  const row = institutionHistoryProjection(item, "one");
  assert.equal(row.status, "Rejected");
  assert.equal(row.rejectReason, "INVALID");
  for (const secret of ["contactNo", "email", "uid", "reviewedByUid", "values"])
    assert.equal(row[secret], undefined);
});
test("history is owner-scoped, includes own rejection reason only", async () => {
  const {history, request} = fixture();
  const result = await history(request(OWNER, {category: "masjids", limit: 20}));
  assert.deepEqual(result.records.map(r => r.id), ["one", "three"]);
  assert.equal(result.records[1].rejectReason, "INVALID");
  assert.equal(result.cursor, null);
});
test("history rejects other-account identity and unauthenticated calls", async () => {
  const {history, request} = fixture();
  await assert.rejects(history(request(null, {category: "masjids", limit: 20})),
    e => e.code === "unauthenticated");
  const result = await history(request(OTHER, {category: "masjids", limit: 20}));
  assert.deepEqual(result.records.map(r => r.id), ["two"]);
});
test("history paginates without disclosing another owner's rows", async () => {
  const {history, request, rows} = fixture();
  for (let i = 0; i < 27; i++) rows.set(`enterpriseInstitutionSubmissionsV2/z-${i.toString().padStart(2,"0")}`,
    submission(OWNER));
  const first = await history(request(OWNER, {category: "masjids", limit: 20}));
  assert.equal(first.records.length, 20);
  assert.equal(first.cursor, "z-17");
  const second = await history(request(OWNER, {category: "masjids", limit: 20, cursor: first.cursor}));
  assert.equal(second.records.length, 9);
  assert.equal(second.cursor, null);
});
test("contact request requires strict fields and consent revision", () => {
  assert.equal(parseInstitutionContactRequest({category: "masjids", id: "community-one", uid: OTHER}), null);
  assert.equal(parseInstitutionContactRequest({category: "masjids", id: "community-one"}).id, "community-one");
  assert.equal(parseInstitutionContactRequest({category: "masjids", id: "community-one",
    publicConsent: true, consentRevision: -1}, true), null);
  assert.equal(parseInstitutionContactRequest({category: "masjids", id: "community-one",
    publicConsent: true, consentRevision: 0}, true).publicConsent, true);
});
test("public institution projection never exposes email and hides unconsented phone", () => {
  const row = institutionProjection(institution(), "community-one", "masjids");
  assert.equal(row.email, undefined);
  assert.equal(row.contactNo, undefined);
});
test("verified phone must exactly match the authenticated owner's phone", () => {
  assert.equal(verifiedInstitutionContact(OWNER, identity(OWNER), institution()), true);
  assert.equal(verifiedInstitutionContact(OWNER, identity(OWNER), {...institution(), contactNo: "9999999999"}), false);
  assert.equal(verifiedInstitutionContact(OWNER, identity(OTHER), institution()), false);
});
test("only owner can read consent state, never actual contact number", async () => {
  const {get, request} = fixture();
  const state = await get(request(OWNER, {category: "masjids", id: "community-one"}));
  assert.deepEqual(state, {publicConsent: false, verifiedContact: true, hasContact: true, consentRevision: 0});
  await assert.rejects(get(request(OTHER, {category: "masjids", id: "community-one"})),
    e => e.code === "permission-denied");
});
test("owner can publish verified phone, then revoke consent", async () => {
  const {set, request, rows} = fixture();
  const published = await set(request(OWNER, {category: "masjids", id: "community-one",
    publicConsent: true, consentRevision: 0}));
  assert.equal(published.consentRevision, 1);
  assert.equal(institutionProjection(rows.get("masjids/community-one"), "community-one", "masjids").contactNo, "9876543210");
  await set(request(OWNER, {category: "masjids", id: "community-one",
    publicConsent: false, consentRevision: 1}));
  assert.equal(institutionProjection(rows.get("masjids/community-one"), "community-one", "masjids").contactNo, undefined);
});
test("unverified institution phone cannot be published, even by its owner", async () => {
  const {set, request, rows} = fixture();
  rows.set("masjids/community-one", {...institution(), contactNo: "9999999999"});
  await assert.rejects(set(request(OWNER, {category: "masjids", id: "community-one",
    publicConsent: true, consentRevision: 0})), e => e.code === "permission-denied");
});
test("non-owner cannot change consent, even for revocation", async () => {
  const {set, request} = fixture();
  await assert.rejects(set(request(OTHER, {category: "masjids", id: "community-one",
    publicConsent: false, consentRevision: 0})), e => e.code === "permission-denied");
});
test("stale revision cannot overwrite newer consent", async () => {
  const {set, request} = fixture();
  await set(request(OWNER, {category: "masjids", id: "community-one",
    publicConsent: true, consentRevision: 0}));
  await assert.rejects(set(request(OWNER, {category: "masjids", id: "community-one",
    publicConsent: false, consentRevision: 0})), e => e.code === "failed-precondition");
});
test("staging-only services refuse production project", async () => {
  const {history, request} = fixture();
  const prior = process.env.GCLOUD_PROJECT;
  try {
    process.env.GCLOUD_PROJECT = "kutchmuslimcommunity-12f45";
    await assert.rejects(history(request(OWNER, {category: "masjids", limit: 20})),
      e => e.code === "failed-precondition");
  } finally {process.env.GCLOUD_PROJECT = prior;}
});

test("Trust history remains owner-only and never includes confidential contacts", async () => {
  const {history,request,rows} = fixture();
  rows.set("enterpriseInstitutionSubmissionsV2/trust-one",{
    ...submission(OWNER,"Approved"),category:"trusts",institutionId:"trust-one"});
  rows.set("enterpriseInstitutionSubmissionsV2/trust-other",{
    ...submission(OTHER,"Rejected"),category:"trusts",institutionId:"trust-other"});
  const myRows=await history(request(OWNER,{category:"trusts",limit:20}));
  assert.deepEqual(myRows.records.map(r=>r.id),["trust-one"]);
  for(const secret of ["uid","ownerUid","contactNo","email","values"])
    assert.equal(myRows.records[0][secret],undefined);
  const otherRows=await history(request(OTHER,{category:"trusts",limit:20}));
  assert.deepEqual(otherRows.records.map(r=>r.id),["trust-other"]);
  assert.equal(otherRows.records[0].rejectReason,"INVALID");
});
test("Only Trust owner may read private public-phone consent", async () => {
  const {get,request,rows}=fixture();
  rows.set("trusts/trust-one",{...institution(OWNER),registrationNo:"TR-2026-87"});
  const result=await get(request(OWNER,{category:"trusts",id:"trust-one"}));
  assert.equal(result.publicConsent,false);
  await assert.rejects(get(request(OTHER,{category:"trusts",id:"trust-one"})),e=>e.code==="permission-denied");
});
```

## `functions/institution_policy.js`

```javascript
"use strict";

const {validateBilingualMap} = require("./bilingual_entry_policy");

// The canonical field names remain compatible with the existing institution UI.
const CATEGORIES = Object.freeze({masjids: "masjids", madresas: "madresas", trusts: "trusts"});
const COMMON = Object.freeze({
  name: 120, taluka: 80, cityVillage: 120, waqfNo: 90,
  contactNo: 10, latitude: 32, longitude: 32
});
const TYPES = Object.freeze({
  masjids: Object.freeze({area: 160, imamName: 120, mutawalliName: 120, capacity: 7}),
  madresas: Object.freeze({maulanaName: 120, courses: 500, totalStudents: 7,
    madresaType: 120, timings: 120, morningTimings: 120, eveningTimings: 120,
    email: 160, website: 250, facilities: 500}),
  // Trust data is member-submitted and reviewer-approved, never auto-published.
  trusts: Object.freeze({registrationNo: 90, trustType: 120, chairpersonName: 120,
    secretaryName: 120, address: 500, services: 500, email: 160, website: 250})
});
const PRAYERS = Object.freeze(["fajr", "zuhr", "asr", "maghrib", "isha", "juma"]);
const TALUKAS = new Set(["Abdasa", "Anjar", "Bhachau", "Bhuj", "Gandhidham", "Lakhpat",
  "Mandvi", "Mundra", "Nakhatrana", "Rapar"]);
const EDIT_BILINGUAL = Object.freeze({name: 120, cityVillage: 120, area: 160,
  imamName: 120, mutawalliName: 120, maulanaName: 120, courses: 500,
  madresaType: 120, facilities: 500, trustType: 120, chairpersonName: 120,
  secretaryName: 120, address: 500, services: 500});
const DOC_ID = /^[A-Za-z0-9_-]{1,128}$/;
const UUID = /^[0-9a-f]{8}-[0-9a-f]{4}-[1-8][0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/i;
const FORBIDDEN = /[\u0000-\u0008\u000b\u000c\u000e-\u001f\u007f]/;
const DATE_TIME = /^(0?[1-9]|1[0-2]):[0-5][0-9] (AM|PM)$/;
const PUBLIC_STATES = new Set(["approved", "published", "active"]);
const REJECT_REASONS = new Set(["DUPLICATE", "INVALID", "UNVERIFIED", "INAPPROPRIATE"]);

function institutionFields(category) {
  if (!Object.hasOwn(CATEGORIES, category)) return null;
  const fields = {...COMMON, ...TYPES[category]};
  if (category === "trusts") delete fields.waqfNo;
  if (category === "masjids") for (const prayer of PRAYERS) {
    fields[`${prayer}Azan`] = 8;
    fields[`${prayer}Jamat`] = 8;
  }
  return fields;
}

function validLocation(values) {
  const lat = values.latitude;
  const lon = values.longitude;
  if (!lat && !lon) return true;
  if (lat === "" || lon === "" || lat === undefined || lon === undefined) return false;
  const a = Number(lat), b = Number(lon);
  return Number.isFinite(a) && Number.isFinite(b) && a >= -90 && a <= 90 && b >= -180 && b <= 180;
}

function parseInstitutionInput(raw) {
  if (!raw || typeof raw !== "object" || Array.isArray(raw) ||
      Object.keys(raw).some(k => !["category", "requestId", "institutionId", "baseRevision", "values", "bilingualFields"].includes(k)) ||
      !Object.hasOwn(CATEGORIES, raw.category) || typeof raw.requestId !== "string" || !UUID.test(raw.requestId) ||
      (raw.institutionId !== undefined && (typeof raw.institutionId !== "string" || !DOC_ID.test(raw.institutionId))) ||
      (raw.institutionId !== undefined && (!Number.isSafeInteger(raw.baseRevision) || raw.baseRevision < 0)) ||
      (raw.institutionId === undefined && raw.baseRevision !== undefined)) return null;
  const limits = institutionFields(raw.category);
  const values = raw.values;
  if (!values || typeof values !== "object" || Array.isArray(values) ||
      Object.keys(values).length < 3 || Object.keys(values).length > Object.keys(limits).length ||
      Object.keys(values).some(k => !Object.hasOwn(limits, k))) return null;
  const clean = {};
  for (const [field, rawValue] of Object.entries(values)) {
    if (typeof rawValue !== "string" || rawValue !== rawValue.trim() ||
        rawValue.length > limits[field] || FORBIDDEN.test(rawValue)) return null;
    clean[field] = rawValue;
  }
  if (!clean.name || clean.name.length < 2 || !TALUKAS.has(clean.taluka) ||
      !clean.cityVillage || !validLocation(clean) ||
      (clean.contactNo && !/^[6-9]\d{9}$/.test(clean.contactNo)) ||
      (clean.email && !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(clean.email)) ||
      (clean.website && !/^https:\/\/[a-z0-9.-]+(?:[:/][^\s]*)?$/i.test(clean.website))) return null;
  for (const key of ["capacity", "totalStudents"]) {
    if (clean[key] && (!/^\d{1,7}$/.test(clean[key]) || Number(clean[key]) > 1000000)) return null;
  }
  if (raw.category === "masjids") {
    for (const key of Object.keys(clean)) {
      if (PRAYERS.some(p => key === `${p}Azan` || key === `${p}Jamat`) &&
          clean[key] && !DATE_TIME.test(clean[key])) return null;
    }
  }
  const allowedBilingual = Object.fromEntries(Object.entries(EDIT_BILINGUAL)
    .filter(([k]) => Object.hasOwn(limits, k)));
  const bilingual = validateBilingualMap(raw.bilingualFields, clean, allowedBilingual);
  if (bilingual === null) return null;
  return {category: raw.category, requestId: raw.requestId,
    ...(raw.institutionId ? {institutionId: raw.institutionId, baseRevision: raw.baseRevision} : {}),
    values: clean, bilingualFields: bilingual};
}

function parseDirectoryRequest(raw) {
  if (!raw || typeof raw !== "object" || Array.isArray(raw) ||
      Object.keys(raw).some(k => !["category", "cursor", "limit"].includes(k)) ||
      !Object.hasOwn(CATEGORIES, raw.category) ||
      (raw.cursor !== undefined && raw.cursor !== "" && !DOC_ID.test(raw.cursor)) ||
      !Number.isSafeInteger(raw.limit) || raw.limit < 1 || raw.limit > 40) return null;
  return {category: raw.category, cursor: raw.cursor || "", limit: raw.limit};
}

function parseReviewRequest(raw) {
  if (!raw || typeof raw !== "object" || Array.isArray(raw) ||
      Object.keys(raw).some(k => !["id", "revision", "action", "reason"].includes(k)) ||
      (typeof raw.id !== "string" || !DOC_ID.test(raw.id)) || !Number.isSafeInteger(raw.revision) || raw.revision !== 1 ||
      !["approve", "reject"].includes(raw.action) ||
      (raw.action === "reject" && !REJECT_REASONS.has(raw.reason)) ||
      (raw.action === "approve" && raw.reason !== undefined)) return null;
  return {id: raw.id, revision: raw.revision, action: raw.action, reason: raw.reason || ""};
}

/** Bounded, strictly allowlisted reviewer queue arguments. */
function parseInstitutionQueueRequest(raw) {
  if (!raw || typeof raw !== "object" || Array.isArray(raw) ||
      Object.keys(raw).some(k => !["category", "cursor", "limit"].includes(k)) ||
      !Object.hasOwn(CATEGORIES, raw.category) ||
      (raw.cursor !== undefined && raw.cursor !== "" &&
        (typeof raw.cursor !== "string" || !DOC_ID.test(raw.cursor))) ||
      !Number.isSafeInteger(raw.limit) || raw.limit < 1 || raw.limit > 20)
    return null;
  return {category: raw.category, cursor: raw.cursor || "", limit: raw.limit};
}

/** Strict server-side filters for member-owned submission history. */
function parseInstitutionHistoryRequest(raw) {
  return parseInstitutionQueueRequest(raw);
}

/** Owner-only status projection. Never returns contact details or reviewer identity. */
function institutionHistoryProjection(raw, id) {
  if (!raw || !DOC_ID.test(id) || !Object.hasOwn(CATEGORIES, raw.category) ||
      !["Pending", "Approved", "Rejected"].includes(raw.status) ||
      typeof raw.uid !== "string") return null;
  const name = raw.values?.name;
  const taluka = raw.values?.taluka;
  const cityVillage = raw.values?.cityVillage;
  if (![name, taluka, cityVillage].every(v => typeof v === "string" &&
      v.length > 0 && v.length <= 120 && !FORBIDDEN.test(v))) return null;
  const values = {name, taluka, cityVillage};
  const bilingual = validateBilingualMap(raw.bilingualFields, values, {
    name: EDIT_BILINGUAL.name, cityVillage: EDIT_BILINGUAL.cityVillage
  });
  return {id, category: raw.category, status: raw.status,
    institutionId: raw.institutionId || (raw.status === "Approved" ? `community_${id}` : ""),
    name, taluka, cityVillage, bilingualFields: bilingual || {},
    ...(raw.status === "Rejected" && REJECT_REASONS.has(raw.rejectReason) ?
      {rejectReason: raw.rejectReason} : {})};
}

/** A consent update cannot forge ownership, phone verification or revision. */
function parseInstitutionContactRequest(raw, updating = false) {
  if (!raw || typeof raw !== "object" || Array.isArray(raw) ||
      Object.keys(raw).some(k => !["category", "id", "publicConsent", "consentRevision"].includes(k)) ||
      !Object.hasOwn(CATEGORIES, raw.category) || typeof raw.id !== "string" || !DOC_ID.test(raw.id)) return null;
  if (!updating) return Object.keys(raw).length === 2 ? {category: raw.category, id: raw.id} : null;
  if (typeof raw.publicConsent !== "boolean" ||
      !Number.isSafeInteger(raw.consentRevision) || raw.consentRevision < 0 ||
      Object.keys(raw).length !== 4) return null;
  return {category: raw.category, id: raw.id,
    publicConsent: raw.publicConsent, consentRevision: raw.consentRevision};
}

function verifiedInstitutionContact(owner, authUser, item) {
  return !!owner && authUser?.uid === owner &&
    typeof item?.contactNo === "string" && /^[6-9]\d{9}$/.test(item.contactNo) &&
    authUser.phoneNumber === `+91${item.contactNo}`;
}

/** Having a UI button or custom claim alone does not authorize a private queue. */
function institutionQueueReviewer(uid, authUser, scope) {
  return !!uid && authUser?.uid === uid && authUser.disabled !== true &&
    authUser.customClaims?.communityInstitutionReviewer === true &&
    scope?.status === "active" && scope.canReview === true &&
    (scope.level === "district" ||
      (scope.level === "taluka" && TALUKAS.has(scope.taluka)) ||
      (scope.level === "village" && TALUKAS.has(scope.taluka) &&
        typeof scope.cityVillage === "string" && scope.cityVillage.trim().length > 0));
}

/** Only submission details essential for moderated review; never author UID/contact. */
function institutionQueueProjection(raw, id) {
  if (!raw || raw.status !== "Pending" || !DOC_ID.test(id) ||
      !Object.hasOwn(CATEGORIES, raw.category)) return null;
  const permitted = institutionFields(raw.category);
  const values = {};
  for (const [key, value] of Object.entries(raw.values || {})) {
    if (["contactNo", "email"].includes(key)) continue;
    if (Object.hasOwn(permitted, key) && typeof value === "string" &&
        value.length <= permitted[key] && !FORBIDDEN.test(value)) values[key] = value;
  }
  const bilingual = validateBilingualMap(raw.bilingualFields, values,
    Object.fromEntries(Object.entries(EDIT_BILINGUAL).filter(([key]) =>
      Object.hasOwn(permitted, key))));
  return {id, category: raw.category, revision: raw.revision,
    institutionId: raw.institutionId || "", status: "Pending", ...values,
    bilingualFields: bilingual || {},
    contactProvided: !!raw.values?.contactNo,
    emailProvided: !!raw.values?.email};
}

function institutionProjection(raw, id, category) {
  const limits = institutionFields(category);
  if (!DOC_ID.test(id) || !limits || !raw ||
      !PUBLIC_STATES.has(String(raw.status || "").toLowerCase())) return null;
  const result = {id, category, status: "Approved", revision: Number.isSafeInteger(raw.revision) ? raw.revision : 0};
  for (const [key, max] of Object.entries(limits)) {
    if (key === "contactNo" || key === "email") continue; // private unless separately verified/consented
    const value = raw[key];
    if (typeof value === "string" && value.length <= max && !FORBIDDEN.test(value)) result[key] = value;
    else if (typeof value === "number" && Number.isFinite(value)) result[key] = String(value);
  }
  if (raw.publicContactConsent === true && /^[6-9]\d{9}$/.test(raw.contactNo || ""))
    result.contactNo = raw.contactNo;
  const bilingual = validateBilingualMap(raw.bilingualFields, result,
    Object.fromEntries(Object.entries(EDIT_BILINGUAL).filter(([k]) => Object.hasOwn(limits, k))));
  if (bilingual && Object.keys(bilingual).length) result.bilingualFields = bilingual;
  return result.name && result.taluka && result.cityVillage ? result : null;
}

function institutionReviewer(uid, authUser, scope, item) {
  if (!uid || !authUser || authUser.uid !== uid || authUser.disabled ||
      authUser.customClaims?.communityInstitutionReviewer !== true ||
      !scope || scope.status !== "active" || scope.canReview !== true ||
      !item || item.uid === uid) return false;
  if (scope.level === "district") return true;
  if (scope.taluka !== item.values?.taluka) return false;
  return scope.level === "taluka" ||
    (scope.level === "village" && !!scope.cityVillage && scope.cityVillage === item.values?.cityVillage);
}

function institutionStagingAllowed(env) {
  const project = env.GCLOUD_PROJECT || env.GOOGLE_CLOUD_PROJECT;
  return !!project && project !== "kutchmuslimcommunity-12f45" &&
    env.KMC_ENABLE_INSTITUTIONS_V2 === "true" && env.KMC_INSTITUTIONS_STAGING_PROJECT_ID === project;
}

module.exports = {parseInstitutionInput, parseDirectoryRequest, parseReviewRequest,
  parseInstitutionQueueRequest, institutionQueueReviewer, institutionQueueProjection,
  parseInstitutionHistoryRequest, institutionHistoryProjection, parseInstitutionContactRequest,
  verifiedInstitutionContact, institutionFields, institutionProjection,
  institutionReviewer, institutionStagingAllowed, DOC_ID};
```

## `functions/institution_policy.test.js`

```javascript
"use strict";
const {test} = require("node:test");
const assert = require("node:assert/strict");
const {parseInstitutionInput, parseDirectoryRequest, parseReviewRequest,
  institutionProjection, institutionReviewer, institutionStagingAllowed} = require("./institution_policy");

const id = "e11ad55d-07da-4dfd-854b-0b98d5e841bc";
const base = () => ({category: "masjids", requestId: id,
  values: {name: "Noor Masjid", taluka: "Bhuj", cityVillage: "Madhapar",
    fajrAzan: "05:15 AM", fajrJamat: "05:45 AM", contactNo: "9876543210"}});

test("valid Masjid request retains canonical source", () => {
  const p = parseInstitutionInput(base());
  assert.equal(p.values.name, "Noor Masjid");
  assert.equal(p.category, "masjids");
});
test("accept Gujarati primary with paired original metadata", () => {
  const p = base(); p.values.name = "નૂર મસ્જિદ";
  p.bilingualFields = {name: {originalText: "નૂર મસ્જિદ", nameGu: "નૂર મસ્જિદ",
    nameEn: "Noor Masjid", sourceLanguage: "gu", counterpartStatus: "manual"}};
  assert.equal(parseInstitutionInput(p).bilingualFields.name.nameEn, "Noor Masjid");
});
test("reject forged English original against Gujarati name", () => {
  const p = base();p.bilingualFields={name:{originalText:"Wrong",nameEn:"Wrong",nameGu:"ખોટું",
    sourceLanguage:"en",counterpartStatus:"manual"}};
  assert.equal(parseInstitutionInput(p), null);
});
test("reject privileged or extra keys", () => {
  const p=base();p.values.ownerUid="forged";assert.equal(parseInstitutionInput(p),null);
  delete p.values.ownerUid;p.status="Approved";assert.equal(parseInstitutionInput(p),null);
});
test("reject malformed Member-authored request ID", () => {
  const p=base();p.requestId="1234";assert.equal(parseInstitutionInput(p),null);
});
test("reject unknown Taluka", () => {const p=base();p.values.taluka="Atlantis";assert.equal(parseInstitutionInput(p),null);});
test("reject invalid paired coordinates", () => {const p=base();p.values.latitude="22.9";assert.equal(parseInstitutionInput(p),null);});
test("reject invalid coordinate range", () => {const p=base();p.values.latitude="91";p.values.longitude="69";assert.equal(parseInstitutionInput(p),null);});
test("reject invalid time and accept clear", () => {
  const p=base();p.values.fajrJamat="25:99";assert.equal(parseInstitutionInput(p),null);
  p.values.fajrJamat="";assert.ok(parseInstitutionInput(p));
});
test("reject invalid Indian mobile", () => {const p=base();p.values.contactNo="1234567890";assert.equal(parseInstitutionInput(p),null);});
test("reject private role/identity metadata", () => {const p=base();p.values.role="founder";assert.equal(parseInstitutionInput(p),null);});
test("reject edit missing expected revision", () => {
  const p=base();p.institutionId="masjid1";assert.equal(parseInstitutionInput(p),null);
  p.baseRevision=0;assert.ok(parseInstitutionInput(p));
});
test("Madresa allows course fields but not prayer fields", () => {
  const p=base();p.category="madresas";p.values={name:"Academy",taluka:"Bhuj",cityVillage:"Madhapar",courses:"Urdu"};
  assert.ok(parseInstitutionInput(p));p.values.fajrAzan="05:00 AM";assert.equal(parseInstitutionInput(p),null);
});
test("directory pages are bounded and cannot access arbitrary collections", () => {
  assert.deepEqual(parseDirectoryRequest({category:"masjids",limit:20}),{category:"masjids",limit:20,cursor:""});
  assert.equal(parseDirectoryRequest({category:"users",limit:20}),null);
  assert.equal(parseDirectoryRequest({category:"masjids",limit:500}),null);
});
test("approved projection redacts sensitive owner and unconsented contact", () => {
  const row=institutionProjection({...base().values,status:"Approved",ownerUid:"sensitive"},"masjid1","masjids");
  assert.ok(row);assert.equal(row.ownerUid,undefined);assert.equal(row.contactNo,undefined);
});
test("consented contact is visible in projection", () => {
  const row=institutionProjection({...base().values,status:"Approved",publicContactConsent:true},"masjid1","masjids");
  assert.equal(row.contactNo,"9876543210");
});
test("draft and missing-status records are never exposed", () => {
  assert.equal(institutionProjection({...base().values,status:"Pending"},"masjid1","masjids"),null);
  assert.equal(institutionProjection({...base().values},"masjid1","masjids"),null);
});
test("reviewer must have claim, scope, and be different from author", () => {
  const reviewer={uid:"reviewer",disabled:false,customClaims:{communityInstitutionReviewer:true}};
  const scope={status:"active",canReview:true,level:"taluka",taluka:"Bhuj"};
  const item={uid:"author",values:base().values};
  assert.equal(institutionReviewer("reviewer",reviewer,scope,item),true);
  assert.equal(institutionReviewer("author",{...reviewer,uid:"author"},scope,item),false);
  assert.equal(institutionReviewer("reviewer",reviewer,{...scope,taluka:"Mandvi"},item),false);
  assert.equal(institutionReviewer("reviewer",{...reviewer,customClaims:{}},scope,item),false);
});
test("review request requires version and reason on rejection", () => {
  assert.ok(parseReviewRequest({id:"item1",revision:1,action:"approve"}));
  assert.equal(parseReviewRequest({id:"item1",revision:1,action:"reject"}),null);
  assert.ok(parseReviewRequest({id:"item1",revision:1,action:"reject",reason:"UNVERIFIED"}));
  assert.equal(parseReviewRequest({id:"item1",revision:0,action:"approve"}),null);
});
test("staging cannot accidentally target production", () => {
  assert.equal(institutionStagingAllowed({GCLOUD_PROJECT:"kutchmuslimcommunity-12f45",KMC_ENABLE_INSTITUTIONS_V2:"true",KMC_INSTITUTIONS_STAGING_PROJECT_ID:"kutchmuslimcommunity-12f45"}),false);
  assert.equal(institutionStagingAllowed({GCLOUD_PROJECT:"kmc-stage",KMC_ENABLE_INSTITUTIONS_V2:"true",KMC_INSTITUTIONS_STAGING_PROJECT_ID:"kmc-stage"}),true);
});

test("Trust request accepts bounded bilingual services but rejects Masjid/Madresa and forged fields", () => {
  const trust = {category:"trusts",requestId:id, values:{name:"Noor Charitable Trust",
    taluka:"Bhuj",cityVillage:"Madhapar",registrationNo:"TR-2026-87",
    trustType:"Charitable",chairpersonName:"Ayesha",services:"Community education"}};
  assert.equal(parseInstitutionInput(trust)?.category,"trusts");
  assert.equal(parseInstitutionInput({...trust,values:{...trust.values,waqfNo:"forged"}}),null);
  assert.equal(parseInstitutionInput({...trust,values:{...trust.values,maulanaName:"forged"}}),null);
  assert.equal(parseInstitutionInput({...trust,values:{...trust.values,fajrJamat:"05:40 AM"}}),null);
  assert.equal(parseInstitutionInput({...trust,values:{...trust.values,services:"a".repeat(501)}}),null);
  assert.equal(parseInstitutionInput({...trust,values:{...trust.values,adminUid:"forged"}}),null);
  assert.equal(parseDirectoryRequest({category:"trusts",limit:20}).category,"trusts");
});

test("Trust public records are approved-only and never reveal private contact or owner", () => {
  const data={name:"Noor Charitable Trust",taluka:"Bhuj",cityVillage:"Madhapar",
    registrationNo:"TR-2026-87",chairpersonName:"Ayesha",services:"Education",
    status:"Approved",ownerUid:"member-uid",email:"secret@example.com",
    contactNo:"9876543210",publicContactConsent:false};
  const result=institutionProjection(data,"trust1","trusts");
  assert.equal(result.registrationNo,"TR-2026-87");
  assert.equal(result.services,"Education");
  for(const secret of ["ownerUid","email","contactNo"])assert.equal(result[secret],undefined);
  assert.equal(institutionProjection({...data,status:"Pending"},"trust1","trusts"),null);
});
```

## `functions/institutions_callable.test.js`

```javascript
"use strict";
const {test} = require("node:test");
const assert = require("node:assert/strict");
const Module = require("node:module");
class HttpsError extends Error {constructor(code, message) {super(message); this.code=code;}}
const UID = "member-uid-100";
const REVIEW = "reviewer-uid-200";
const profile = id => ({uid:id,memberId:id===UID ? "12345678":"12345679",
  mobile:"9876543210",accountStatus:"active",accountActivated:true,phoneOwnershipVerified:true});
const auth = {getUser:async id=>({uid:id,disabled:false,
  email:`${id===UID ? "12345678":"12345679"}@kutchmuslim.com`,phoneNumber:"+919876543210",
  customClaims:id===REVIEW ? {communityInstitutionReviewer:true}:{}})};
const original=Module._load;
Module._load=function(id,parent,isMain) {
  if(id==="firebase-functions/v2/https")return {onCall:(_,cb)=>cb,HttpsError};
  if(id==="firebase-admin/auth")return {getAuth:()=>auth};
  if(id==="firebase-admin/firestore")return {getFirestore:()=>{throw Error("Inject test DB");},
    FieldValue:{serverTimestamp:()=>"SERVER_TIME"},FieldPath:{documentId:()=>"__name__"}};
  return original.call(this,id,parent,isMain);
};
let api;
try {delete require.cache[require.resolve("./institutions")];api=require("./institutions");}
finally {Module._load=original;}

function fixture() {
  const data=new Map();let seq=0;
  const identities=new Map([
    [UID, {uid:UID,disabled:false,phoneNumber:"+919876543210"}],
    [REVIEW, {uid:REVIEW,disabled:false,phoneNumber:"+919876543210"}]
  ]);
  let authLookupCount=0;
  let authUnavailable=false;
  const directoryAuth={
    getUser:auth.getUser,
    getUsers:async identifiers=>{
      authLookupCount++;
      if(authUnavailable)throw Error("Auth unavailable");
      return {users:identifiers.map(x=>identities.get(x.uid)).filter(Boolean),notFound:[]};
    }
  };
  data.set(`users/${UID}`,profile(UID));data.set(`users/${REVIEW}`,profile(REVIEW));
  data.set(`enterpriseInstitutionReviewerScopesV2/${REVIEW}`,
    {status:"active",canReview:true,level:"district"});
  const snap=path=>({id:path.split("/").at(-1),exists:data.has(path),data:()=>data.get(path)});
  const doc=path=>({id:path.split("/").at(-1),path,get:async()=>snap(path)});
  function query(collection,cursor="",size=40) {
    return {get:async()=>{
      const docs=[...data].filter(([p])=>p.startsWith(`${collection}/`) &&
        !p.slice(collection.length+1).includes("/") &&p.slice(collection.length+1)>cursor)
        .sort(([a],[b])=>a.localeCompare(b)).slice(0,size)
        .map(([p,d])=>({id:p.split("/").at(-1),data:()=>d}));
      return {docs,size:docs.length};
    },startAfter:id=>query(collection,id,size),limit:n=>query(collection,cursor,n)};
  }
  const db={collection:name=>({doc:id=>doc(`${name}/${id||`generated-${++seq}`}`),
      orderBy:()=>query(name)}),
    runTransaction:async cb=>cb({get:async ref=>snap(ref.path),
      create:(ref,item)=>{assert.equal(data.has(ref.path),false);data.set(ref.path,item);},
      update:(ref,changes)=>{assert.ok(data.has(ref.path));data.set(ref.path,{...data.get(ref.path),...changes});},
      set:(ref,item)=>data.set(ref.path,item)})};
  return {db,data,identities,directoryAuth,
    lookups:()=>authLookupCount,failAuth:()=>{authUnavailable=true;}};
}
const example=()=>({category:"masjids",requestId:"e11ad55d-07da-4dfd-854b-0b98d5e841bc",
  values:{name:"Noor Masjid",taluka:"Bhuj",cityVillage:"Madhapar",fajrJamat:"05:45 AM",
    contactNo:"9876543210"}});
const req=(data,uid=UID)=>({auth:{uid},data});
const saved={GCLOUD_PROJECT:process.env.GCLOUD_PROJECT,KMC_ENABLE_INSTITUTIONS_V2:process.env.KMC_ENABLE_INSTITUTIONS_V2,
  KMC_INSTITUTIONS_STAGING_PROJECT_ID:process.env.KMC_INSTITUTIONS_STAGING_PROJECT_ID};
process.env.GCLOUD_PROJECT="kmc-stage-isolated";
process.env.KMC_ENABLE_INSTITUTIONS_V2="true";
process.env.KMC_INSTITUTIONS_STAGING_PROJECT_ID="kmc-stage-isolated";
process.on("exit",()=>{for(const [k,v] of Object.entries(saved)) {if(v===undefined)delete process.env[k];else process.env[k]=v;}});

test("new institution request is pending, not direct public write",async()=>{
  const {db,data}=fixture();
  const submit=api.createSubmitInstitutionChangeCallable({db,auth});
  const result=await submit(req(example()));
  assert.equal(result.status,"Pending");
  assert.equal(data.get(`enterpriseInstitutionSubmissionsV2/${result.id}`).uid,UID);
  assert.equal([...data.keys()].filter(k=>k.startsWith("masjids/")).length,0);
  const repeat=await submit(req(example()));
  assert.equal(repeat.id,result.id);
  assert.equal([...data.keys()].filter(k=>k.startsWith("enterpriseInstitutionSubmissionsV2/")).length,1);
});

test("non-reviewer cannot approve even with an existing submission",async()=>{
  const {db}=fixture();
  const submit=api.createSubmitInstitutionChangeCallable({db,auth});
  const review=api.createReviewInstitutionChangeCallable({db,auth});
  const item=await submit(req(example()));
  await assert.rejects(review(req({id:item.id,revision:1,action:"approve"},UID)),
    e=>e.code==="permission-denied");
});

test("scoped reviewer approves, publishes and redacts phone",async()=>{
  const {db,data}=fixture();
  const submit=api.createSubmitInstitutionChangeCallable({db,auth});
  const review=api.createReviewInstitutionChangeCallable({db,auth});
  const list=api.createListInstitutionsCallable({db,auth});
  const item=await submit(req(example()));
  const before=await list(req({category:"masjids",limit:30}));
  assert.equal(before.records.length,0);
  const decided=await review(req({id:item.id,revision:1,action:"approve"},REVIEW));
  assert.equal(decided.status,"Approved");
  assert.equal(data.get(`masjids/community_${item.id}`).status,"Approved");
  const after=await list(req({category:"masjids",limit:30}));
  assert.equal(after.records.length,1);
  assert.equal(after.records[0].name,"Noor Masjid");
  assert.equal(after.records[0].contactNo,undefined);
  assert.equal(after.records[0].ownerUid,undefined);
});

test("repeated review is rejected and leaves only one public record",async()=>{
  const {db,data}=fixture();
  const submit=api.createSubmitInstitutionChangeCallable({db,auth});
  const review=api.createReviewInstitutionChangeCallable({db,auth});
  const item=await submit(req(example()));
  await review(req({id:item.id,revision:1,action:"approve"},REVIEW));
  await assert.rejects(review(req({id:item.id,revision:1,action:"approve"},REVIEW)),
    e=>e.code==="not-found");
  assert.equal([...data.keys()].filter(k=>k.startsWith("masjids/")).length,1);
});

test("reviewer rejects pending submission without publishing",async()=>{
  const {db,data}=fixture();
  const submit=api.createSubmitInstitutionChangeCallable({db,auth});
  const review=api.createReviewInstitutionChangeCallable({db,auth});
  const item=await submit(req(example()));
  await review(req({id:item.id,revision:1,action:"reject",reason:"UNVERIFIED"},REVIEW));
  assert.equal(data.get(`enterpriseInstitutionSubmissionsV2/${item.id}`).status,"Rejected");
  assert.equal([...data.keys()].filter(k=>k.startsWith("masjids/")).length,0);
});

test("approved edit preserves prayer values and masked contact when not changed",async()=>{
  const {db,data}=fixture();
  data.set("masjids/masjid-one",{...example().values,status:"Approved",revision:2,
    fajrAzan:"05:10 AM",contactNo:"9876543210",publicContactConsent:false});
  const input=example();input.institutionId="masjid-one";input.baseRevision=2;
  input.values={name:"Noor Masjid",taluka:"Bhuj",cityVillage:"Madhapar",
    fajrJamat:"05:50 AM",contactNo:""};
  const submitted=await api.createSubmitInstitutionChangeCallable({db,auth})(req(input));
  await api.createReviewInstitutionChangeCallable({db,auth})(req({id:submitted.id,revision:1,action:"approve"},REVIEW));
  const saved=data.get("masjids/masjid-one");
  assert.equal(saved.fajrJamat,"05:50 AM");
  assert.equal(saved.fajrAzan,"05:10 AM");
  assert.equal(saved.contactNo,"9876543210");
  assert.equal(saved.revision,3);
});

test("stale edit is rejected before submission",async()=>{
  const {db,data}=fixture();
  data.set("masjids/masjid-one",{...example().values,status:"Approved",revision:5});
  const input=example();input.institutionId="masjid-one";input.baseRevision=4;
  await assert.rejects(api.createSubmitInstitutionChangeCallable({db,auth})(req(input)),
    e=>e.code==="failed-precondition");
});


test("approved phone replacement withdraws old public consent and invalidates stale consent revision",async()=>{
  const {db,data}=fixture();
  data.set("masjids/masjid-one",{...example().values,status:"Approved",revision:2,
    ownerUid:UID,contactNo:"9876543210",publicContactConsent:true,contactConsentRevision:4});
  const input=example();input.institutionId="masjid-one";input.baseRevision=2;
  input.values={name:"Noor Masjid",taluka:"Bhuj",cityVillage:"Madhapar",
    contactNo:"9999999999"};
  const submitted=await api.createSubmitInstitutionChangeCallable({db,auth})(req(input));
  await api.createReviewInstitutionChangeCallable({db,auth})(req({
    id:submitted.id,revision:1,action:"approve"},REVIEW));
  const saved=data.get("masjids/masjid-one");
  assert.equal(saved.contactNo,"9999999999");
  assert.equal(saved.publicContactConsent,false);
  assert.equal(saved.contactConsentRevision,5);
  assert.equal(saved.revision,3);
  const {institutionProjection}=require("./institution_policy");
  assert.equal(institutionProjection(saved,"masjid-one","masjids").contactNo,undefined);
});

test("approved masked or unchanged phone retains existing consent state",async()=>{
  const {db,data}=fixture();
  data.set("masjids/masjid-one",{...example().values,status:"Approved",revision:2,
    ownerUid:UID,contactNo:"9876543210",publicContactConsent:true,contactConsentRevision:8});
  const input=example();input.institutionId="masjid-one";input.baseRevision=2;
  input.values={name:"Noor Masjid Updated",taluka:"Bhuj",cityVillage:"Madhapar",
    contactNo:""};
  const submitted=await api.createSubmitInstitutionChangeCallable({db,auth})(req(input));
  await api.createReviewInstitutionChangeCallable({db,auth})(req({
    id:submitted.id,revision:1,action:"approve"},REVIEW));
  const saved=data.get("masjids/masjid-one");
  assert.equal(saved.contactNo,"9876543210");
  assert.equal(saved.publicContactConsent,true);
  assert.equal(saved.contactConsentRevision,8);
  assert.equal(saved.name,"Noor Masjid Updated");
});

// Step 40: existing public opt-in cannot outlive phone ownership.
function consentedMasjid(owner=UID, phone="9876543210") {
  return {name:"Noor Masjid",taluka:"Bhuj",cityVillage:"Madhapar",
    status:"Approved",revision:2,ownerUid:owner,contactNo:phone,
    email:"private@example.com",publicContactConsent:true};
}
test("directory shows opted-in contact only when Auth still verifies exact owner phone",async()=>{
  const {db,data,directoryAuth,lookups}=fixture();
  data.set("masjids/one",consentedMasjid());
  const list=api.createListInstitutionsCallable({db,auth:directoryAuth});
  const result=await list(req({category:"masjids",limit:20}));
  assert.equal(result.records[0].contactNo,"9876543210");
  assert.equal(result.records[0].ownerUid,undefined);
  assert.equal(result.records[0].email,undefined);
  assert.equal(lookups(),1);
});
test("directory immediately redacts phone if owner changes verified Auth number",async()=>{
  const {db,data,directoryAuth,identities}=fixture();
  data.set("masjids/one",consentedMasjid());
  identities.set(UID,{uid:UID,disabled:false,phoneNumber:"+919999999999"});
  const result=await api.createListInstitutionsCallable({db,auth:directoryAuth})(
    req({category:"masjids",limit:20}));
  assert.equal(result.records.length,1);
  assert.equal(result.records[0].contactNo,undefined);
});
test("disabled, missing and mismatched owner records do not disclose phone",async()=>{
  const {db,data,directoryAuth,identities}=fixture();
  data.set("masjids/disabled",consentedMasjid());
  data.set("masjids/missing",consentedMasjid("missing-uid"));
  data.set("masjids/without-owner",{...consentedMasjid(),ownerUid:""});
  identities.set(UID,{uid:UID,disabled:true,phoneNumber:"+919876543210"});
  const result=await api.createListInstitutionsCallable({db,auth:directoryAuth})(
    req({category:"masjids",limit:20}));
  assert.equal(result.records.length,3);
  assert.ok(result.records.every(x=>x.contactNo===undefined));
});
test("Auth lookup failure fails closed without breaking public directory",async()=>{
  const {db,data,directoryAuth,failAuth}=fixture();
  data.set("masjids/one",consentedMasjid());failAuth();
  const result=await api.createListInstitutionsCallable({db,auth:directoryAuth})(
    req({category:"masjids",limit:20}));
  assert.equal(result.records[0].name,"Noor Masjid");
  assert.equal(result.records[0].contactNo,undefined);
});
test("not consented means no Auth batch call and no contact",async()=>{
  const {db,data,directoryAuth,lookups}=fixture();
  data.set("masjids/one",{...consentedMasjid(),publicContactConsent:false});
  const result=await api.createListInstitutionsCallable({db,auth:directoryAuth})(
    req({category:"masjids",limit:20}));
  assert.equal(result.records[0].contactNo,undefined);
  assert.equal(lookups(),0);
});
test("consented directory pagination batches unique UIDs with one Auth request per page",async()=>{
  const {db,data,directoryAuth,lookups}=fixture();
  for(let i=0;i<22;i++)data.set(`masjids/${String(i).padStart(3,"0")}`,consentedMasjid());
  const list=api.createListInstitutionsCallable({db,auth:directoryAuth});
  const first=await list(req({category:"masjids",limit:20}));
  assert.equal(first.records.length,20);
  assert.ok(first.records.every(x=>x.contactNo==="9876543210"));
  const next=await list(req({category:"masjids",limit:20,cursor:first.cursor}));
  assert.equal(next.records.length,2);
  assert.equal(next.cursor,null);
  assert.equal(lookups(),2);
});
test("anonymous callers cannot use directory to request verified contacts",async()=>{
  const {db,data,directoryAuth}=fixture();
  data.set("masjids/one",consentedMasjid());
  await assert.rejects(api.createListInstitutionsCallable({db,auth:directoryAuth})(
    {auth:null,data:{category:"masjids",limit:20}}),e=>e.code==="unauthenticated");
});

// Step 41: Trust uses the same owner-only, scoped reviewer and approved-only flow.
function trustExample() {
  return {category:"trusts",requestId:"e11ad55d-07da-4dfd-854b-0b98d5e841be",
    values:{name:"Noor Charitable Trust",taluka:"Bhuj",cityVillage:"Madhapar",
      registrationNo:"TR-2026-87",trustType:"Charitable",services:"Community education",
      contactNo:"9876543210",email:"private@example.com"}};
}
test("Trust submission stays private until a different authorized reviewer approves",async()=>{
  const {db,data}=fixture();
  const submit=api.createSubmitInstitutionChangeCallable({db,auth});
  const review=api.createReviewInstitutionChangeCallable({db,auth});
  const list=api.createListInstitutionsCallable({db,auth});
  const item=await submit(req(trustExample()));
  assert.equal(data.get(`enterpriseInstitutionSubmissionsV2/${item.id}`).status,"Pending");
  assert.equal((await list(req({category:"trusts",limit:20}))).records.length,0);
  await assert.rejects(review(req({id:item.id,revision:1,action:"approve"},UID)),e=>e.code==="permission-denied");
  await review(req({id:item.id,revision:1,action:"approve"},REVIEW));
  const result=await list(req({category:"trusts",limit:20}));
  assert.equal(result.records.length,1);
  assert.equal(result.records[0].registrationNo,"TR-2026-87");
  assert.equal(result.records[0].services,"Community education");
  for(const secret of ["email","ownerUid","uid","contactNo","approvedByUid"])
    assert.equal(result.records[0][secret],undefined);
});
test("Trust draft rejection never publishes into the public directory",async()=>{
  const {db,data}=fixture();
  const submit=api.createSubmitInstitutionChangeCallable({db,auth});
  const review=api.createReviewInstitutionChangeCallable({db,auth});
  const item=await submit(req(trustExample()));
  await review(req({id:item.id,revision:1,action:"reject",reason:"UNVERIFIED"},REVIEW));
  assert.equal(data.get(`enterpriseInstitutionSubmissionsV2/${item.id}`).status,"Rejected");
  assert.equal([...data.keys()].filter(x=>x.startsWith("trusts/")).length,0);
});
```

## `functions/public_listing_policy.js`

```javascript
"use strict";
const {validateBilingualMap} = require("./bilingual_entry_policy");
const {ageAt} = require("./community_statistics_policy");
const {publicPublicationBilingual, redactPublicText} = require("./publication_bilingual_policy");

// Public directory DTOs are explicit allowlists, never serialized member documents.
const CATEGORIES = new Set(["blood", "ambulance", "doctor", "lawyer", "legal", "job"]);
const ID = /^[A-Za-z0-9_-]{1,128}$/;
const BLOOD = /^(?:A|B|AB|O)[+-]$/;
const PHONE = /^[6-9][0-9]{9}$/;
const clean = (v, max = 160) => typeof v === "string" ? v.trim().slice(0, max) : "";

function parsePageRequest(input) {
  if (!input || typeof input !== "object" || Array.isArray(input) ||
      Object.keys(input).some(k => !["category", "cursor", "limit", "bloodGroup", "taluka", "type", "location", "salary"].includes(k))) return null;
  const category = input.category;
  const cursor = input.cursor ?? "";
  const limit = input.limit ?? 20;
  if (!CATEGORIES.has(category) || typeof cursor !== "string" || (cursor && !ID.test(cursor)) ||
      !Number.isInteger(limit) || limit < 1 || limit > 25) return null;
  const filters = {};
  for (const key of ["bloodGroup", "taluka", "type", "location", "salary"]) {
    const v = input[key] ?? "";
    if (typeof v !== "string" || v.length > 90 || /[\u0000-\u001f]/.test(v)) return null;
    filters[key] = v.trim();
  }
  if (filters.bloodGroup && !BLOOD.test(filters.bloodGroup)) return null;
  if (category !== "blood" && (filters.bloodGroup || filters.taluka) && category !== "doctor" && category !== "lawyer" && category !== "legal") return null;
  if (category !== "job" && (filters.type || filters.location || filters.salary)) return null;
  return {category, cursor, limit, filters};
}

function isActiveOwner(owner, uid) {
  return owner && owner.uid === uid && owner.accountStatus === "active" &&
    owner.accountActivated === true && owner.phoneOwnershipVerified === true &&
    owner.suspended !== true && owner.disabled !== true && owner.deleted !== true &&
    owner.isDeleted !== true;
}

function publicListing(raw, id, category, owner) {
  if (!ID.test(id) || !raw || raw.category !== category || raw.approved !== true ||
      raw.status !== "active" || raw.publicListingConsent !== true) return null;
  const person = category === "blood" || category === "doctor" || category === "lawyer" || category === "legal";
  if (person) {
    if (typeof raw.ownerUid !== "string" || !isActiveOwner(owner, raw.ownerUid) ||
        raw.memberId !== owner.memberId || !/^\d{8}$/.test(raw.memberId)) return null;
    if (category === "blood" && (owner.contactForBloodDonation !== "Yes" || owner.bloodDonorListingConsent !== "Yes")) return null;
    if (category !== "blood" && owner.professionalListingConsent !== "Yes") return null;
  }
  // Never expose DOB, Member ID, verification documents, address, profile path or UID.
  const fields = {
    id, category, status: "Approved", name: clean(raw.name, 110),
    taluka: clean(raw.taluka, 90), cityVillage: clean(raw.cityVillage, 90),
    bloodGroup: category === "blood" ? clean(raw.bloodGroup, 4) : "",
    gender: category === "blood" ? clean(raw.gender, 16) : "",
    specialization: clean(raw.specialization, 120),
    organisation: clean(raw.organisation, 120), timings: clean(raw.timings, 80),
    serviceName: clean(raw.serviceName, 120), ambulanceType: clean(raw.ambulanceType, 80),
    title: clean(raw.title, 160), company: clean(raw.company, 120),
    location: clean(raw.location, 110), type: clean(raw.type, 70),
    salary: clean(raw.salary, 80), qualification: clean(raw.qualification, 130),
    description: clean(raw.description, 750), verified: raw.professionalCredentialsVerified === true
  };
  if (category === "job") {
    // Never copy arbitrary translated attributes from untrusted listing rows.
    fields.bilingualFields = publicPublicationBilingual(raw, "job", fields, (value, max) => redactPublicText(clean(value, max)));
  }
  if (category === "blood") {
    if (owner.bloodGroup !== fields.bloodGroup) return null;
    const age = ageAt(owner.dob);
    if (age === null || age < 18 || age > 65) return null;
    fields.age = age;
  }
  // For individual members, a public phone requires separate, revocable
  // owner consent. The curated provider/job phone must be independently approved.
  const phoneAllowed = !person || (category === "blood" ?
    owner.bloodDonorPhoneConsent === "Yes" : owner.professionalPhoneConsent === "Yes");
  if (phoneAllowed && raw.publicPhoneConsent === true && PHONE.test(raw.phone || "") &&
      (!person || raw.phone === owner.mobile)) fields.phone = raw.phone;
  return fields;
}

function matchesFilters(record, f) {
  return (!f.bloodGroup || record.bloodGroup === f.bloodGroup) &&
    (!f.taluka || record.taluka === f.taluka) &&
    (!f.type || record.type === f.type) &&
    (!f.location || record.location === f.location) &&
    (!f.salary || record.salary === f.salary);
}

function bookingPayload(input) {
  if (!input || typeof input !== "object" || Array.isArray(input) ||
      Object.keys(input).some(k => !["serviceId", "requestId", "patientName", "mobile", "pickupLocation", "dropLocation", "requiredDateTime", "notes", "bilingualFields"].includes(k)) ||
      !ID.test(input.serviceId || "") || !/^[a-f0-9-]{36}$/i.test(input.requestId || "")) return null;
  const patientName = clean(input.patientName, 120);
  const mobile = clean(input.mobile, 10);
  const pickupLocation = clean(input.pickupLocation, 180);
  const dropLocation = clean(input.dropLocation, 180);
  const requiredDateTime = clean(input.requiredDateTime, 60);
  if (!patientName || !PHONE.test(mobile) || !pickupLocation || !dropLocation || !requiredDateTime ||
      (typeof input.notes !== "undefined" && (typeof input.notes !== "string" || input.notes.length > 300))) return null;
  const notes = clean(input.notes, 300);
  const bilingualFields = validateBilingualMap(input.bilingualFields,
    {patientName, pickupLocation, dropLocation, notes},
    {patientName: 120, pickupLocation: 180, dropLocation: 180, notes: 300});
  if (!bilingualFields) return null;
  return {serviceId: input.serviceId, requestId: input.requestId,
    patientName, mobile, pickupLocation, dropLocation, requiredDateTime, notes,
    ...(Object.keys(bilingualFields).length ? {bilingualFields} : {})};
}

function pageBudgetDecision(previous, now, windowMs = 15 * 60 * 1000) {
  const start = Number(previous?.startMs);
  const prevCount = Number(previous?.count);
  const same = Number.isFinite(start) && start > 0 && now >= start && now - start < windowMs;
  const count = same && Number.isSafeInteger(prevCount) && prevCount >= 0 ? prevCount : 0;
  if (count >= 60) return null;
  return {startMs: same ? start : now, count: count + 1};
}

function stagingAllowed(env) {
  const project = env.GCLOUD_PROJECT || env.GOOGLE_CLOUD_PROJECT;
  return !!project && project !== "kutchmuslimcommunity-12f45" &&
    env.KMC_ENABLE_PUBLIC_LISTINGS_V2 === "true" && env.KMC_LISTINGS_STAGING_PROJECT_ID === project;
}

module.exports = {CATEGORIES, ID, parsePageRequest, publicListing, matchesFilters, bookingPayload, pageBudgetDecision, stagingAllowed};
```

## `functions/public_listing_policy.test.js`

```javascript
"use strict";
const {test} = require("node:test");
const assert = require("node:assert/strict");
const {parsePageRequest, publicListing, matchesFilters, bookingPayload, pageBudgetDecision, stagingAllowed} = require("./public_listing_policy");
const owner = {uid: "memberuid_1234", memberId: "12345678", accountStatus: "active", accountActivated: true,
  phoneOwnershipVerified: true, bloodGroup: "O+", dob: "01/01/1990", mobile: "9876543210",
  contactForBloodDonation: "Yes",
  bloodDonorListingConsent: "Yes", professionalListingConsent: "Yes",
  bloodDonorPhoneConsent: "Yes", professionalPhoneConsent: "Yes"};
const blood = {category: "blood", status: "active", approved: true, publicListingConsent: true,
  ownerUid: owner.uid, memberId: owner.memberId, name: "Test Person", bloodGroup: "O+", taluka: "Bhuj",
  phone: "9876543210", publicPhoneConsent: true, dob: "01/01/1990", documentPath: "secret"};

test("pagination requires recognized category and bounded cursor", () => {
  assert.equal(parsePageRequest({category: "blood", limit: 20}).category, "blood");
  for (const x of [{category: "users"}, {category: "job", limit: 500},
    {category: "job", cursor: "a/b"}, {category: "job", injected: true},
    {category: "job", bloodGroup: "O+"}]) assert.equal(parsePageRequest(x), null);
});
test("only approved, active and explicitly opted-in records are available", () => {
  assert.ok(publicListing(blood, "listing_123", "blood", owner));
  assert.equal(publicListing({...blood, approved: false}, "listing_123", "blood", owner), null);
  assert.equal(publicListing({...blood, status: "pending"}, "listing_123", "blood", owner), null);
  assert.equal(publicListing({...blood, publicListingConsent: false}, "listing_123", "blood", owner), null);
  assert.equal(publicListing({...blood, ownerUid: "different"}, "listing_123", "blood", owner), null);
  assert.equal(publicListing(blood, "listing_123", "blood", {...owner, bloodDonorListingConsent: "No"}), null);
  assert.equal(publicListing(blood, "listing_123", "blood", {...owner, suspended: true}), null);
  assert.equal(publicListing(blood, "listing_123", "blood", {...owner, accountActivated: false}), null);
});
test("blood directory returns allowlisted fields, never private profile data", () => {
  const out = publicListing(blood, "listing_123", "blood", owner);
  assert.equal(out.name, "Test Person");
  assert.equal(out.bloodGroup, "O+");
  assert.ok(!Object.hasOwn(out, "dob"));
  assert.ok(!Object.hasOwn(out, "documentPath"));
  assert.ok(!Object.hasOwn(out, "memberId"));
  assert.ok(!Object.hasOwn(out, "ownerUid"));
});
test("contact phone requires both owner and projection consent", () => {
  assert.equal(publicListing({...blood, publicPhoneConsent: false}, "listing_123", "blood", owner).phone, undefined);
  assert.equal(publicListing(blood, "listing_123", "blood", {...owner, bloodDonorPhoneConsent: "No"}).phone, undefined);
  assert.equal(publicListing(blood, "listing_123", "blood", owner).phone, "9876543210");
});
test("curated ambulance and job records do not expose arbitrary fields", () => {
  const ambulance = {category: "ambulance", approved: true, status: "active", publicListingConsent: true,
    serviceName: "Emergency Ambulance", publicPhoneConsent: true, phone: "9876543210", privateNotes: "secret"};
  const x = publicListing(ambulance, "vehicle_1", "ambulance");
  assert.equal(x.serviceName, "Emergency Ambulance");
  assert.equal(x.privateNotes, undefined);
  const job = {...ambulance, category: "job", title: "Driver", type: "Full-time"};
  assert.equal(publicListing(job, "job_1", "job").title, "Driver");
});
test("filters match exact fields", () => {
  assert.equal(matchesFilters({taluka: "Bhuj", bloodGroup: "O+"}, {taluka: "Bhuj", bloodGroup: "O+"}), true);
  assert.equal(matchesFilters({taluka: "Bhuj"}, {taluka: "Anjar"}), false);
});
test("booking payload rejects missing fields and injected userId/status", () => {
  const x = {serviceId: "ambulance_1", requestId: "12345678-1234-1234-1234-123456789abc", patientName: "A",
    mobile: "9876543210", pickupLocation: "Bhuj", dropLocation: "Hospital", requiredDateTime: "tomorrow"};
  assert.equal(bookingPayload(x).serviceId, "ambulance_1");
  for (const bad of [{...x, uid: "hijack"}, {...x, serviceId: "abc/xyz"},
    {...x, mobile: "1111111111"}, {...x, pickupLocation: ""}, {...x, requestId: "guess"}]) {
    assert.equal(bookingPayload(bad), null);
  }
});
test("production project remains forbidden even with feature flag", () => {
  const prod = {GCLOUD_PROJECT: "kutchmuslimcommunity-12f45", KMC_ENABLE_PUBLIC_LISTINGS_V2: "true",
    KMC_LISTINGS_STAGING_PROJECT_ID: "kutchmuslimcommunity-12f45"};
  assert.equal(stagingAllowed(prod), false);
  assert.equal(stagingAllowed({...prod, GCLOUD_PROJECT: "kmc-stage", KMC_LISTINGS_STAGING_PROJECT_ID: "kmc-stage"}), true);
});

test("bounded read budget protects directory costs", () => {
  assert.deepEqual(pageBudgetDecision({}, 1_000_000), {startMs:1_000_000,count:1});
  assert.equal(pageBudgetDecision({startMs:1_000_000,count:60},1_000_010),null);
  assert.equal(pageBudgetDecision({startMs:1_000_000,count:60},2_000_000).count,1);
});

test("blood donors must be adults and shared phone must be canonical", () => {
  assert.equal(publicListing(blood, "listing_123", "blood", {...owner, dob:"01/01/2012"}), null);
  assert.equal(publicListing({...blood, phone:"9999999999"}, "listing_123", "blood", owner).phone, undefined);
  assert.ok(publicListing(blood, "listing_123", "blood", owner).age >= 18);
});

test("lawyer and legal-aid listings have distinct exact categories and owner consent", () => {
  const base={...blood,category:"lawyer",bloodGroup:undefined,
    specialization:"Civil Law",organisation:"Approved law office",privateNotes:"secret"};
  const lawyer=publicListing(base,"lawyer_1","lawyer",owner);
  assert.equal(parsePageRequest({category:"lawyer",limit:20}).category,"lawyer");
  assert.equal(lawyer.category,"lawyer");
  assert.equal(lawyer.specialization,"Civil Law");
  assert.equal(lawyer.privateNotes,undefined);
  assert.equal(publicListing(base,"lawyer_1","legal",owner),null);
  assert.equal(publicListing({...base,category:"legal"},"legal_1","lawyer",owner),null);
  assert.equal(publicListing(base,"lawyer_1","lawyer",{...owner,professionalListingConsent:"No"}),null);
  assert.equal(publicListing({...base,approved:false},"lawyer_1","lawyer",owner),null);
});
test("professional phone only displays when matching owner verified registered phone and two consents", () => {
  const pro={...blood,category:"lawyer",bloodGroup:undefined};
  assert.equal(publicListing(pro,"lawyer_1","lawyer",owner).phone,owner.mobile);
  assert.equal(publicListing({...pro,phone:"9999999999"},"lawyer_1","lawyer",owner).phone,undefined);
  assert.equal(publicListing({...pro,publicPhoneConsent:false},"lawyer_1","lawyer",owner).phone,undefined);
  assert.equal(publicListing(pro,"lawyer_1","lawyer",{...owner,professionalPhoneConsent:"No"}).phone,undefined);
});
```

## `security/staging/firestore.rules`

```text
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

    // All other collections (including old public directories and admin_roles)
    // remain closed until explicit, privacy-reviewed contracts are implemented.
    match /{document=**} { allow read, write: if false; }
  }
}
```

## `tools/step41_feature_completion_contract.test.cjs`

```javascript
"use strict";
const {test} = require("node:test");
const assert = require("node:assert/strict");
const fs = require("node:fs");
const path = require("node:path");
const root = path.resolve(__dirname,"..");
const read = p => fs.readFileSync(path.join(root,p),"utf8");
const features="app/src/main/java/com/kutchmuslim/enterprise/features/";

test("trust category is backend-allowlisted and protected by same staging, App Check and review gates",()=>{
  const policy=read("functions/institution_policy.js");
  const api=read("functions/institutions.js");
  assert.match(policy,/trusts:\s*"trusts"/);
  assert.match(policy,/trusts:\s*Object\.freeze\(/);
  assert.match(api,/enforceAppCheck:\s*true/);
  assert.match(policy,/env\.KMC_INSTITUTIONS_STAGING_PROJECT_ID\s*===\s*project/);
  assert.match(policy,/project\s*!==\s*"kutchmuslimcommunity-12f45"/);
  assert.match(api,/institutionReviewer\(uid, authUser, scope\.data\(\), item\)/);
  assert.match(api,/publicContactConsent:\s*false/);
  assert.match(read("security/staging/firestore.rules"),/match \/trusts\/\{id\} \{ allow read, write: if false; \}/);
});
test("Trust page is a real paginated callable directory, not a placeholder",()=>{
  const data=read(features+"religious/ReligiousData.kt");
  const screen=read(features+"religious/KmcReligiousScreen.kt");
  const ui=read(features+"religious/ReligiousUi.kt");
  assert.match(data,/setOf\("masjids", "madresas", "trusts"\)/);
  assert.match(data,/listCommunityInstitutionsV2/);
  assert.match(screen,/2 -> "trusts"/);
  assert.match(ui,/institutionTrustFields/);
  assert.doesNotMatch(ui,/TrustDirectoryUnavailableUi/);
});
test("Trust submission history and reviewer each use the same separate third tab",()=>{
  for(const file of ["KmcInstitutionHistoryScreen.kt","KmcInstitutionReviewScreen.kt"])
    assert.match(read(features+"religious/"+file),/else -> "trusts"/);
  for(const file of ["InstitutionHistoryUi.kt","InstitutionReviewUi.kt"])
    assert.match(read(features+"religious/"+file),/"Trust", "ટ્રસ્ટ"/);
});
test("Lawyers and Legal use separate category requests with restricted professional privacy",()=>{
  const screen=read(features+"help/KmcHelpScreen.kt");
  const policy=read("functions/public_listing_policy.js");
  const models=read(features+"help/HelpModels.kt");
  assert.match(screen,/"category" to "lawyer"/);
  assert.match(screen,/"category" to "legal"/);
  assert.match(models,/LAWYERS\(3/);
  assert.match(models,/LEGAL\(4/);
  assert.match(policy,/"doctor", "lawyer", "legal"/);
  assert.match(policy,/owner\.professionalListingConsent !== "Yes"/);
  assert.match(policy,/raw\.phone === owner\.mobile/);
});
test("Settings uses separate view and controller, Android OS notification route and existing privacy profile",()=>{
  const screen=read(features+"settings/KmcSettingsScreen.kt");
  const ui=read(features+"settings/SettingsUi.kt");
  const home=read(features+"home/KmcHomeScreen.kt");
  const nav=read("app/src/main/java/com/kutchmuslim/enterprise/app/navigation/KmcNavigation.kt");
  assert.match(screen,/ACTION_APP_NOTIFICATION_SETTINGS/);
  assert.match(screen,/FirebaseAuth\.getInstance\(\)\.currentUser\?\.uid == verifiedUid/);
  assert.doesNotMatch(ui,/FirebaseAuth|FirebaseFirestore|FirebaseFunctions|android\.provider\.Settings/);
  assert.match(ui,/MemberScreen\("Settings", "સેટિંગ્સ"/);
  assert.match(home,/"settings" -> onFeature\("settings"\)/);
  assert.match(nav,/"settings" -> KmcSettingsScreen\(/);
  assert.match(nav,/navigate\(KmcRoutes\.Profile\)/);
});
```

## `tools/ui_bilingual_coverage.json`

```json
{
  "description": "Source-level screen checklist; presence of a UI file is not proof of runtime function. All required screens must be verified before release.",
  "version": 41,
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
      "uiSeparated": false,
      "bilingualView": false,
      "bilingualEntry": false,
      "remaining": "Complete authorized native administrator screens and workflows"
    },
    {
      "id": "safety",
      "label": "Consent Safety / Tracking",
      "scope": "required",
      "uiSeparated": false,
      "bilingualView": false,
      "bilingualEntry": false,
      "remaining": "Secure consent-based tracking and SOS not yet implemented"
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
