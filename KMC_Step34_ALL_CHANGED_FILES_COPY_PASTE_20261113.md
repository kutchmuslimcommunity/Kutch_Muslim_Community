# KMC Step 34 — Complete replacement source and configurations

Every entry contains the entire file. Paths are relative to `Kutch_Muslim_Community/`.
Only apply these files to the matching Step 33 baseline.

## `KMC_CONTINUATION_HANDOFF_STEP34.md`

```text
# Kutch Muslim Community 2.0 — Continuation handoff through Step 34

**Date:** 13 November 2026  
**Last complete snapshot:** `KMC_Step34_COMPLETE_NATIVE_SOURCE_20261113.zip`

## Mission and confirmed requirements

Build a production-grade Android Kotlin + Jetpack Compose/Firebase app with the original Flutter project as *functional and UI reference only*. Target long-term scale up to 100M members with efficient, secure backend design. Complete English/Gujarati localization and one-entry/two-language editable data; maintain one canonical member identity and privacy, consent and administrative controls. Preserve finalized Home, Login, Registration and Profile visual designs. Every eligible page must use a **separate visual UI file** from business rules, validation, Firebase/network data access and device permission management.

Basic registration is census-first; non-active members contribute to approved community statistics without signing in. On first app activation require ownership-verifying SMS OTP; initial password remains registered mobile number at user request (predictable-secret security risk must be mitigated). Later Member ID+password login needs no repeat OTP. Members can optionally change mobile/password via verified recovery. Loans and Donations deferred. Feature grid includes Jobs, Matrimony, Emergency, Assistance, Family Tree, Publish, Masjid/Madresa/Trust, Members, Loan and Donations. Do not claim deferred Trust or Lawyers/Legal independent backends are complete.

## Work before Step 34 (Steps 1–33)

Prior handoffs `KMC_CONTINUATION_HANDOFF_STEP9.md` through `KMC_CONTINUATION_HANDOFF_STEP33.md` remain in the full ZIP, along with source and tests. Source progress includes census/OTP activation foundations, member ID claims, staging security rules, privacy-controlled directories, family search, Profile save, private specialized media, publication approval, Polls, unit/contract tests, toolchain checks, separated UIs for a number of features, and bilingual input infrastructure across Registration, Profile and Publish. Importantly, most backend features remain disabled in production/staging-only and unverified end-to-end.

## Step 34 — actual changes

- Introduced `features/shared/LocalizedPublicFields.kt` using the existing `BilingualText.fromDocument` contract; fallback to original if no valid reviewed paired data; two-language search, preserving numeric fields.
- Localized Home Latest Updates text, category labels and dialog; preserved its finalized appearance and raw legacy fallback.
- Localized All Updates, Leadership, Help/Emergency directories, Religious directory/details, nearby Masjid name and Publication Review. Search accepts English or Gujarati for local member and institution results.
- Extracted `NearbyMasjidUi.kt` from device/location/data coordinator `NearbyMasjid.kt`.
- Added Kotlin tests and source UI-contract checks; a page-by-page `tools/ui_bilingual_coverage.json` ledger and fail-closed `UI-001` release readiness gate.
- Added full `STEP34_UI_BILINGUAL_COVERAGE.md` audit. All original 520 Step 33 ZIP members are retained by path unless explicitly modified; no Firebase backend source was changed this step.

## Step 34 test evidence

- `functions/npm test`: 264 passed.
- `tools/verify_step34_kotlin.py`: 17 Kotlin model checks passed.
- `tools/verify_step34_bilingual_ui.py`: 23 UI/display source checks passed.
- `tools/verify_ui_separation.py`: 6 prior groups + 8 presentation boundaries passed.
- Callable matching: 27/27; client Firestore static audit: 0 blockers / 7 review calls.
- Gradle Android build: not performed successfully; DNS failure when fetching Gradle 9.6 (`services.gradle.org`). No Firebase Emulator or physical-device test.
- Seven release blockers, including UI-001, are still active.

## Next milestone — Step 35

1. Migrate *write* flows that are still monolingual (Feedback text, Poll questions/options, institution add/edit, ambulance requests) using the existing reusable bilingual input and server allowlists; do not add client-only fake translations.
2. Finish extraction for Main Profile and Specialized Profiles and the Home Scaffold. Keep every visual element in a dedicated UI file, with ViewModels/controllers and repositories separate.
3. Add robust tests for drafts, offline retry, language-switch state preservation, sensitive field exclusions, and role-based saves.
4. Obtain actual Android compile, Firebase Emulator tests and physical-device OTP verification in a properly configured SDK/CLI environment.
5. Do not deploy unverified staging services or production Firebase rules, and never claim release-ready without a signed AAB and real tests.

## Chat continuity

The full project ZIP includes the prior handoffs and complete source. If moving to a fresh chat, attach the complete Step 34 ZIP and point the new assistant to this handoff. No need to re-upload the old Flutter ZIP if the goal remains implementation on this source.
```

## `STEP34_CHANGED_PATHS.txt`

```text
app/src/main/java/com/kutchmuslim/enterprise/features/shared/LocalizedPublicFields.kt
app/src/main/java/com/kutchmuslim/enterprise/features/home/HomeModels.kt
app/src/main/java/com/kutchmuslim/enterprise/features/home/HomeRepository.kt
app/src/main/java/com/kutchmuslim/enterprise/features/home/HomeComponents.kt
app/src/main/java/com/kutchmuslim/enterprise/features/home/KmcHomeScreen.kt
app/src/main/java/com/kutchmuslim/enterprise/features/content/KmcUpdatesScreen.kt
app/src/main/java/com/kutchmuslim/enterprise/features/members/KmcLeadershipScreen.kt
app/src/main/java/com/kutchmuslim/enterprise/features/help/HelpRepository.kt
app/src/main/java/com/kutchmuslim/enterprise/features/help/KmcHelpScreen.kt
app/src/main/java/com/kutchmuslim/enterprise/features/religious/KmcReligiousScreen.kt
app/src/main/java/com/kutchmuslim/enterprise/features/religious/ReligiousUi.kt
app/src/main/java/com/kutchmuslim/enterprise/features/home/NearbyMasjid.kt
app/src/main/java/com/kutchmuslim/enterprise/features/publish/PublicationReviewUi.kt
app/src/main/java/com/kutchmuslim/enterprise/features/home/NearbyMasjidUi.kt
```

## `STEP34_UI_BILINGUAL_COVERAGE.md`

```text
# Kutch Muslim Community 2.0 — Step 34 UI and bilingual coverage

**Date:** 13 November 2026  
**Baseline:** Step 33 complete native source ZIP  
**Scope:** Display existing reviewed bilingual metadata in Home Latest Updates and other relevant public views, separate Nearby Masjid UI, establish application-wide coverage gate.

## Principle and implementation

- The bilingual entry schema remains `bilingualFields.<field>.{originalText,nameEn,nameGu,sourceLanguage,counterpartStatus}`. Source text is authoritative; suggested text is editable but never assumed correct. No new network translation logic has been added in this milestone.
- `features/shared/LocalizedPublicFields.kt` provides the single Firebase-independent display adapter for public DTOs, including two-language search and legacy fallback.
- `HomeRepository` reads approved news title/description and reviewed bilingual metadata; `HomeModels` chooses user-facing text. `HomeComponents` and the update dialog render the value in the selected language. Title/description data and UI are kept separate.
- `All Updates`, `Members/Leadership`, `Help`, `Religious directory/details`, `Nearby Masjid`, and `Publication Review` now use the shared adapter instead of blindly presenting only the raw English/Gujarati source text.
- `NearbyMasjidUi.kt` is a separate visual component; `NearbyMasjid.kt` owns location permission, lifecycle and data/prayer coordination. The layout and Home theme are preserved.
- Raw backend filters (Taluka, Samaj, location) are not mutated by changing the display language. Member ID, mobile, Waqf number, geographic coordinates, time, role authorization and status do not undergo translation.
- All automatic English/Gujarati conversion remains a *suggestion* requiring the previously approved safe review/correction mechanism. Legacy records lacking reviewed pairs are displayed exactly as stored.

## Honest per-page implementation status

A machine-readable `tools/ui_bilingual_coverage.json` tracks 20 screen groups (18 required, 2 deferred). **Four required groups are source-level complete for basic view/layout separation and current applicable input fields; 14 have pending coverage.** All remain subject to device and Firebase testing. Full list and outstanding actions: `python tools/check_ui_bilingual_coverage.py`.

| Group | UI separate | Bilingual status | Remaining significant work |
|---|---|---|---|
| Login / Recovery | Yes | Labels; identifiers intentionally not translated | Live OTP/password recovery and Android QA |
| Registration | Yes | Partial: eight name fields | Other eligible typed fields, related records |
| Home / Nearby Masjid | Partial overall, Nearby Masjid UI newly separated | Welcome, news and nearest Masjid read reviewed pairs | Home Scaffold extraction; runtime QA |
| All Updates | Yes | Bilingual approved listing | Live staging query |
| Main Profile | Partial | Partial | Main Profile extraction, complete inputs |
| Specialized Profiles | No complete separation | Partial | Career, Matrimonial, Medical, Legal, Official |
| Jobs | Yes | Listings bilingual | Candidate/editor forms |
| Family Tree | Yes | Shared names bilingual | Relative add/edit translation and tests |
| Emergency / Assistance | Yes | Directory display bilingual | Ambulance request bilingual input/save |
| Feedback | Yes | Static labels; dynamic text not yet bilingual | Message conversion, storage and ticket replies |
| Members / Leadership | Yes | Consent-controlled directory display bilingual | Authorized office-entry workflow |
| Polls | Yes | Static labels only | Poll questions/options localization and administration |
| Publish / Review | Yes | Bilingual submission and moderation | Remaining location inputs and real workflow QA |
| Masjid/Madresa/Trust | Yes | Directory/details partially bilingual | Institution editing schema, Trust service |
| Admin, Safety, Settings | No complete native UI | Incomplete | Dedicated production-ready modules |
| Loans, Donations | Deferred | Deferred | Not a core-release requirement |

## Tests and boundaries

- `npm test` in `functions/` — 264 backend tests passing, no backend changes.
- `python tools/verify_step34_bilingual_ui.py` — 23 source-level UI/bilingual guards passing.
- `python tools/verify_ui_separation.py` — 6 prior groups + 8 presentation boundaries passing.
- `python tools/verify_step34_kotlin.py` — 17 Kotlin bilingual model checks passing with test-only PublicRecord stub.
- `node tools/check_callable_contract.cjs` — 27/27 known local exports matched.
- `node tools/audit_client_firestore_access.cjs` — 0 known blockers, 7 review calls.
- `node tools/check_release_readiness.js` — intentionally fails: **7 blockers** (the 6 earlier blockers plus **UI-001** until all required bilingual/UI boundaries are complete).
- `bash ./gradlew :app:assembleDebug --offline --no-daemon` — cannot run source compilation because the wrapper tries to download Gradle 9.6 from an unreachable `services.gradle.org`.
- Firebase Emulator, device, release AAB, and Google Play checks **not performed**.

**No live Firebase deployment/data/rules change.** This source ZIP is not a production-ready app.
```

## `app/src/main/java/com/kutchmuslim/enterprise/features/content/KmcUpdatesScreen.kt`

```kotlin
package com.kutchmuslim.enterprise.features.content

import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.kutchmuslim.enterprise.features.shared.FirestorePages
import com.kutchmuslim.enterprise.features.shared.PublicRecord
import com.kutchmuslim.enterprise.features.shared.localizedFirst

/** State/data coordinator; edit UpdatesUi.kt for layout-only changes. */
@Composable
fun KmcUpdatesScreen(onBack: () -> Unit, onHome: () -> Unit, initial: String = "all") {
    val context = LocalContext.current
    val types = listOf("all", "death", "event", "news")
    var tab by remember(initial) { mutableIntStateOf(types.indexOf(initial).coerceAtLeast(0)) }
    val type = types[tab]
    val db = remember { FirebaseFirestore.getInstance() }
    val pages = remember(type) {
        FirestorePages {
            var query: Query = db.collection("news").whereEqualTo("status", "Approved")
            if (type != "all") query = query.whereEqualTo("type", type)
            query.orderBy("timestamp", Query.Direction.DESCENDING)
        }
    }
    LaunchedEffect(pages) { pages.load() }
    val language = if (com.kutchmuslim.enterprise.features.shared.isGujarati()) "gu" else "en"
    UpdatesPageUi(
        tab = tab,
        onTabChanged = { tab = it },
        updates = pages.rows.filter { it.isPublic() }.map { it.asCommunityUpdate(language) },
        loading = pages.loading,
        more = pages.more,
        error = pages.error,
        onRefresh = pages::refresh,
        onLoadMore = pages::load,
        onOpenImage = { url ->
            if (url.startsWith("https://")) {
                runCatching {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                }
            }
        },
        onBack = onBack,
        onHome = onHome
    )
}

private fun PublicRecord.asCommunityUpdate(language: String) = CommunityUpdate(
    id = id,
    type = text("type"),
    title = localizedFirst(language, "title", "nameOfDeceased", "type"),
    date = first("date", "eventDate"),
    // Published articles have a separate sanitized description. Old records fall back to text.
    description = localizedFirst(language, "description", "text", "message"),
    imageUrl = first("image", "imageUrl"),
    location = localizedFirst(language, "cityVillage", "taluka")
)
```

## `app/src/main/java/com/kutchmuslim/enterprise/features/help/HelpRepository.kt`

```kotlin
package com.kutchmuslim.enterprise.features.help

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.functions.FirebaseFunctions
import java.util.UUID
import com.kutchmuslim.enterprise.features.shared.PublicRecord
import com.kutchmuslim.enterprise.features.shared.localizedText
import com.kutchmuslim.enterprise.features.shared.localizedFirst

/** All ambulance booking transport and authentication checks live outside Compose UI. */
internal class HelpRepository(
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
    private val functions: FirebaseFunctions = FirebaseFunctions.getInstance("asia-south1")
) {
    fun requestAmbulance(
        verifiedUid: String,
        serviceId: String,
        draft: AmbulanceRequestDraft,
        requestId: String,
        onSuccess: () -> Unit,
        onFailure: () -> Unit
    ) {
        if (verifiedUid.isBlank() || auth.currentUser?.uid != verifiedUid ||
            serviceId.isBlank() || !HelpRequestPolicy.valid(draft)) {
            onFailure()
            return
        }
        functions.getHttpsCallable("requestCommunityAmbulanceV2").call(
            mapOf(
                "serviceId" to serviceId,
                "requestId" to requestId,
                "patientName" to draft.patientName.trim(),
                "mobile" to draft.mobile,
                "pickupLocation" to draft.pickupLocation.trim(),
                "dropLocation" to draft.destination.trim(),
                "requiredDateTime" to draft.requiredDateTime.trim(),
                "notes" to draft.notes.trim()
            )
        ).addOnSuccessListener { onSuccess() }.addOnFailureListener { onFailure() }
    }

    fun newRequestId(): String = UUID.randomUUID().toString()
}

/** Converts server-approved directory DTOs into stable UI-only models. */
internal fun PublicRecord.asHelpDirectoryItem(tab: Int, language: String = "en"): HelpDirectoryItem {
    val name = when (tab) {
        0 -> listOf(localizedText("name", language), localizedText("surname", language))
            .filter(String::isNotBlank).joinToString(" ")
        1 -> localizedFirst(language, "name", "serviceName", "providerName")
        else -> localizedFirst(language, "name", "fullName")
    }
    val location = if (tab == 1) localizedFirst(language, "location", "cityVillage", "taluka") else
        listOf(localizedText("taluka", language), localizedFirst(language, "cityVillage", "village"))
            .filter(String::isNotBlank).joinToString(", ")
    return HelpDirectoryItem(
        id = id, name = name, bloodGroup = text("bloodGroup"),
        gender = text("gender"), age = text("age"), location = location,
        // Phone, blood group, and verification status must remain canonical, never translated.
        phone = first("phone", "mobile", "contact", "workPhone"),
        service = localizedFirst(language, "ambulanceType", "type", "description"),
        specialization = localizedFirst(language, "speciality", "specialization", "serviceName"),
        organisation = localizedFirst(language, "organisation", "businessName", "clinicName"),
        timings = text("timings"), verified = fields["verified"] == true
    )
}
```

## `app/src/main/java/com/kutchmuslim/enterprise/features/help/KmcHelpScreen.kt`

```kotlin
package com.kutchmuslim.enterprise.features.help

import androidx.compose.runtime.*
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

    LaunchedEffect(backendTab, donors) {
        when (backendTab) {
            0 -> donors.load()
            1 -> ambulances.load()
            2 -> doctors.load()
            else -> legal.load()
        }
    }
    val page = when (backendTab) { 0 -> donors; 1 -> ambulances; 2 -> doctors; else -> legal }

    HelpPageUi(
        section = section, tab = tab, backendTab = backendTab, onTabChange = { tab = it }, bloodGroup = bloodGroup,
        onBloodGroupChange = { bloodGroup = it }, taluka = taluka,
        onTalukaChange = { taluka = it },
        talukaOptions = listOf("") + RegistrationCatalog.taluka.map { it.id },
        records = page.rows.map { it.asHelpDirectoryItem(backendTab, language) }, loading = page.loading, more = page.more,
        error = page.error, onRefresh = page::refresh, onLoadMore = page::load,
        bookingService = bookingService, bookingBusy = bookingBusy,
        bookingDone = bookingDone, bookingError = bookingError,
        onOpenBooking = { service ->
            bookingService = service
            bookingRequestId = repository.newRequestId()
            bookingBusy = false; bookingDone = false; bookingError = false
        },
        onCloseBooking = { bookingService = null },
        onSubmitBooking = { draft ->
            val service = bookingService
            if (!bookingBusy && !bookingDone && service != null && HelpRequestPolicy.valid(draft)) {
                bookingBusy = true; bookingError = false
                repository.requestAmbulance(verifiedUid, service.id, draft, bookingRequestId,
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

## `app/src/main/java/com/kutchmuslim/enterprise/features/home/HomeComponents.kt`

```kotlin
package com.kutchmuslim.enterprise.features.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kutchmuslim.enterprise.features.registration.RegOption
import com.kutchmuslim.enterprise.features.registration.RegistrationCatalog
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

internal val HomeBlue = Color(0xFF4054B5)
internal val HomeDeepBlue = Color(0xFF4054B5)
internal val HomeBg = Color.White
internal val HomeInk = Color(0xFF16171B)
internal val HomeMuted = Color(0xFF777E8D)
internal val HomeBorder = Color(0xFFE8E8EA)
internal val HomeWhite = Color.White

internal fun localized(gu: Boolean, en: String, guValue: String) = if (gu) guValue else en

@Composable
internal fun HomeWelcome(
    gu: Boolean, name: String, surname: String, refreshToken: Int, onMasjid: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = HomeWhite,
        shape = RoundedCornerShape(15.dp),
        border = BorderStroke(1.dp, HomeBorder),
        shadowElevation = 1.dp
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().heightIn(min = 88.dp).padding(horizontal = 15.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Text(localized(gu, "Welcome", "સ્વાગત"), color = Color(0xFF4C5362), fontSize = 13.sp)
                Text(
                    "$name $surname".trim().ifBlank { localized(gu, "Member", "સભ્ય") },
                    fontSize = 21.sp, lineHeight = 24.sp, maxLines = 2,
                    overflow = TextOverflow.Ellipsis, color = HomeInk,
                    fontWeight = FontWeight.ExtraBold
                )
            }
            Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
                NearbyMasjid(gu, refreshToken, onMasjid)
            }
        }
    }
}

@Composable
internal fun HomeNewsSection(
    gu: Boolean, updates: List<HomeUpdate>, loading: Boolean,
    cache: Boolean, error: String?, onOpen: (HomeUpdate) -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(), color = HomeWhite,
        shape = RoundedCornerShape(15.dp), border = BorderStroke(1.dp, HomeBorder),
        shadowElevation = 1.dp
    ) {
        Column(Modifier.fillMaxWidth().padding(15.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("▤", color = HomeBlue, fontSize = 29.sp, lineHeight = 32.sp)
                Spacer(Modifier.width(9.dp))
                Text(
                    localized(gu, "Latest Updates", "તાજેતરના સમાચાર"),
                    color = HomeInk, fontSize = 19.sp, fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.weight(1f)
                )
                if (cache && updates.isNotEmpty()) Text(localized(gu, "Offline", "ઓફલાઇન"), color = HomeMuted, fontSize = 10.sp)
            }
            when {
                loading -> Box(Modifier.fillMaxWidth().height(152.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = HomeBlue, modifier = Modifier.size(27.dp))
                }
                error != null -> Box(Modifier.fillMaxWidth().height(152.dp), contentAlignment = Alignment.Center) {
                    Text(localized(gu, "Updates unavailable", "સમાચાર ઉપલબ્ધ નથી"), color = HomeMuted, fontSize = 14.sp)
                }
                updates.isEmpty() -> Box(Modifier.fillMaxWidth().height(152.dp), contentAlignment = Alignment.Center) {
                    Text(localized(gu, "No updates available", "હાલ કોઈ સમાચાર નથી"), color = HomeMuted, fontSize = 15.sp)
                }
                else -> {
                    Spacer(Modifier.height(14.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(updates, key = { it.id }) { item ->
                            Surface(
                                onClick = { onOpen(item) }, modifier = Modifier.width(255.dp).heightIn(min = 140.dp),
                                color = Color(0xFFF9FAFE), shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, HomeBorder)
                            ) {
                                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                                    Text(
                                        when (item.type.lowercase(Locale.ROOT)) {
                                            "death", "deathnews" -> "🕊️"
                                            "event" -> "📅"
                                            "job" -> "💼"
                                            else -> "📰"
                                        } + "  " + localizedHomeUpdateType(item.type, if (gu) "gu" else "en"),
                                        color = HomeBlue, fontSize = 12.sp, fontWeight = FontWeight.Bold
                                    )
                                    Text(item.displayText(if (gu) "gu" else "en"),
                                        color = HomeInk, fontSize = 13.sp, lineHeight = 18.sp,
                                        maxLines = 4, overflow = TextOverflow.Ellipsis)
                                    if (item.publishedMillis > 0) Text(
                                        SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date(item.publishedMillis)),
                                        color = HomeMuted, fontSize = 11.sp
                                    )
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                }
            }
        }
    }
}

@Composable
internal fun HomeStatisticsSection(
    gu: Boolean, numbers: CommunityNumbers?, loading: Boolean, error: String?,
    filters: CommunityFilters, onFilters: () -> Unit, onRetry: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(), color = HomeWhite,
        shape = RoundedCornerShape(15.dp), border = BorderStroke(1.dp, HomeBorder),
        shadowElevation = 2.dp
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 15.dp, vertical = 20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    localized(gu, "Community Statistics", "સમુદાયના આંકડા"),
                    color = HomeInk, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onFilters, modifier = Modifier.size(40.dp)) {
                    HomeStatIcon("filter", HomeBlue, Modifier.size(22.dp))
                }
            }
            if (filters.callableData().isNotEmpty()) {
                Text(filters.callableData().values.joinToString(" · "), fontSize = 11.sp,
                    color = HomeMuted, maxLines = 2)
            }
            Spacer(Modifier.height(12.dp))
            when {
                loading -> LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = HomeBlue)
                numbers != null -> {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        HomeStatIcon("members", HomeBlue, Modifier.size(25.dp))
                        Spacer(Modifier.width(12.dp))
                        Text(localized(gu, "Total Registered Members", "કુલ નોંધાયેલા સભ્યો"),
                            color = HomeInk, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f))
                        Text(numbers.total.toString(), color = Color(0xFF4B5261), fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold)
                    }
                    Spacer(Modifier.height(17.dp))
                    val rows = listOf(
                        StatLine("poor", localized(gu, "Poor", "ગરીબ"), numbers.poor, Color(0xFFEC393B)),
                        StatLine("unemployed", localized(gu, "Unemployed", "બેરોજગાર"), numbers.unemployed, Color(0xFFFF9800)),
                        StatLine("uneducated", localized(gu, "Uneducated", "અશિક્ષિત"), numbers.uneducated, Color(0xFF208AE6)),
                        StatLine("unmarried", localized(gu, "Unmarried/Widow/Divorced", "અપરિણીત/વિધવા/છૂટાછેડા"), numbers.unmarriedWidowDivorced, Color(0xFF743CBD)),
                        StatLine("disabled", localized(gu, "Disabled", "દિવ્યાંગ"), numbers.disabled, Color(0xFF009C8D)),
                        StatLine("islamic", localized(gu, "Islamic Education", "ઇસ્લામિક શિક્ષણ"), numbers.islamicEducation, Color(0xFF43A047))
                    )
                    rows.forEachIndexed { index, line ->
                        HomeStatsLine(line, numbers.total)
                        if (index != rows.lastIndex) Spacer(Modifier.height(13.dp))
                    }
                }
                else -> {
                    Text(localized(gu, "Statistics unavailable", "આંકડા ઉપલબ્ધ નથી"),
                        color = HomeMuted, fontSize = 13.sp)
                    if (!error.isNullOrBlank()) Text(error, color = HomeMuted, fontSize = 11.sp)
                    TextButton(onClick = onRetry) {
                        Text(localized(gu, "Retry", "ફરી પ્રયાસ કરો"), color = HomeBlue)
                    }
                }
            }
        }
    }
}

private data class StatLine(val icon: String, val label: String, val count: Long?, val color: Color)

@Composable
private fun HomeStatsLine(line: StatLine, total: Long) {
    val proportion = if (line.count != null && total > 0) (line.count.toFloat() / total).coerceIn(0f, 1f) else 0f
    val percent = if (line.count != null) {
        if (total > 0L) (line.count.toDouble() * 100 / total).toInt().toString() + "%" else "0%"
    } else null
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            HomeStatIcon(line.icon, line.color, Modifier.size(23.dp))
            Spacer(Modifier.width(12.dp))
            Text(line.label, color = HomeInk, fontSize = 13.sp, lineHeight = 16.sp,
                modifier = Modifier.weight(1f))
            Text(line.count?.toString() ?: "—", color = Color(0xFF4A4F5B),
                fontSize = 14.sp, fontWeight = FontWeight.Medium)
            if (percent != null) {
                Spacer(Modifier.width(4.dp))
                Text("($percent)", color = Color(0xFFA2A2A5), fontSize = 12.sp)
            }
        }
        Box(Modifier.fillMaxWidth().height(4.dp).background(line.color.copy(alpha = 0.10f))) {
            Box(Modifier.fillMaxWidth(proportion).fillMaxHeight().background(line.color))
        }
    }
}

@Composable
private fun HomeStatIcon(type: String, color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        fun line(x1: Float, y1: Float, x2: Float, y2: Float, thickness: Float = .09f) =
            drawLine(color, Offset(w * x1, h * y1), Offset(w * x2, h * y2), w * thickness)
        fun circle(x: Float, y: Float, radius: Float, stroke: Boolean = false) =
            drawCircle(color, w * radius, Offset(w * x, h * y),
                style = if (stroke) Stroke(width = w * .075f) else androidx.compose.ui.graphics.drawscope.Fill)
        fun polygon(vararg points: Pair<Float, Float>) {
            val p = Path().apply {
                moveTo(w * points[0].first, h * points[0].second)
                points.drop(1).forEach { lineTo(w * it.first, h * it.second) }
                close()
            }
            drawPath(p, color)
        }
        when (type) {
            "members" -> {
                circle(.5f, .27f, .17f); circle(.19f, .39f, .12f); circle(.81f, .39f, .12f)
                drawRoundRect(color, Offset(w * .25f, h * .53f), Size(w * .5f, h * .39f), CornerRadius(w * .17f))
                drawRoundRect(color, Offset(w * .02f, h * .61f), Size(w * .2f, h * .31f), CornerRadius(w * .09f))
                drawRoundRect(color, Offset(w * .78f, h * .61f), Size(w * .2f, h * .31f), CornerRadius(w * .09f))
            }
            "poor" -> {
                circle(.5f, .5f, .42f, stroke = true); circle(.36f, .39f, .055f); circle(.65f, .39f, .055f)
                line(.34f, .73f, .48f, .63f, .06f); line(.48f, .63f, .64f, .73f, .06f)
            }
            "unemployed" -> {
                drawRoundRect(color, Offset(w * .09f, h * .32f), Size(w * .82f, h * .56f), CornerRadius(w * .08f))
                drawRoundRect(color, Offset(w * .34f, h * .12f), Size(w * .32f, h * .24f), CornerRadius(w * .05f), style = Stroke(width = w * .085f))
                line(.11f, .56f, .89f, .56f, .05f)
            }
            "uneducated" -> {
                polygon(.02f to .37f, .5f to .12f, .98f to .37f, .5f to .63f)
                drawRoundRect(color, Offset(w * .23f, h * .59f), Size(w * .54f, h * .2f), CornerRadius(w * .06f))
                line(.91f, .4f, .91f, .77f, .06f)
            }
            "unmarried" -> {
                circle(.52f, .28f, .14f)
                polygon(.48f to .49f, .23f to .89f, .83f to .89f, .62f to .49f)
                drawLine(color, Offset(w * .12f, h * .09f), Offset(w * .91f, h * .96f), w * .09f)
            }
            "disabled" -> {
                circle(.61f, .74f, .2f, stroke = true); circle(.39f, .16f, .105f)
                line(.39f, .28f, .45f, .58f); line(.43f, .54f, .7f, .55f); line(.65f, .55f, .78f, .75f)
                line(.44f, .6f, .27f, .83f)
            }
            "islamic" -> {
                drawRoundRect(color, Offset(w * .18f, h * .08f), Size(w * .66f, h * .83f), CornerRadius(w * .06f))
                drawLine(Color.White, Offset(w * .29f, h * .13f), Offset(w * .29f, h * .83f), w * .06f)
                drawLine(Color.White, Offset(w * .42f, h * .41f), Offset(w * .73f, h * .41f), w * .065f)
                drawLine(Color.White, Offset(w * .42f, h * .58f), Offset(w * .73f, h * .58f), w * .065f)
            }
            "filter" -> polygon(.05f to .13f, .95f to .13f, .6f to .54f, .6f to .92f, .4f to .78f, .4f to .54f)
        }
    }
}

@Composable
internal fun HomeFiltersDialog(
    gu: Boolean, current: CommunityFilters, onCancel: () -> Unit,
    onApply: (CommunityFilters) -> Unit
) {
    var taluka by remember(current) { mutableStateOf(current.taluka) }
    var city by remember(current) { mutableStateOf(current.city) }
    var samaj by remember(current) { mutableStateOf(current.samaj) }
    var gender by remember(current) { mutableStateOf(current.gender) }
    AlertDialog(
        onDismissRequest = onCancel, containerColor = HomeWhite,
        title = { Text(localized(gu, "Statistics Filters", "આંકડાના ફિલ્ટર"), color = HomeInk) },
        text = {
            Column(Modifier.heightIn(max = 410.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)) {
                HomeFilterSelect(localized(gu, "Taluka", "તાલુકો"), taluka, RegistrationCatalog.taluka, gu) {
                    taluka = it; city = ""
                }
                HomeFilterSelect(localized(gu, "City / Village", "શહેર / ગામ"), city,
                    if (taluka.isNotBlank()) RegistrationCatalog.category("cityVillage", taluka) else emptyList(), gu) { city = it }
                HomeFilterSelect(localized(gu, "Samaj", "સમાજ"), samaj, RegistrationCatalog.samaj, gu) { samaj = it }
                HomeFilterSelect(localized(gu, "Gender", "લિંગ"), gender, RegistrationCatalog.gender, gu) { gender = it }
            }
        },
        confirmButton = {
            TextButton(onClick = { onApply(CommunityFilters(taluka, city, samaj, gender)) }) {
                Text(localized(gu, "Apply", "લાગુ કરો"), color = HomeBlue)
            }
        },
        dismissButton = {
            TextButton(onClick = { onApply(CommunityFilters()) }) {
                Text(localized(gu, "Reset", "રીસેટ"), color = HomeMuted)
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HomeFilterSelect(
    title: String, selected: String, choices: List<RegOption>, gu: Boolean,
    onChange: (String) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded = expanded,
        onExpandedChange = { if (choices.isNotEmpty()) expanded = !expanded }) {
        OutlinedTextField(
            value = if (selected.isBlank()) localized(gu, "All", "બધા")
            else choices.firstOrNull { it.id == selected }?.label(if (gu) "gu" else "en") ?: selected,
            onValueChange = {}, readOnly = true, singleLine = true,
            label = { Text(title) }, trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
            modifier = Modifier.fillMaxWidth().menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
            shape = RoundedCornerShape(12.dp)
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false },
            modifier = Modifier.heightIn(max = 250.dp)) {
            (listOf(RegOption("", "All", "બધા")) + choices).forEach { option ->
                DropdownMenuItem(
                    text = { Text(option.label(if (gu) "gu" else "en")) },
                    onClick = { expanded = false; onChange(option.id) }
                )
            }
        }
    }
}
```

## `app/src/main/java/com/kutchmuslim/enterprise/features/home/HomeModels.kt`

```kotlin
package com.kutchmuslim.enterprise.features.home

import com.kutchmuslim.enterprise.core.common.bilingual.BilingualText

/** Only approved public announcements are mapped to the Home feed. */
internal data class HomeUpdate(
    val id: String,
    val text: String,
    val type: String,
    val publishedMillis: Long,
    val title: BilingualText = BilingualText.fromInput(""),
    val description: BilingualText = BilingualText.fromInput("")
) {
    /** Preserve legacy news text, render reviewed bilingual title/description when available. */
    fun displayText(language: String): String {
        if (title.originalText.isBlank()) return text
        return listOf(title.display(language), description.display(language))
            .filter(String::isNotBlank).joinToString(" — ").ifBlank { text }
    }
}

internal fun localizedHomeUpdateType(type: String, language: String): String {
    val gu = language == "gu"
    return when (type.lowercase()) {
        "death", "deathnews" -> if (gu) "અવસાન" else "Death"
        "job" -> if (gu) "નોકરી" else "Job"
        "event" -> if (gu) "કાર્યક્રમ" else "Event"
        "news" -> if (gu) "સમાચાર" else "News"
        else -> if (gu) "સમાચાર" else "Update"
    }
}

/** Null is an unavailable or privacy-suppressed count, NEVER zero. */
internal data class CommunityNumbers(
    val total: Long,
    val poor: Long?,
    val unemployed: Long?,
    val uneducated: Long?,
    val unmarriedWidowDivorced: Long?,
    val disabled: Long?,
    val islamicEducation: Long?,
    val details: Map<String, Long?> = emptyMap(),
    val version: Int = 1,
    val asOf: String? = null
) {
    val verifiedDefinitions: Boolean get() = version >= 2
    fun detail(key: String): Long? = details[key]
}

/**
 * Callable result parsing. Legacy getCommunityStatistics has 7 flat fields.
 * V2 additionally returns age, gender, marital, work, income and quality details.
 */
internal fun communityNumbersFrom(data: Map<*, *>): CommunityNumbers {
    fun count(value: Any?): Long? = when (value) {
        is Number -> value.toLong().takeIf { it >= 0 }
        is String -> value.toLongOrNull()?.takeIf { it >= 0 }
        else -> null
    }
    val total = count(data["total"])
        ?: throw IllegalArgumentException("Statistics response has no valid member total")
    val version = (data["version"] as? Number)?.toInt() ?: 1
    if (version >= 2 && data["ready"] != true) {
        throw IllegalArgumentException("Statistics backfill not complete")
    }
    val rawDetails = data["details"] as? Map<*, *>
    val details = rawDetails?.entries?.mapNotNull { entry ->
        val key = entry.key as? String ?: return@mapNotNull null
        key to count(entry.value)
    }?.toMap().orEmpty()
    return CommunityNumbers(
        total = total,
        poor = count(data["poor"]),
        unemployed = count(data["unemployed"]),
        uneducated = count(data["uneducated"]),
        unmarriedWidowDivorced = count(data["unmarriedWidowDivorced"]),
        disabled = count(data["disabled"]),
        islamicEducation = count(data["islamicEducation"]),
        details = details,
        version = version,
        asOf = data["asOf"]?.toString()
    )
}

internal data class CommunityFilters(
    val taluka: String = "",
    val city: String = "",
    val samaj: String = "",
    val gender: String = ""
) {
    fun callableData(): Map<String, String> = buildMap {
        if (taluka.isNotBlank()) put("taluka", taluka)
        if (city.isNotBlank() && taluka.isNotBlank()) put("city", city)
        if (samaj.isNotBlank()) put("samaj", samaj)
        if (gender.isNotBlank()) put("gender", gender)
    }
}
```

## `app/src/main/java/com/kutchmuslim/enterprise/features/home/HomeRepository.kt`

```kotlin
package com.kutchmuslim.enterprise.features.home

import com.google.firebase.Timestamp
import com.kutchmuslim.enterprise.core.common.bilingual.BilingualText
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.Query
import com.google.firebase.functions.FirebaseFunctions
import com.google.firebase.functions.FirebaseFunctionsException

/**
 * Home reads the signed-in member and approved public updates from Firestore.
 * Community statistics come from Cloud Functions, not a client-side users scan.
 *
 * This screen intentionally accepts only getCommunityStatisticsV2.
 * Pending/deployed-backend failures are surfaced as unavailable data.
 */
internal class HomeRepository(
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance(),
    private val functions: FirebaseFunctions = FirebaseFunctions.getInstance("asia-south1")
) {
    fun observeMember(
        uid: String,
        onMember: (BilingualText, BilingualText) -> Unit
    ): ListenerRegistration = db.collection("users")
        .document(uid)
        .addSnapshotListener(MetadataChanges.INCLUDE) { snap, _ ->
            if (auth.currentUser?.uid != uid) return@addSnapshotListener
            if (snap?.exists() == true) {
                val data = snap.data.orEmpty()
                onMember(BilingualText.fromDocument(data, "name"),
                    BilingualText.fromDocument(data, "surname"))
            }
        }

    fun observeApprovedNews(
        uid: String,
        onNews: (List<HomeUpdate>, Boolean, String?) -> Unit
    ): ListenerRegistration = db.collection("news")
        // Firestore rules are not filters. Ordinary members may list approved records,
        // but may not freely query all members' pending or statusless news.
        .whereEqualTo("status", "Approved")
        .orderBy("timestamp", Query.Direction.DESCENDING)
        .limit(50)
        .addSnapshotListener(MetadataChanges.INCLUDE) { snap, error ->
            if (auth.currentUser?.uid != uid) return@addSnapshotListener
            if (error != null) {
                onNews(emptyList(), false, "Unable to load latest updates. Please retry.")
                return@addSnapshotListener
            }
            if (snap == null) return@addSnapshotListener
            val items = snap.documents.mapNotNull { doc ->
                val content = doc.getString("text")?.trim().orEmpty()
                if (content.isBlank()) return@mapNotNull null
                val publishedAt = when (val raw = doc.get("timestamp")) {
                    is Timestamp -> raw.toDate().time
                    is Number -> raw.toLong()
                    else -> 0L
                }
                val fields = doc.data.orEmpty()
                HomeUpdate(
                    id = doc.id,
                    text = content.take(1200),
                    type = doc.getString("type").orEmpty(),
                    publishedMillis = publishedAt,
                    title = BilingualText.fromDocument(fields, "title"),
                    description = BilingualText.fromDocument(fields, "description")
                )
            }
            onNews(items, snap.metadata.isFromCache, null)
        }

    /**
     * Only the new, explicitly reviewed aggregate contract may supply Home counts.
     * An unavailable or unfinished backend is an unavailable statistic, never a
     * reason to scan private member records or silently switch to legacy logic.
     */
    fun requestStatistics(
        uid: String,
        filters: CommunityFilters,
        onResult: (CommunityNumbers?, String?) -> Unit
    ) {
        if (auth.currentUser?.uid != uid) {
            onResult(null, "Sign in required")
            return
        }

        functions.getHttpsCallable("getCommunityStatisticsV2")
            .call(filters.callableData())
            .addOnSuccessListener { result ->
                if (auth.currentUser?.uid != uid) return@addOnSuccessListener

                val response = result.data as? Map<*, *>
                val numbers = response?.let {
                    runCatching { communityNumbersFrom(it) }.getOrNull()
                }

                if (numbers == null || !numbers.verifiedDefinitions) {
                    onResult(null, "Community statistics are not ready yet")
                } else {
                    onResult(numbers, null)
                }
            }
            .addOnFailureListener { failure ->
                if (auth.currentUser?.uid != uid) return@addOnFailureListener

                val code = (failure as? FirebaseFunctionsException)?.code
                val message = when (code) {
                    FirebaseFunctionsException.Code.UNAUTHENTICATED ->
                        "Please sign in again to view statistics"
                    FirebaseFunctionsException.Code.PERMISSION_DENIED ->
                        "Statistics access is not permitted"
                    FirebaseFunctionsException.Code.FAILED_PRECONDITION ->
                        "Community statistics are being prepared"
                    FirebaseFunctionsException.Code.NOT_FOUND,
                    FirebaseFunctionsException.Code.UNIMPLEMENTED ->
                        "Community statistics service is not deployed"
                    FirebaseFunctionsException.Code.UNAVAILABLE,
                    FirebaseFunctionsException.Code.DEADLINE_EXCEEDED ->
                        "Statistics service is temporarily unavailable"
                    else -> "Unable to load community statistics. Tap retry."
                }
                onResult(null, message)
            }
    }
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

## `app/src/main/java/com/kutchmuslim/enterprise/features/home/NearbyMasjid.kt`

```kotlin
package com.kutchmuslim.enterprise.features.home

import com.kutchmuslim.enterprise.features.shared.localizedFirst

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.os.Looper
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.kutchmuslim.enterprise.features.religious.ReligiousData
import com.kutchmuslim.enterprise.features.religious.coordinates
import com.kutchmuslim.enterprise.features.religious.distanceMeters
import com.kutchmuslim.enterprise.features.religious.nextPrayer
import com.kutchmuslim.enterprise.features.religious.prayerLabel
import com.kutchmuslim.enterprise.features.shared.PublicRecord
import kotlinx.coroutines.delay
import java.util.Calendar
import java.util.Locale

/** Compact Firestore-backed nearest-Masjid details displayed in the Welcome card. */
@Composable
internal fun NearbyMasjid(gu: Boolean, refreshToken: Int, onDirectory: () -> Unit) {
    val context = LocalContext.current
    val manager = remember(context) { context.getSystemService(Context.LOCATION_SERVICE) as LocationManager }
    fun hasPermission() = listOf(Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION)
        .any { ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED }
    var allowed by remember { mutableStateOf(hasPermission()) }
    var position by remember { mutableStateOf<Location?>(null) }
    var masjids by remember { mutableStateOf<List<PublicRecord>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var issue by remember { mutableStateOf<String?>(null) }
    var clock by remember { mutableStateOf(Calendar.getInstance()) }
    var retry by remember { mutableIntStateOf(0) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var resumed by remember(lifecycle) { mutableStateOf(lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) }

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        allowed = hasPermission()
        retry++
    }
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, _ -> resumed = lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED) }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(refreshToken, retry) {
        loading = true
        ReligiousData.load("masjids", refreshToken > 0 || retry > 0) { records, error ->
            masjids = records.orEmpty()
            issue = error
            loading = false
        }
    }
    LaunchedEffect(Unit) {
        while (true) {
            clock = Calendar.getInstance()
            delay(60_000)
        }
    }
    DisposableEffect(allowed, resumed, retry, refreshToken) {
        val listener = object : LocationListener {
            override fun onLocationChanged(location: Location) { position = location }
            override fun onProviderEnabled(provider: String) = Unit
            override fun onProviderDisabled(provider: String) { position = null }
            @Deprecated("Legacy callback")
            override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit
        }
        if (allowed && resumed) {
            runCatching {
                val providers = manager.getProviders(true).filter {
                    it == LocationManager.GPS_PROVIDER || it == LocationManager.NETWORK_PROVIDER
                }
                position = providers.mapNotNull { manager.getLastKnownLocation(it) }
                    .filter { System.currentTimeMillis() - it.time < 5 * 60_000L }
                    .maxByOrNull { it.time } ?: position
                providers.forEach { manager.requestLocationUpdates(it, 30_000L, 100f, listener, Looper.getMainLooper()) }
            }.onFailure { issue = it.localizedMessage }
        }
        onDispose { runCatching { manager.removeUpdates(listener) } }
    }

    val nearest = position?.let { here ->
        masjids.mapNotNull { record ->
            coordinates(record)?.let { (lat, lon) -> record to distanceMeters(here.latitude, here.longitude, lat, lon) }
        }.minByOrNull { it.second }
    }
    val distanceText = nearest?.second?.let { distance ->
        if (distance < 1000) "${distance.toInt()}m" else String.format(Locale.US, "%.1fkm", distance / 1000)
    }
    val nearbyName = nearest?.first?.localizedFirst(if (gu) "gu" else "en", "name", "masjidName")
    val upcomingPrayerText = nearest?.first?.let { nextPrayer(it, clock) }
        ?.let { prayerLabel(it.first, gu) + " " + it.second }
    NearbyMasjidUi(
        gu = gu,
        allowed = allowed,
        loading = loading,
        issue = issue != null,
        name = nearbyName,
        distanceText = distanceText,
        prayerText = upcomingPrayerText,
        onClick = {
            if (!allowed) permissionLauncher.launch(arrayOf(
                Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION))
            else onDirectory()
        }
    )
}
```

## `app/src/main/java/com/kutchmuslim/enterprise/features/home/NearbyMasjidUi.kt`

```kotlin
package com.kutchmuslim.enterprise.features.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.dp

/** Strictly visual component; Location, Firebase, lifecycle and prayer calculation live outside. */
@Composable
internal fun NearbyMasjidUi(
    gu: Boolean,
    allowed: Boolean,
    loading: Boolean,
    issue: Boolean,
    name: String?,
    distanceText: String?,
    prayerText: String?,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier.clickable(onClick = onClick),
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Text(
            localized(gu, "Nearby Masjid", "નજીકની મસ્જિદ") + (distanceText?.let { " $it" } ?: ""),
            color = Color(0xFF4C5362), fontSize = 12.sp, lineHeight = 15.sp,
            maxLines = 2, textAlign = TextAlign.End
        )
        when {
            !allowed -> Text(localized(gu, "Enable location", "સ્થાન ચાલુ કરો"),
                color = HomeBlue, fontSize = 13.sp, fontWeight = FontWeight.Bold,
                textAlign = TextAlign.End)
            loading -> Text(localized(gu, "Loading…", "લોડ થઈ રહ્યું છે…"),
                color = HomeMuted, fontSize = 12.sp, textAlign = TextAlign.End)
            name != null -> {
                Text(name.ifBlank { localized(gu, "Masjid", "મસ્જિદ") },
                    color = HomeBlue, fontSize = 16.sp, lineHeight = 19.sp,
                    fontWeight = FontWeight.Bold, maxLines = 2,
                    overflow = TextOverflow.Ellipsis, textAlign = TextAlign.End)
                if (prayerText != null) {
                    Text(prayerText,
                        color = HomeInk, fontSize = 13.sp, textAlign = TextAlign.End)
                } else {
                    Text(localized(gu, "Jamat time unavailable", "જમાતનો સમય ઉપલબ્ધ નથી"),
                        color = HomeMuted, fontSize = 11.sp, textAlign = TextAlign.End)
                }
            }
            else -> Text(
                if (issue) localized(gu, "Masjid unavailable", "મસ્જિદ ઉપલબ્ધ નથી")
                else localized(gu, "No nearby Masjid", "નજીકની મસ્જિદ નથી"),
                color = HomeMuted, fontSize = 12.sp, textAlign = TextAlign.End
            )
        }
    }
}
```

## `app/src/main/java/com/kutchmuslim/enterprise/features/members/KmcLeadershipScreen.kt`

```kotlin
package com.kutchmuslim.enterprise.features.members

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.google.firebase.functions.FirebaseFunctions
import com.kutchmuslim.enterprise.features.registration.RegistrationCatalog
import com.kutchmuslim.enterprise.features.shared.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

/**
 * Step 10: privacy-reviewed, paginated server directory. No direct access to
 * legacy samaj_members or private users documents and no 3000-record download.
 * A server-curated public leadership collection must be populated in staging.
 */
@Composable
fun KmcLeadershipScreen(onBack: () -> Unit, onHome: () -> Unit) {
    val gu = isGujarati()
    val functions = remember { FirebaseFunctions.getInstance("asia-south1") }
    val scope = rememberCoroutineScope()
    val rows = remember { mutableStateListOf<PublicRecord>() }
    val knownSamaj = remember { mutableStateListOf<String>() }
    var search by remember { mutableStateOf("") }
    var samaj by remember { mutableStateOf("") }
    var taluka by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var cursor by remember { mutableStateOf<String?>(null) }
    var more by remember { mutableStateOf(true) }
    var generation by remember { mutableIntStateOf(0) }
    var reload by remember { mutableIntStateOf(0) }

    suspend fun loadPage(reset: Boolean) {
        if (loading && !reset) return
        if (reset) {
            generation++
            rows.clear()
            cursor = null
            more = true
            error = null
        }
        if (!more) return
        val thisGeneration = generation
        val previous = cursor
        loading = true
        try {
            val arguments = mutableMapOf<String, Any>("limit" to 20)
            if (samaj.isNotBlank()) arguments["samaj"] = samaj
            if (taluka.isNotBlank()) arguments["taluka"] = taluka
            if (!previous.isNullOrEmpty()) arguments["cursor"] = previous
            val response = functions.getHttpsCallable("listCommunityLeadershipV2")
                .call(arguments).await()
            if (thisGeneration != generation) return
            val payload = response.data as? Map<*, *>
                ?: throw IllegalStateException("Invalid leadership directory response")
            val records = payload["members"] as? List<*>
                ?: throw IllegalStateException("Missing directory records")
            val knownIds = rows.map { it.id }.toMutableSet()
            records.forEach { raw ->
                val values = raw as? Map<*, *> ?: return@forEach
                val fields = values.entries.mapNotNull { entry ->
                    (entry.key as? String)?.let { it to entry.value }
                }.toMap()
                val id = fields["id"] as? String ?: return@forEach
                if (knownIds.add(id)) {
                    val row = PublicRecord(id, fields)
                    rows.add(row)
                    val name = row.text("samaj")
                    if (name.isNotBlank() && name !in knownSamaj) knownSamaj.add(name)
                }
            }
            val next = payload["cursor"] as? String
            more = !next.isNullOrBlank() && next != previous
            cursor = next
            error = null
        } catch (_: Exception) {
            if (thisGeneration == generation) {
                error = bilingual(
                    gu,
                    "Leadership directory is unavailable. Try again.",
                    "નેતૃત્વની યાદી ઉપલબ્ધ નથી. ફરી પ્રયાસ કરો."
                )
            }
        } finally {
            if (thisGeneration == generation) loading = false
        }
    }

    LaunchedEffect(reload, samaj, taluka) { loadPage(reset = true) }

    val visible = rows.filter { person ->
        person.matchesAnyLanguage(search, "name", "role", "samaj", "taluka", "cityVillage")
    }
    val language = if (gu) "gu" else "en"

    LeadershipPageUi(
        search = search,
        onSearchChanged = { search = it },
        samaj = samaj,
        onSamajChanged = { samaj = it },
        taluka = taluka,
        onTalukaChanged = { taluka = it },
        availableSamaj = knownSamaj,
        loadedCount = rows.size,
        members = visible.map { person ->
            LeadershipMember(
                id = person.id,
                name = person.localizedText("name", language),
                role = person.localizedText("role", language),
                memberId = person.text("memberId"),
                phone = person.text("phone"),
                samaj = person.localizedText("samaj", language),
                taluka = person.localizedText("taluka", language),
                cityVillage = person.localizedText("cityVillage", language)
            )
        },
        loading = loading,
        more = more,
        error = error,
        onRetry = { reload++ },
        onLoadMore = { scope.launch { loadPage(reset = false) } },
        onBack = onBack,
        onHome = onHome
    )
}
```

## `app/src/main/java/com/kutchmuslim/enterprise/features/publish/PublicationReviewUi.kt`

```kotlin
package com.kutchmuslim.enterprise.features.publish

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.kutchmuslim.enterprise.features.shared.*
import com.kutchmuslim.enterprise.core.common.bilingual.BilingualText

/** Moderation display only; backend permission, revisions and decisions are screen-owned. */
@Composable
internal fun PublicationReviewUi(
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
    MemberScreen("Publication Review", "પ્રકાશનની સમીક્ષા", onBack, onHome) {
        Tabs(listOf(bilingual(gu, "Death", "અવસાન"), bilingual(gu, "Jobs", "નોકરી"),
            bilingual(gu, "Events", "કાર્યક્રમો")), tab, onTab)
        if (notice.isNotBlank()) Text(notice, modifier = Modifier.padding(12.dp))
        PublicList(rows, loading, more, error, onRefresh, onMore) { row ->
            Panel {
                Heading(row.localizedFirst(if (gu) "gu" else "en", "title", "nameOfDeceased"))
                Detail(bilingual(gu, "Taluka", "તાલુકો"), row.text("taluka"))
                Detail(bilingual(gu, "Location", "સ્થળ"), row.first("cityVillage", "location"))
                Detail(bilingual(gu, "Date", "તારીખ"), row.text("date"))
                Text(row.localizedText("description", if (gu) "gu" else "en"))
                // Reviewers can inspect the other-language suggestion before approval.
                val translated = BilingualText.fromDocument(row.fields, "description")
                if (translated.counterpart.isNotBlank()) {
                    Detail(bilingual(gu, "Other-language version (review wording)",
                        "બીજી ભાષાનું લખાણ (ચકાસો)"), translated.counterpart)
                }
                if (row.text("kind") == "death") {
                    Detail(bilingual(gu, "Member ID for identity verification", "ઓળખ ચકાસણી માટે સભ્ય ID"),
                        row.text("aadhaar"))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(enabled = !busy, onClick = { onDecision(row, "approve") }) {
                        Text(bilingual(gu, "Approve", "મંજૂર"))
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
internal fun PublicationReviewDecisionUi(
    gu: Boolean,
    row: PublicRecord,
    action: String,
    identityConfirmed: Boolean,
    rejectionReason: String,
    busy: Boolean,
    onIdentityConfirmed: (Boolean) -> Unit,
    onRejectionReason: (String) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val isDeath = row.text("kind") == "death" && action == "approve"
    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = {
            Text(bilingual(gu, if (action == "approve") "Approve publication?" else "Reject publication?",
                if (action == "approve") "પ્રકાશન મંજૂર કરવું?" else "પ્રકાશન નામંજૂર કરવું?"))
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(row.localizedFirst(if (gu) "gu" else "en", "title", "nameOfDeceased"))
                if (isDeath) {
                    Text(bilingual(gu,
                        "Verify the registered member's identity and death evidence outside this app before approving.",
                        "મંજૂરી પહેલાં સભ્યની ઓળખ અને મૃત્યુનો પુરાવો સ્વતંત્ર રીતે ચકાસો."))
                    Row {
                        Checkbox(checked = identityConfirmed, enabled = !busy,
                            onCheckedChange = onIdentityConfirmed)
                        Text(bilingual(gu, "I verified the identity and evidence", "મેં ઓળખ અને પુરાવો ચકાસ્યા છે"))
                    }
                }
                if (action == "reject") {
                    listOf("INCOMPLETE", "UNVERIFIED", "DUPLICATE", "INAPPROPRIATE", "EXPIRED")
                        .forEach { reason ->
                            Row {
                                RadioButton(selected = rejectionReason == reason,
                                    enabled = !busy, onClick = { onRejectionReason(reason) })
                                Text(when (reason) {
                                    "INCOMPLETE" -> bilingual(gu, "Incomplete information", "અધૂરી માહિતી")
                                    "UNVERIFIED" -> bilingual(gu, "Unable to verify", "ચકાસણી થઈ નથી")
                                    "DUPLICATE" -> bilingual(gu, "Duplicate publication", "ડુપ્લિકેટ નોંધ")
                                    "INAPPROPRIATE" -> bilingual(gu, "Inappropriate content", "અયોગ્ય સામગ્રી")
                                    else -> bilingual(gu, "Event expired", "કાર્યક્રમની તારીખ વીતી ગઈ")
                                })
                            }
                        }
                }
            }
        },
        confirmButton = {
            TextButton(enabled = !busy && (!isDeath || identityConfirmed), onClick = onConfirm) {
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
```

## `app/src/main/java/com/kutchmuslim/enterprise/features/religious/KmcReligiousScreen.kt`

```kotlin
package com.kutchmuslim.enterprise.features.religious

import android.app.TimePickerDialog
import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.kutchmuslim.enterprise.features.shared.*
import java.util.Locale

/** Coordinates directory loading, Android navigation and editing; UI lives in ReligiousUi.kt. */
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
    var reload by remember { mutableIntStateOf(0) }
    var selected by remember { mutableStateOf<PublicRecord?>(null) }
    var editing by remember { mutableStateOf<PublicRecord?>(null) }
    var editorOpen by remember { mutableStateOf(false) }

    // Trust remains a clearly unavailable, independent category until its verified backend exists.
    val collection: String? = when (tab) { 0 -> "masjids"; 1 -> "madresas"; else -> null }
    DisposableEffect(collection, reload) {
        if (collection == null) {
            rows = emptyList(); error = null; loading = false
            onDispose { }
        } else {
            var active = true
            loading = true
            ReligiousData.load(collection, reload > 0) { data, problem ->
                if (active) { rows = data.orEmpty(); error = problem; loading = false }
            }
            onDispose { active = false }
        }
    }
    val shown = rows.filter {
        (taluka.isBlank() || it.text("taluka") == taluka) &&
            (village.isBlank() || it.text("cityVillage") == village) &&
            it.matchesAnyLanguage(search, "name", "area")
    }
    ReligiousDirectoryUi(gu, tab, taluka, village, search, rows, shown, loading, error,
        onTabChange = {
            tab = it; selected = null; editorOpen = false
        },
        onTalukaChange = { taluka = it; village = "" },
        onVillageChange = { village = it },
        onSearchChange = { search = it },
        onRefresh = { reload++ },
        onDetails = { selected = it },
        onAdd = { editing = null; editorOpen = true },
        onBack = onBack,
        onHome = onHome)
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
            ReligiousData.invalidate(collection)
            editorOpen = false
            reload++
        }
    }
}

/** Preserves the existing field validation and Firestore save contract. */
@Composable
private fun InstitutionEditor(
    uid: String, collection: String, existing: PublicRecord?, gu: Boolean,
    close: () -> Unit, saved: () -> Unit
) {
    val context = LocalContext.current
    val fields = institutionCommonFields + if (collection == "masjids")
        institutionMasjidFields else institutionMadresaFields
    val values = remember(existing?.id, collection) {
        mutableStateMapOf<String, String>().apply {
            (listOf("name", "taluka", "cityVillage") + fields.map { it.key } +
                institutionPrayers.flatMap { listOf("${it}Azan", "${it}Jamat") }).forEach {
                put(it, existing?.text(it).orEmpty())
            }
        }
    }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    fun value(key: String) = values[key].orEmpty()

    fun save() {
        if (busy) return
        if (FirebaseAuth.getInstance().currentUser?.uid != uid) {
            error = bilingual(gu, "Sign in again", "ફરી લૉગિન કરો")
            return
        }
        if (listOf("name", "taluka", "cityVillage").any { value(it).isBlank() }) {
            error = bilingual(gu, "Name, Taluka and Village are required", "નામ, તાલુકો અને ગામ જરૂરી છે")
            return
        }
        val lat = value("latitude")
        val lon = value("longitude")
        if ((lat.isNotBlank() || lon.isNotBlank()) &&
            coordinates(PublicRecord("", mapOf("latitude" to lat, "longitude" to lon))) == null) {
            error = bilingual(gu, "Enter valid latitude and longitude", "સાચા અક્ષાંશ અને રેખાંશ દાખલ કરો")
            return
        }
        if (value("contactNo").isNotBlank() && !MigrationRules.validPhone(value("contactNo"))) {
            error = bilingual(gu, "Enter a 10-digit contact number", "૧૦ અંકનો સંપર્ક નંબર દાખલ કરો")
            return
        }
        val data = mutableMapOf<String, Any?>()
        values.filter { (key, v) -> existing == null || v != existing.text(key) }.forEach { (key, v) ->
            data[key] = when (key) {
                "latitude", "longitude" -> v.toDoubleOrNull()
                "capacity", "totalStudents" -> v.toIntOrNull()
                else -> v.trim()
            }
        }
        busy = true
        error = ""
        val ref = FirebaseFirestore.getInstance().collection(collection)
        val task = if (existing == null) ref.document().set(data)
            else ref.document(existing.id).update(data)
        task.addOnSuccessListener { busy = false; saved() }
            .addOnFailureListener { busy = false; error = it.localizedMessage ?: "Unable to save" }
    }
    InstitutionEditorUi(collection, existing, gu, values, busy, error,
        onValueChange = { key, v ->
            values[key] = v
            if (key == "taluka") values["cityVillage"] = ""
        },
        onTime = { field ->
            val minute = prayerMinute(value(field)) ?: 360
            TimePickerDialog(context, { _, hour, min ->
                values[field] = String.format(Locale.US, "%02d:%02d %s",
                    if (hour % 12 == 0) 12 else hour % 12, min, if (hour < 12) "AM" else "PM")
            }, minute / 60, minute % 60, false).show()
        },
        onSave = ::save,
        onClose = close)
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
    onTabChange: (Int) -> Unit,
    onTalukaChange: (String) -> Unit,
    onVillageChange: (String) -> Unit,
    onSearchChange: (String) -> Unit,
    onRefresh: () -> Unit,
    onDetails: (PublicRecord) -> Unit,
    onAdd: () -> Unit,
    onBack: () -> Unit,
    onHome: () -> Unit
) {
    MemberScreen("Masjid / Madresa / Trust", "મસ્જિદ / મદ્રેસા / ટ્રસ્ટ", onBack, onHome,
        actions = {
            if (tab != 2) TextButton(onClick = onAdd) { Text("＋", color = KmcWhite) }
        }) {
        Tabs(listOf(bilingual(gu, "Masjid", "મસ્જિદ"), bilingual(gu, "Madresa", "મદ્રેસા"),
            bilingual(gu, "Trust", "ટ્રસ્ટ")), tab, onTabChange)
        if (tab == 2) {
            TrustDirectoryUnavailableUi(gu)
        } else {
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
                EntryField(bilingual(gu, "Search name / area", "નામ / વિસ્તાર શોધો"),
                    search, onSearchChange, 80)
                Text(bilingual(gu, "Institutions: ${shown.size} / ${rows.size}",
                    "સંસ્થાઓ: ${shown.size} / ${rows.size}"), color = KmcMuted)
            }
            PublicList(shown, loading, false, error, onRefresh, {}) { record ->
                Panel {
                    Heading(record.localizedText("name", if (gu) "gu" else "en"))
                    Detail(bilingual(gu, "Location", "સ્થળ"),
                        listOf(record.localizedText("taluka", if (gu) "gu" else "en"),
                            record.localizedText("cityVillage", if (gu) "gu" else "en"),
                            record.localizedText("area", if (gu) "gu" else "en"))
                            .filter(String::isNotBlank).joinToString(" · "))
                    if (tab == 0) nextPrayer(record)?.let {
                        Detail(bilingual(gu, "Next Jamat", "આગામી જમાત"),
                            prayerLabel(it.first, gu) + " · " + it.second)
                    }
                    OutlinedButton(onClick = { onDetails(record) }) {
                        Text(bilingual(gu, "Details & timings", "વિગતો અને સમય"))
                    }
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
                (institutionCommonFields + (if (tab == 0) institutionMasjidFields
                    else institutionMadresaFields)).forEach { field ->
                    Detail(bilingual(gu, field.en, field.gu),
                        if (field.key in setOf("area", "imamName", "mutawalliName", "maulanaName",
                                "courses", "madresaType", "facilities"))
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
            TextButton(onClick = onEdit) { Text(bilingual(gu, "Update details", "વિગતો સુધારો")) }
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
    busy: Boolean,
    error: String,
    onValueChange: (String, String) -> Unit,
    onTime: (String) -> Unit,
    onSave: () -> Unit,
    onClose: () -> Unit
) {
    val fields = institutionCommonFields + if (collection == "masjids")
        institutionMasjidFields else institutionMadresaFields
    fun value(key: String) = values[key].orEmpty()
    AlertDialog(onDismissRequest = { if (!busy) onClose() }, containerColor = KmcWhite,
        title = {
            Heading(bilingual(gu, if (existing == null) "Add institution" else "Update institution",
                if (existing == null) "સંસ્થા ઉમેરો" else "સંસ્થા સુધારો"))
        },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                EntryField(bilingual(gu, "Name", "નામ"), value("name"),
                    { onValueChange("name", it) }, 120)
                SelectEntry(bilingual(gu, "Taluka", "તાલુકો"), value("taluka"),
                    RegistrationCatalog.taluka.map { it.id }) { onValueChange("taluka", it) }
                EntryField(bilingual(gu, "City / Village", "શહેર / ગામ"), value("cityVillage"),
                    { onValueChange("cityVillage", it) }, 120)
                fields.forEach { field ->
                    EntryField(bilingual(gu, field.en, field.gu), value(field.key),
                        { onValueChange(field.key, it) }, max = 250, number = field.numeric)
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
                if (error.isNotBlank()) Text(error, color = KmcMuted)
            }
        },
        confirmButton = {
            Button(enabled = !busy, onClick = onSave) {
                Text(bilingual(gu, if (busy) "Saving…" else "Save",
                    if (busy) "સાચવાઈ રહ્યું છે…" else "સાચવો"))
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

## `app/src/main/java/com/kutchmuslim/enterprise/features/shared/LocalizedPublicFields.kt`

```kotlin
package com.kutchmuslim.enterprise.features.shared

import com.kutchmuslim.enterprise.core.common.bilingual.BilingualText

/**
 * A single display adapter for approved/public and owner-authorized records.
 * Values continue to use their original field keys for querying and editing.
 * Translation metadata is used only when its originalText matches the stored value.
 * Absent, stale or invalid metadata falls back to the exact source text.
 * This helper never translates identifiers, phones, dates, or permission fields.
 */
internal fun PublicRecord.localizedText(key: String, language: String): String =
    if (fields[key] is String) BilingualText.fromDocument(fields, key).display(language)
    else text(key)

/** Uses the first populated *canonical* field, not a possibly missing translation. */
internal fun PublicRecord.localizedFirst(language: String, vararg keys: String): String {
    for (key in keys) {
        if (text(key).isNotBlank()) return localizedText(key, language)
    }
    return ""
}

/** Search both approved language variants without changing server-side filter keys. */
internal fun PublicRecord.matchesAnyLanguage(query: String, vararg keys: String): Boolean {
    val term = query.trim()
    if (term.isBlank()) return true
    return keys.any { key ->
        val value = BilingualText.fromDocument(fields, key)
        sequenceOf(value.originalText, value.nameEn, value.nameGu)
            .any { it.contains(term, ignoreCase = true) }
    }
}
```

## `tools/check_release_readiness.js`

```javascript
#!/usr/bin/env node
"use strict";

/**
 * KMC pre-release gate. This is a conservative source check, NOT a security
 * certification. Run at the project root: node tools/check_release_readiness.js
 * It never connects to Firebase or edits production data.
 */
const fs = require("node:fs");
const path = require("node:path");
const root = path.resolve(__dirname, "..");
function read(relativePath) {
  const target = path.join(root, relativePath);
  return fs.existsSync(target) ? fs.readFileSync(target, "utf8") : null;
}
function flag(id, title, blocked, details) {
  return { id, title, blocked, details };
}
const registration = read("core/authentication/src/main/java/com/kutchmuslim/enterprise/core/authentication/RegistrationRepository.kt");
const recovery = read("functions/index.js");
const callables = ["functions/index.js", "functions/community_statistics.js", "functions/specialized_contact.js", "functions/specialized_directory.js"];
const appBuild = read("app/build.gradle.kts");
const backupManifest = read("app/src/main/AndroidManifest.xml");
const dataRules = read("app/src/main/res/xml/data_extraction_rules.xml");
const legacyRules = read("app/src/main/res/xml/backup_rules.xml");
const home = read("app/src/main/java/com/kutchmuslim/enterprise/features/home/HomeRepository.kt");
const firebaseRc = read(".firebaserc");

// Release must not be certified while UI/data bilingual coverage is incomplete.
// This ledger is source-level only; runtime tests are a separate mandatory gate.
let pendingScreens = ["Missing UI bilingual coverage ledger"];
try {
  const ledger = JSON.parse(read("tools/ui_bilingual_coverage.json") || "null");
  pendingScreens = ledger.screens.filter(row => row.scope === "required" &&
    (row.uiSeparated !== true || row.bilingualView !== true ||
      ![true, "not-applicable"].includes(row.bilingualEntry)))
    .map(row => row.id);
} catch (_) {
  pendingScreens = ["Invalid UI bilingual coverage ledger"];
}

const findings = [
  flag("AUTH-001", "Census registration must not create a Firebase Auth account", registration === null ||
    /createUserWithEmailAndPassword\s*\(/.test(registration) ||
    !/CensusIntakeClient\(\)\.submit\(data\)/.test(registration),
    "Basic census collection must remain separate from activating login credentials. The registered mobile number becomes the initial password only after verified first-login OTP."),
  flag("AUTH-003", "First-login OTP identity activation lacks end-to-end evidence", true,
    "Basic census registration intentionally requires no OTP. Before release, verify first-login SMS OTP, atomic Member ID ownership, same UID activation and subsequent Member ID/password login on an isolated staging backend and real device."),
  flag("AUTH-002", "Password recovery is disabled", recovery === null ||
    /ENABLE_PASSWORD_UPDATES\s*=\s*false/.test(recovery),
    "Do not flip the lock until OTP ownership and the complete recovery workflow pass staging tests."),
  flag("SEC-001", "App Check disabled in server callables", callables.some(file => {
    const content = read(file);
    return content === null || /enforceAppCheck\s*:\s*false/.test(content);
  }), "Register Android debug and Play Integrity providers, test, then enforce App Check in callables."),
  flag("SEC-002", "Staging security rules are not a verified production ruleset", true,
    "The staging rules live under security/staging/. Reconcile with the actual deployed rules, then pass real Firestore/Storage Emulator permission tests before a controlled production deployment."),
  flag("SEC-003", "Member data backups/transfer not explicitly excluded", backupManifest === null ||
    !/android:allowBackup="false"/.test(backupManifest) ||
    !dataRules?.includes('<exclude domain="root" path="."') ||
    !legacyRules?.includes('<exclude domain="root" path="."'),
    "Explicitly exclude caches, member data and private session data from cloud/device backups."),
  flag("DEPLOY-001", "Staging Firebase project not configured", firebaseRc === null ||
    !/"staging"\s*:/.test(firebaseRc),
    "Create a separate Firebase staging project and record its alias; never deploy a trial to live."),
  flag("BUILD-001", "Release code optimization disabled", appBuild === null ||
    /release\s*\{[\s\S]*?optimization\s*\{\s*enable\s*=\s*false/.test(appBuild),
    "Configure R8/keep rules and verify a minified release on devices."),
  flag("UI-001", "Every required screen must have separate UI and complete bilingual data handling",
    pendingScreens.length > 0,
    `Incomplete screen groups: ${pendingScreens.join(", ")}. This ledger cannot replace Android/device tests.`),
  flag("HOME-001", "Home statistics uses legacy fallback", home === null ||
    /getHttpsCallable\("getCommunityStatistics"\)/.test(home),
    "Only use the verified native aggregate contract, with safe unavailable state."),
];

console.log("KMC 2.0 — Release readiness source gate\n");
for (const result of findings) {
  console.log(`${result.blocked ? "BLOCKED" : "SOURCE OK"}  ${result.id}  ${result.title}`);
  if (result.blocked) console.log(`         ${result.details}`);
}
const blocked = findings.filter(f => f.blocked);
console.log(`\n${blocked.length} source or verification release blocker(s); ${findings.length - blocked.length} checks passed.`);
console.log("Not covered: actual Firebase deployment, permission tests, full Android build, security audit or real-device QA.");
if (blocked.length) process.exitCode = 1;
```

## `tools/check_ui_bilingual_coverage.py`

```python
#!/usr/bin/env python3
"""A status ledger for every feature screen; release mode fails until coverage is complete.

Running the source checker does NOT prove the claims in the ledger were device tested.
This deliberately remains a manual engineering accountability and acceptance gate.
"""
import json
import sys
from pathlib import Path
root = Path(__file__).resolve().parents[1]
manifest = json.loads((root / 'tools/ui_bilingual_coverage.json').read_text())
rows = manifest['screens']
required = [row for row in rows if row['scope'] == 'required']
unmet = [row for row in required if row['uiSeparated'] is not True or
         row['bilingualView'] is not True or
         row['bilingualEntry'] not in (True, 'not-applicable')]
print(f"Tracked: {len(rows)}; required: {len(required)}; unfinished: {len(unmet)}")
for row in required:
    complete = row not in unmet
    print(f"{'SOURCE OK' if complete else 'PENDING':9} {row['id']:15} {row['remaining']}")
if '--release' in sys.argv and unmet:
    print('RELEASE BLOCKED: incomplete bilingual UI/data separation coverage')
    raise SystemExit(1)
```

## `tools/kotlin/Step34BilingualDisplayChecks.kt`

```kotlin
package com.kutchmuslim.enterprise.features.shared

import com.kutchmuslim.enterprise.core.common.bilingual.BilingualText
import com.kutchmuslim.enterprise.features.home.HomeUpdate
import com.kutchmuslim.enterprise.features.home.localizedHomeUpdateType

private var checks = 0
private fun checkCase(title: String, passed: Boolean) {
    check(passed) { "FAILED: $title" }
    checks++
    println("PASS: $title")
}

private fun pair(raw: String, en: String, gu: String): Map<String, String> = mapOf(
    "originalText" to raw,
    "nameEn" to en,
    "nameGu" to gu,
    "sourceLanguage" to BilingualText.detectLanguage(raw),
    "counterpartStatus" to "manual"
)

fun main() {
    val title = pair("Job Vacancy", "Job Vacancy", "નોકરીની જગ્યા")
    val record = PublicRecord("job1", mapOf(
        "title" to "Job Vacancy",
        "description" to "Opening",
        "memberId" to "12345678",
        "phone" to "9876543210",
        "bilingualFields" to mapOf("title" to title)
    ))
    checkCase("English from stored pair", record.localizedText("title", "en") == "Job Vacancy")
    checkCase("Gujarati from stored pair", record.localizedText("title", "gu") == "નોકરીની જગ્યા")
    checkCase("Untranslated field falls back", record.localizedText("description", "gu") == "Opening")
    checkCase("First key prioritizes canonical populated field", record.localizedFirst("gu", "title", "description") == "નોકરીની જગ્યા")
    checkCase("Search English text", record.matchesAnyLanguage("vacancy", "title"))
    checkCase("Search Gujarati text", record.matchesAnyLanguage("નોકરી", "title"))
    checkCase("Search does not match unknown text", !record.matchesAnyLanguage("volunteer", "title"))
    checkCase("Identifiers are unchanged", record.text("memberId") == "12345678")
    checkCase("Phone text remains unchanged", record.text("phone") == "9876543210")
    val stale = PublicRecord("stale", mapOf("title" to "Different Title", "bilingualFields" to mapOf("title" to title)))
    checkCase("Stale translated metadata rejected", stale.localizedText("title", "gu") == "Different Title")
    val numeric = PublicRecord("num", mapOf("totalStudents" to 100))
    checkCase("Numeric fields retained", numeric.localizedText("totalStudents", "gu") == "100")
    val guPair = pair("ભુજ", "Bhuj", "ભુજ")
    val city = PublicRecord("city", mapOf("cityVillage" to "ભુજ", "bilingualFields" to mapOf("cityVillage" to guPair)))
    checkCase("Gujarati-original record shows English", city.localizedText("cityVillage", "en") == "Bhuj")
    val home = HomeUpdate("id", "Old Feed", "job", 0L,
        BilingualText.fromDocument(record.fields, "title"),
        BilingualText.fromInput("Opening"))
    checkCase("Home English feed", home.displayText("en") == "Job Vacancy — Opening")
    checkCase("Home Gujarati feed", home.displayText("gu") == "નોકરીની જગ્યા — Opening")
    checkCase("Home original legacy text preserved", HomeUpdate("old", "Legacy", "news", 0).displayText("gu") == "Legacy")
    checkCase("Home category Gujarati", localizedHomeUpdateType("death", "gu") == "અવસાન")
    checkCase("Home category English", localizedHomeUpdateType("job", "en") == "Job")
    println("TOTAL: $checks Kotlin bilingual display checks passed")
}
```

## `tools/ui_bilingual_coverage.json`

```json
{
  "description": "Source-level screen checklist; presence of a UI file is not proof of runtime function. All required screens must be verified before release.",
  "version": 34,
  "screens": [
    {"id":"login","label":"Login","scope":"required","uiSeparated":true,"bilingualView":true,"bilingualEntry":"not-applicable","remaining":"First-login OTP and ordinary password flow require real-device verification"},
    {"id":"recovery","label":"Password Recovery","scope":"required","uiSeparated":true,"bilingualView":true,"bilingualEntry":"not-applicable","remaining":"Password recovery backend is disabled"},
    {"id":"registration","label":"Registration","scope":"required","uiSeparated":true,"bilingualView":true,"bilingualEntry":"partial","remaining":"Beyond eight name fields, remaining applicable free-text and dependent entry fields need bilingual saving"},
    {"id":"home","label":"Home / Nearby Masjid / Latest Updates","scope":"required","uiSeparated":"partial","bilingualView":true,"bilingualEntry":"not-applicable","remaining":"Main Home Scaffold/controller separation and language/visual device regression tests"},
    {"id":"updates","label":"All Latest Updates","scope":"required","uiSeparated":true,"bilingualView":true,"bilingualEntry":"not-applicable","remaining":"Firebase/staging query verification"},
    {"id":"profile","label":"Main Profile","scope":"required","uiSeparated":"partial","bilingualView":"partial","bilingualEntry":"partial","remaining":"Extract large Profile UI, complete applicable fields and verify server save contract"},
    {"id":"specialized","label":"Specialized Profiles / Directories","scope":"required","uiSeparated":false,"bilingualView":"partial","bilingualEntry":"partial","remaining":"Career/Matrimonial/Medical/Legal/Official form layout extraction and full bilingual record mapping"},
    {"id":"jobs","label":"Jobs / Careers","scope":"required","uiSeparated":true,"bilingualView":true,"bilingualEntry":"partial","remaining":"Job listing view is bilingual; remaining candidate/editor fields and live query verification"},
    {"id":"family","label":"Family Tree","scope":"required","uiSeparated":true,"bilingualView":true,"bilingualEntry":"partial","remaining":"Relative add/edit bilingual inputs and runtime graph verification"},
    {"id":"help","label":"Emergency / Assistance","scope":"required","uiSeparated":true,"bilingualView":true,"bilingualEntry":"partial","remaining":"Ambulance request free-text bilingual persistence and verification"},
    {"id":"feedback","label":"Feedback","scope":"required","uiSeparated":true,"bilingualView":"partial","bilingualEntry":false,"remaining":"Ticket message bilingual conversion, backend metadata, history display"},
    {"id":"members","label":"Members / Leadership","scope":"required","uiSeparated":true,"bilingualView":true,"bilingualEntry":"not-applicable","remaining":"Leadership publication/update admin form verification"},
    {"id":"polls","label":"Polls","scope":"required","uiSeparated":true,"bilingualView":"partial","bilingualEntry":false,"remaining":"Poll questions/options bilingual write, approval and display"},
    {"id":"publish","label":"Publish / Review","scope":"required","uiSeparated":true,"bilingualView":true,"bilingualEntry":"partial","remaining":"Certain form location fields and approval/device tests"},
    {"id":"religious","label":"Masjid / Madresa / Trust","scope":"required","uiSeparated":true,"bilingualView":"partial","bilingualEntry":false,"remaining":"Institution add/edit bilingual metadata; missing Trust backend and directory"},
    {"id":"admin","label":"Admin Desk and Management","scope":"required","uiSeparated":false,"bilingualView":false,"bilingualEntry":false,"remaining":"Complete authorized native administrator screens and workflows"},
    {"id":"safety","label":"Consent Safety / Tracking","scope":"required","uiSeparated":false,"bilingualView":false,"bilingualEntry":false,"remaining":"Secure consent-based tracking and SOS not yet implemented"},
    {"id":"settings","label":"Settings / Notifications","scope":"required","uiSeparated":false,"bilingualView":"partial","bilingualEntry":false,"remaining":"Implement independent UI, state, repositories and bilingual form behavior"},
    {"id":"loan","label":"Loan","scope":"deferred","uiSeparated":false,"bilingualView":false,"bilingualEntry":false,"remaining":"Deferred by product decision"},
    {"id":"donations","label":"Donations","scope":"deferred","uiSeparated":false,"bilingualView":false,"bilingualEntry":false,"remaining":"Deferred by product decision"}
  ]
}
```

## `tools/verify_step34_bilingual_ui.py`

```python
#!/usr/bin/env python3
"""Offline UI/presentation contract checks. This is NOT an Android compile test."""
from pathlib import Path
import re

ROOT = Path(__file__).resolve().parents[1]
SRC = ROOT / "app/src/main/java/com/kutchmuslim/enterprise/features"
checks = []
def check(label, passed):
    checks.append((label, passed))
    print(("PASS" if passed else "FAIL") + ": " + label)
def read(path): return (SRC / path).read_text(encoding="utf8")

separated = {
    "home/NearbyMasjid.kt": ("home/NearbyMasjidUi.kt", "NearbyMasjidUi("),
    "content/KmcUpdatesScreen.kt": ("content/UpdatesUi.kt", "UpdatesPageUi("),
    "members/KmcLeadershipScreen.kt": ("members/LeadershipUi.kt", "LeadershipPageUi("),
    "help/KmcHelpScreen.kt": ("help/HelpUi.kt", "HelpPageUi("),
    "religious/KmcReligiousScreen.kt": ("religious/ReligiousUi.kt", "ReligiousDirectoryUi("),
    "publish/KmcPublicationReviewScreen.kt": ("publish/PublicationReviewUi.kt", "PublicationReviewUi("),
}
for controller, (ui, call) in separated.items():
    check(controller + " calls separate UI", call in read(controller) and call in read(ui))
    ui_src = read(ui)
    check(ui + " has no Firebase/Location services", not re.search(
        r"import com\.google\.firebase|FirebaseFirestore|FirebaseFunctions|LocationManager|requestLocationUpdates|\.getHttpsCallable\(", ui_src))
for file in ["home/HomeComponents.kt", "home/KmcHomeScreen.kt", "home/NearbyMasjid.kt"]:
    check(file + " bilingual announcements or place", "displayText(" in read(file) or "localizedFirst(" in read(file))
for file in ["content/KmcUpdatesScreen.kt", "members/KmcLeadershipScreen.kt", "help/HelpRepository.kt", "religious/ReligiousUi.kt", "publish/PublicationReviewUi.kt"]:
    check(file + " reads bilingual public data", "localizedText(" in read(file) or "localizedFirst(" in read(file))
check("search matches both languages", "matchesAnyLanguage(" in read("religious/KmcReligiousScreen.kt") and "matchesAnyLanguage(" in read("members/KmcLeadershipScreen.kt"))
check("common adapter validates originals", "BilingualText.fromDocument" in read("shared/LocalizedPublicFields.kt"))
check("Home keeps older news", "if (title.originalText.isBlank()) return text" in read("home/HomeModels.kt"))
failed = [label for label, ok in checks if not ok]
print(f"TOTAL: {len(checks) - len(failed)}/{len(checks)} checks passed")
if failed: raise SystemExit(1)
```

## `tools/verify_step34_kotlin.py`

```python
#!/usr/bin/env python3
"""Compile and execute the pure Kotlin bilingual view-model checks.

Runs with a tiny test-only PublicRecord stub, never included in the Android app.
Requirements: JDK and kotlinc available in PATH. Does not compile Android.
"""
from pathlib import Path
import subprocess
import tempfile
import sys
ROOT = Path(__file__).resolve().parents[1]
SOURCE = ROOT / 'app/src/main/java/com/kutchmuslim/enterprise/features'
with tempfile.TemporaryDirectory(prefix='kmc_step34_') as tmp:
    stub = Path(tmp) / 'PublicRecordStub.kt'
    stub.write_text('''package com.kutchmuslim.enterprise.features.shared
internal data class PublicRecord(val id: String, val fields: Map<String, Any?>) {
    fun text(key: String) = fields[key]?.toString().orEmpty()
}
''')
    jar = Path(tmp) / 'checks.jar'
    files = [
        ROOT / 'core/common/src/main/java/com/kutchmuslim/enterprise/core/common/bilingual/BilingualText.kt',
        SOURCE / 'shared/LocalizedPublicFields.kt',
        SOURCE / 'home/HomeModels.kt',
        ROOT / 'tools/kotlin/Step34BilingualDisplayChecks.kt',
        stub,
    ]
    try:
        subprocess.run(['kotlinc', *(str(f) for f in files), '-include-runtime', '-d', str(jar)], check=True)
        subprocess.run(['java', '-jar', str(jar)], check=True)
    except FileNotFoundError as ex:
        sys.exit(f'Missing developer tool: {ex.filename}')
```
