# KMC Step 38 — All changed/new text files (full replacement content)

Baseline: Step 37 complete native source. This is source implementation, not proof of an Android runtime build.
Exact relative paths are headings. Create or replace each entire file in your existing project.
No production Firebase deployment or live data/rules changes were made.

---

## `KMC_CONTINUATION_HANDOFF_STEP38.md`

```markdown
# Kutch Muslim Community 2.0 — Continuation Handoff, Steps 1–38

**As of 13 November 2026. Current provided-source snapshot is Step 38.**

## Baseline and standing constraints

The exact starting point was `KMC_Step37_COMPLETE_NATIVE_SOURCE_20261113.zip` from this conversation. This ZIP contains the complete native Android Kotlin + Compose implementation, backend functions, staging rules and historic reports. The original Flutter app is a visual/feature **reference**, not a reliable working implementation. Do not overwrite approved Home/Login/Registration/Profile styling. Home not changed by Step 38. All non-Home pages use Back arrow, centered localized title, Home icon. English and Gujarati across the app; no conversion of IDs, mobile numbers, OTP or time. Keep state and Firebase operations separate from visual `*Ui.kt` files. Never modify or deploy live Firebase rules/data/functions without explicit permission.

## Requirements still in force

- Basic community census registration does **not** create a Firebase Auth account. First activation/login uses one SMS OTP for registered mobile ownership; subsequent Member ID + password login does not require repeated OTP. Default password is registered mobile but server activation must guard against abuse. Founder Member ID `10527658` is permanent Master Admin with server-enforced protection.
- Home feature order: Job; Matrimony; Emergency (Blood/Ambulance); Assistance (Doctors/Lawyers/Legal); Family Tree; Publish (Death/Job/Event); Masjid/Madresa/Trust; Members; Loan; Donations. Loan/Donations deferred. Preserve blue theme, statistics bars and nearby Masjid/updates design.
- Target budget and flagship Android devices, offline-first cached reads, fast/controlled realtime refresh and secure scalable backend. Do not claim performance/100M scale without load tests and capacity architecture review.
- Return complete changed source with relative paths, avoid expensive full scans, and provide a full source ZIP/continuation package near chat context exhaustion.

## Historical work

Steps 1–37 include census-first OTP activation and privacy rules, specialized profiles, directories/polls/publication/review workflows, bilingual inputs, UI separation and institution reviewer queue (details in historic files). Read `KMC_CONTINUATION_HANDOFF_STEP37.md` and `STEP37_INSTITUTION_REVIEW_STATUS.md` for earlier history. Historic source-level completion claims are **not** runtime or release evidence.

## Step 38 changes

New member owner-only submission history (`listMyInstitutionChangesV2`), bilingual Compose history/status UI, strict UID-scoped pagination and new staging index. Private contact controls (`getMyInstitutionContactConsentV2`, `setMyInstitutionContactConsentV2`) check authenticated owner UID and active verified account. Only an institution phone exactly matching the account's Firebase-verified mobile may be opted in; revocation and revision guards prevent unauthorized or stale updates. Institution email is now fully omitted from public projections. All new UI, state and network classes are separate. Older reviewer route remains.

Changed files and validation evidence are in `STEP38_CHANGE_MANIFEST.json`, `STEP38_INSTITUTION_HISTORY_STATUS.md`, `verification/step38/`. The full changed file contents are in `KMC_Step38_ALL_CHANGED_FILES_COPY_PASTE_20261113.md` outside the ZIP as well.

## Verified locally

- Backend Node suite **323 passed**; offline security **30 passed**; Step 37/38 UI contracts **15 passed**; Step 36 check **15 passed**; selected other static checks **20 passed**; callable declaration coverage **32/32**. JavaScript syntax check passed.
- **Full Android compilation not reached**: Gradle distribution download blocked by `UnknownHostException: services.gradle.org`. Firebase Emulator/staging integration, real-phone SMS and UI, signed AAB, Play Console policies, privacy review, release performance, load/scalability, operational monitoring remain unverified.
- Source-level coverage ledger: **13 of 18** required screens still have pending scope items. **NOT PRODUCTION READY**.
- No live Firebase data/rules/indexes/functions were deployed or edited. Institution staging gate still excludes `kutchmuslimcommunity-12f45`.

## Next step (Step 39 / release gates)

1. PRIORITY: obtain actual Windows Android build results (JDK 21 + Gradle 9.6 + Android SDK) and fix compile errors with full changed Kotlin files.
2. Isolated Firebase staging with controlled dummy accounts: deploy new callable code/indexes only with authorization, test owner status privacy/revocation, App Check, reviewer permissions, verified phone identity and latency in Emulator + device. No production deployments.
3. Finish Main Profile/Specialized Profile UI separation, Trust directory and incomplete required modules/language/UI coverage. Validate entire flows end-to-end on lower-end Android device and emulator.
4. Complete release security/privacy review, CI, signed release AAB, Play policies and staged rollout before any 'production-ready' claim.

## Archive files for this continuation

Start from `KMC_Step38_COMPLETE_NATIVE_SOURCE_20261113.zip`, not a patch or earlier archive. `KMC_Step38_PATCH_20261113.zip` contains Step 38 changed/new files only. The full text of every changed file and its path is in `KMC_Step38_ALL_CHANGED_FILES_COPY_PASTE_20261113.md`. The Step 38 handoff and verification evidence are included in the full source ZIP.
```

---

## `STEP38_INSTITUTION_HISTORY_STATUS.md`

```markdown
# Kutch Muslim Community 2.0 — Step 38 (Source Implementation)

Date: 13 November 2026. Baseline: uploaded Step 37 complete source ZIP.

## What was changed

- Created a bilingual **My institution submissions** UI accessible from the existing Masjid/Madresa directory. Pending, Approved and Rejected statuses and approved rejection reason codes are displayed for the authenticated **submitter only**.
- New `listMyInstitutionChangesV2` callable uses the trusted signed-in UID, server-side category filter, indexed queries and a strict cursor/limit (20 per page, scan at most 40). There is no client-controlled UID input and no client-side reading of the submission collection.
- Owner-only contact visibility workflow uses `getMyInstitutionContactConsentV2` and `setMyInstitutionContactConsentV2`. A member can publish a contact only if it matches the **verified Firebase Auth phone number** of the same active account and their UID is the approved institution's `ownerUid`. Revocation is supported. Changes are revision-checked in a transaction; private phone never appears in owner consent API response.
- Changed `institutionProjection` to always omit institution email (previously an unconsented public field). Phone remains hidden unless `publicContactConsent === true` and valid. Firestore staging rules already deny direct client reads of institution documents.
- Added owner-history composite index to **staging** indexes. No live rules/indexes/production functions changed. All institution services remain gated to a separate approved staging project.
- Preserved the existing directory design, editor and reviewer workflow. Split new visual-only `InstitutionHistoryUi.kt`, state-only `KmcInstitutionHistoryScreen.kt`, network-only `InstitutionHistoryRepository.kt`.

## Verification executed on provided source

- Node/backend automated tests: **323 passed**, 0 failed (309 Step 37 + 14 new).
- Offline security tests: **30 passed**, 0 failed.
- Step 37 + 38 UI/architecture contracts: **15 passed**, 0 failed.
- Step 36 institution static checks: **15/15 passed**.
- Other selected migration/client-access static tests: **20 passed**, 0 failed.
- Kotlin callable strings matched local JavaScript exports: **32/32 matched**, static check only (dynamic `CallablePages` is not included by this matcher).
- Node syntax check: **passed**.
- Source-level UI bilingual coverage checked; 13 of 18 required screens still show pending items (scope varies).
- Android debug build **BLOCKED before Kotlin/Compose compilation**: Gradle wrapper could not resolve services.gradle.org (`UnknownHostException`). Gradle, Firebase emulator, physical device, signing and Play checks unverified here.

## Important limitations

1. **NOT PRODUCTION READY**. The new server functions are not deployed. Client buttons will not work until deployed with indexes in a separately authorized staging project and tested with real App Check, OTP and Firestore Emulator rules.
2. Phone publication covers **only the owner's own verified number**. Institution phone numbers controlled by someone else cannot be published via Step 38. A future separately verified delegation process is required.
3. Approved institutions without reliable `ownerUid` cannot use contact management until ownership is established by a secure, audited process. Anyone may submit an update, but not anyone can change the phone consent.
4. Institution email remains **always hidden** pending a separately consented/verified email-publication workflow.
5. Existing consent is revocable through this flow by an active authorized owner. Account suspension/deletion recovery and owner phone changes require separate administrator remediation and privacy lifecycle checks.
6. Backend offline tests use mock Firebase; they do not prove live Firestore query indexes, App Check, authentication behavior, latency or device rendering.

## Next release gates

- Run `./gradlew :app:assembleDebug`, `:app:testDebugUnitTest`, `:app:bundleRelease` on Windows with a working local Gradle 9.6 distribution, JDK/SDK and dependencies; correct all compile errors.
- Use isolated staging Firebase project and approved claim provision to deploy and test new callables/indexes; run Firebase Emulator permission/owner tests and physical-device verification for both languages and phone consent.
- Complete Profile/Specialized Profile UI/architecture, Trust, Admin, Safety/Tracking, Settings, Recovery, legal directories and language coverage; no production Firebase deployment without explicit authorization.

The complete source ZIP, changed-files-only ZIP, full copy-paste Markdown and continuation handoff accompany this status file.
```

---

## `app/src/main/java/com/kutchmuslim/enterprise/features/religious/InstitutionHistoryRepository.kt`

```kotlin
package com.kutchmuslim.enterprise.features.religious

import com.google.firebase.functions.FirebaseFunctions

/** Owner-only callable transport; never reads private submissions from client Firestore. */
internal object InstitutionHistoryRepository {
    private val functions by lazy { FirebaseFunctions.getInstance("asia-south1") }

    internal data class ContactConsent(
        val publicConsent: Boolean,
        val verifiedContact: Boolean,
        val hasContact: Boolean,
        val revision: Int
    )

    fun getConsent(category: String, id: String, finished: (ContactConsent?, Boolean) -> Unit) {
        if (category !in setOf("masjids", "madresas") || id.isBlank()) {
            finished(null, false)
            return
        }
        functions.getHttpsCallable("getMyInstitutionContactConsentV2")
            .call(mapOf("category" to category, "id" to id))
            .addOnSuccessListener { response ->
                val item = response.data as? Map<*, *>
                val revision = item?.get("consentRevision") as? Number
                if (revision == null) {
                    finished(null, false)
                } else {
                    finished(ContactConsent(
                        publicConsent = item["publicConsent"] == true,
                        verifiedContact = item["verifiedContact"] == true,
                        hasContact = item["hasContact"] == true,
                        revision = revision.toInt()
                    ), true)
                }
            }
            .addOnFailureListener { finished(null, false) }
    }

    fun saveConsent(
        category: String,
        id: String,
        consent: ContactConsent,
        publish: Boolean,
        finished: (Boolean) -> Unit
    ) {
        if (category !in setOf("masjids", "madresas") || id.isBlank() ||
            (publish && !consent.verifiedContact)) {
            finished(false)
            return
        }
        functions.getHttpsCallable("setMyInstitutionContactConsentV2")
            .call(mapOf("category" to category, "id" to id,
                "publicConsent" to publish, "consentRevision" to consent.revision))
            .addOnSuccessListener { finished(true) }
            .addOnFailureListener { finished(false) }
    }
}
```

---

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
            bilingual(gu, "Madresa", "મદ્રેસા")), tab, onTab)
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
                        if (contact.publicConsent) "Institution phone is currently public."
                        else "Institution phone is currently hidden.",
                        if (contact.publicConsent) "સંસ્થાનો ફોન હાલમાં જાહેર છે."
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

---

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
    val category = if (tab == 0) "masjids" else "madresas"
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

---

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


    // Trust stays a distinct category until its verified domain and source are available.
    val collection: String? = when (tab) { 0 -> "masjids"; 1 -> "madresas"; else -> null }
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
            it.matchesAnyLanguage(search, "name", "area")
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
                    if ((if (tab == 0) "masjids" else if (tab == 1) "madresas" else null) == requestedCategory) {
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
    val fields = institutionCommonFields + if (collection == "masjids")
        institutionMasjidFields else institutionMadresaFields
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

---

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
            if (tab != 2) TextButton(onClick = onAdd) { Text("＋", color = KmcWhite) }
        }) {
        Tabs(listOf(bilingual(gu, "Masjid", "મસ્જિદ"), bilingual(gu, "Madresa", "મદ્રેસા"),
            bilingual(gu, "Trust", "ટ્રસ્ટ")), tab, onTabChange)
        if (tab != 2) {
            OutlinedButton(onClick = onHistory, modifier = Modifier.padding(horizontal = 12.dp)) {
                Text(bilingual(gu, "My institution submissions", "મારી સંસ્થાની અરજીઓ"))
            }
        }
        if (canReview) {
            OutlinedButton(onClick = onReview, modifier = Modifier.padding(horizontal = 12.dp)) {
                Text(bilingual(gu, "Review pending institution changes", "સંસ્થાના બાકી ફેરફારોની સમીક્ષા"))
            }
        }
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
                            multiline = field.key in setOf("courses", "facilities"),
                            onOriginalChange = { onValueChange(field.key, it) },
                            onCounterpartChange = { onCounterpartChange(field.key, it) })
                    } else {
                        EntryField(label, value(field.key),
                            { onValueChange(field.key, it) },
                            max = when (field.key) {
                                "contactNo" -> 10
                                "latitude", "longitude" -> 32
                                "waqfNo" -> 90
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

---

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

---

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
```

---

## `functions/institution_policy.js`

```javascript
"use strict";

const {validateBilingualMap} = require("./bilingual_entry_policy");

// The canonical field names remain compatible with the existing institution UI.
const CATEGORIES = Object.freeze({masjids: "masjids", madresas: "madresas"});
const COMMON = Object.freeze({
  name: 120, taluka: 80, cityVillage: 120, waqfNo: 90,
  contactNo: 10, latitude: 32, longitude: 32
});
const TYPES = Object.freeze({
  masjids: Object.freeze({area: 160, imamName: 120, mutawalliName: 120, capacity: 7}),
  madresas: Object.freeze({maulanaName: 120, courses: 500, totalStudents: 7,
    madresaType: 120, timings: 120, morningTimings: 120, eveningTimings: 120,
    email: 160, website: 250, facilities: 500})
});
const PRAYERS = Object.freeze(["fajr", "zuhr", "asr", "maghrib", "isha", "juma"]);
const TALUKAS = new Set(["Abdasa", "Anjar", "Bhachau", "Bhuj", "Gandhidham", "Lakhpat",
  "Mandvi", "Mundra", "Nakhatrana", "Rapar"]);
const EDIT_BILINGUAL = Object.freeze({name: 120, cityVillage: 120, area: 160,
  imamName: 120, mutawalliName: 120, maulanaName: 120, courses: 500,
  madresaType: 120, facilities: 500});
const DOC_ID = /^[A-Za-z0-9_-]{1,128}$/;
const UUID = /^[0-9a-f]{8}-[0-9a-f]{4}-[1-8][0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/i;
const FORBIDDEN = /[\u0000-\u0008\u000b\u000c\u000e-\u001f\u007f]/;
const DATE_TIME = /^(0?[1-9]|1[0-2]):[0-5][0-9] (AM|PM)$/;
const PUBLIC_STATES = new Set(["approved", "published", "active"]);
const REJECT_REASONS = new Set(["DUPLICATE", "INVALID", "UNVERIFIED", "INAPPROPRIATE"]);

function institutionFields(category) {
  if (!Object.hasOwn(CATEGORIES, category)) return null;
  const fields = {...COMMON, ...TYPES[category]};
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

---

## `functions/institutions.js`

```javascript
"use strict";

const {createHash} = require("node:crypto");
const {onCall, HttpsError} = require("firebase-functions/v2/https");
const {getFirestore, FieldValue, FieldPath} = require("firebase-admin/firestore");
const {getAuth} = require("firebase-admin/auth");
const {activePrivacyOwner} = require("./member_privacy_policy");
const {parseInstitutionInput, parseDirectoryRequest, parseReviewRequest,
  institutionProjection, institutionReviewer, institutionStagingAllowed,
  parseInstitutionQueueRequest, institutionQueueReviewer, institutionQueueProjection,
  parseInstitutionHistoryRequest, institutionHistoryProjection,
  parseInstitutionContactRequest, verifiedInstitutionContact} = require("./institution_policy");

const OPTIONS = {region: "asia-south1", memory: "256MiB", timeoutSeconds: 30,
  maxInstances: 5, enforceAppCheck: true};
const SUBMISSIONS = "enterpriseInstitutionSubmissionsV2";
const AUDIT = "enterpriseInstitutionReviewAuditV2";
const REVIEWERS = "enterpriseInstitutionReviewerScopesV2";
const BUDGET = "enterpriseInstitutionRequestLimitsV2";

function gate() {
  if (!institutionStagingAllowed(process.env))
    throw new HttpsError("failed-precondition", "Institutions service is disabled outside approved staging.");
}
async function member(request, db, auth) {
  const uid = request.auth?.uid;
  if (!uid) throw new HttpsError("unauthenticated", "Sign-in required.");
  const [user, snapshot] = await Promise.all([auth.getUser(uid), db.collection("users").doc(uid).get()]);
  if (!activePrivacyOwner(uid, snapshot.data(), user))
    throw new HttpsError("permission-denied", "An activated account is required.");
  return {uid, user};
}
function typedValues(values, creating) {
  const out = {};
  for (const [key, value] of Object.entries(values)) {
    if (["latitude", "longitude", "capacity", "totalStudents"].includes(key)) {
      if (value === "") { if (!creating) out[key] = ""; }
      else out[key] = Number(value);
    } else out[key] = value;
  }
  return out;
}

function hashedId(uid, requestId) {
  return createHash("sha256").update(`${uid}:${requestId}`, "utf8").digest("hex");
}

/** Only approved institution records are projected; no owner UID or unconsented phone. */
function createListInstitutionsCallable({db = getFirestore(), auth = getAuth()} = {}) {
  return onCall(OPTIONS, async request => {
    gate();
    const args = parseDirectoryRequest(request.data);
    if (!args) throw new HttpsError("invalid-argument", "Invalid institution directory request.");
    await member(request, db, auth);
    let query = db.collection(args.category).orderBy(FieldPath.documentId());
    if (args.cursor) query = query.startAfter(args.cursor);
    const snapshot = await query.limit(40).get();
    const records = [];
    let scanned = 0;
    for (const doc of snapshot.docs) {
      scanned++;
      const row = institutionProjection(doc.data(), doc.id, args.category);
      if (row) records.push(row);
      if (records.length >= args.limit) break;
    }
    const more = scanned < snapshot.docs.length || snapshot.size === 40;
    return {records, cursor: more && scanned ? snapshot.docs[scanned - 1].id : null};
  });
}

/** Submit *requests*, never client-owned public institution records. */
function createSubmitInstitutionChangeCallable({db = getFirestore(), auth = getAuth()} = {}) {
  return onCall(OPTIONS, async request => {
    gate();
    const input = parseInstitutionInput(request.data);
    if (!input) throw new HttpsError("invalid-argument", "Invalid institution details.");
    const {uid} = await member(request, db, auth);
    const id = hashedId(uid, input.requestId);
    const ref = db.collection(SUBMISSIONS).doc(id);
    const budgetRef = db.collection(BUDGET).doc(uid);
    await db.runTransaction(async tx => {
      const pending = [tx.get(ref), tx.get(budgetRef)];
      const targetRef = input.institutionId ? db.collection(input.category).doc(input.institutionId) : null;
      if (targetRef) pending.push(tx.get(targetRef));
      const [previous, budget, target] = await Promise.all(pending);
      if (previous.exists) {
        if (previous.data().uid !== uid || previous.data().requestId !== input.requestId)
          throw new HttpsError("already-exists", "Conflicting submission.");
        return;
      }
      if (targetRef) {
        if (!target.exists || !institutionProjection(target.data(), target.id, input.category) ||
            (target.data().revision || 0) !== input.baseRevision)
          throw new HttpsError("failed-precondition", "Institution changed. Refresh before editing.");
      }
      const now = Date.now();
      const saved = budget.data() || {};
      const sameDay = Number.isSafeInteger(saved.startMs) && now >= saved.startMs && now - saved.startMs < 86400000;
      const count = sameDay ? saved.count : 0;
      if (!Number.isSafeInteger(count) || count < 0 || count >= 5)
        throw new HttpsError("resource-exhausted", "Too many submissions. Try again tomorrow.");
      const time = FieldValue.serverTimestamp();
      tx.create(ref, {uid, category: input.category, requestId: input.requestId,
        institutionId: input.institutionId || null, baseRevision: input.baseRevision ?? null,
        values: input.values, bilingualFields: input.bilingualFields,
        status: "Pending", revision: 1, createdAt: time, updatedAt: time});
      tx.set(budgetRef, {startMs: sameDay ? saved.startMs : now, count: count + 1});
    });
    return {id, status: "Pending"};
  });
}

async function verifiedReviewer(request, db, auth, item) {
  const {uid, user} = await member(request, db, auth);
  const scope = (await db.collection(REVIEWERS).doc(uid).get()).data();
  if (!institutionReviewer(uid, user, scope, item))
    throw new HttpsError("permission-denied", "Institution review permission required.");
  return {uid, user, scope};
}

/** Authenticated, scoped and bounded reviewer queue. No direct Firestore access. */
function createListPendingInstitutionChangesCallable({db = getFirestore(), auth = getAuth()} = {}) {
  return onCall(OPTIONS, async request => {
    gate();
    const args = parseInstitutionQueueRequest(request.data);
    if (!args) throw new HttpsError("invalid-argument", "Invalid institution queue request.");
    const {uid, user} = await member(request, db, auth);
    const scope = (await db.collection(REVIEWERS).doc(uid).get()).data();
    if (!institutionQueueReviewer(uid, user, scope))
      throw new HttpsError("permission-denied", "Institution review permission required.");

    // Indexed scope filters avoid scanning unrelated districts/institutions.
    // The authorization check below is still mandatory for every result.
    let query = db.collection(SUBMISSIONS)
      .where("status", "==", "Pending")
      .where("category", "==", args.category);
    if (scope.level === "taluka" || scope.level === "village")
      query = query.where("values.taluka", "==", scope.taluka);
    if (scope.level === "village")
      query = query.where("values.cityVillage", "==", scope.cityVillage);
    query = query.orderBy(FieldPath.documentId());
    if (args.cursor) query = query.startAfter(args.cursor);
    const snapshot = await query.limit(40).get();
    const records = [];
    let scanned = 0;
    for (const doc of snapshot.docs) {
      scanned++;
      const item = doc.data();
      if (item.status !== "Pending" || item.category !== args.category || item.uid === uid ||
          !institutionReviewer(uid, user, scope, item)) continue;
      const safe = institutionQueueProjection(item, doc.id);
      if (safe) records.push(safe);
      if (records.length >= args.limit) break;
    }
    const more = scanned < snapshot.docs.length || snapshot.size === 40;
    return {records, cursor: more && scanned > 0 ? snapshot.docs[scanned - 1].id : null};
  });
}

/** Indexed, private member history. The caller can never select another UID. */
function createListMyInstitutionChangesCallable({db = getFirestore(), auth = getAuth()} = {}) {
  return onCall(OPTIONS, async request => {
    gate();
    const args = parseInstitutionHistoryRequest(request.data);
    if (!args) throw new HttpsError("invalid-argument", "Invalid history request.");
    const {uid} = await member(request, db, auth);
    let query = db.collection(SUBMISSIONS).where("uid", "==", uid)
      .where("category", "==", args.category).orderBy(FieldPath.documentId());
    if (args.cursor) query = query.startAfter(args.cursor);
    const snapshot = await query.limit(40).get();
    const records = [];
    let scanned = 0;
    for (const doc of snapshot.docs) {
      scanned++;
      const item = doc.data();
      if (item.uid !== uid || item.category !== args.category) continue;
      const safe = institutionHistoryProjection(item, doc.id);
      if (safe) records.push(safe);
      if (records.length >= args.limit) break;
    }
    const more = scanned < snapshot.docs.length || snapshot.size === 40;
    return {records, cursor: more && scanned > 0 ? snapshot.docs[scanned - 1].id : null};
  });
}

/** Private owner-read of existing, already approved institution contact visibility. */
function createGetMyInstitutionContactConsentCallable({db = getFirestore(), auth = getAuth()} = {}) {
  return onCall(OPTIONS, async request => {
    gate();
    const args = parseInstitutionContactRequest(request.data);
    if (!args) throw new HttpsError("invalid-argument", "Invalid institution request.");
    const {uid, user} = await member(request, db, auth);
    const doc = await db.collection(args.category).doc(args.id).get();
    const item = doc.data();
    if (!doc.exists || item?.ownerUid !== uid ||
        !institutionProjection(item, doc.id, args.category))
      throw new HttpsError("permission-denied", "Institution ownership required.");
    return {publicConsent: item.publicContactConsent === true,
      verifiedContact: verifiedInstitutionContact(uid, user, item),
      hasContact: /^[6-9]\d{9}$/.test(item.contactNo || ""),
      consentRevision: Number.isSafeInteger(item.contactConsentRevision) ? item.contactConsentRevision : 0};
  });
}

/** Consent is independently revocable. Opt-in requires the phone actually verified in Firebase Auth. */
function createSetMyInstitutionContactConsentCallable({db = getFirestore(), auth = getAuth()} = {}) {
  return onCall(OPTIONS, async request => {
    gate();
    const args = parseInstitutionContactRequest(request.data, true);
    if (!args) throw new HttpsError("invalid-argument", "Invalid consent request.");
    const {uid} = await member(request, db, auth);
    const ref = db.collection(args.category).doc(args.id);
    return db.runTransaction(async tx => {
      const doc = await tx.get(ref);
      const item = doc.data();
      const user = await auth.getUser(uid);
      const profile = await tx.get(db.collection("users").doc(uid));
      if (!doc.exists || item?.ownerUid !== uid ||
          !institutionProjection(item, doc.id, args.category) ||
          !activePrivacyOwner(uid, profile.data(), user))
        throw new HttpsError("permission-denied", "Institution ownership required.");
      const revision = Number.isSafeInteger(item.contactConsentRevision) ? item.contactConsentRevision : 0;
      if (revision !== args.consentRevision)
        throw new HttpsError("failed-precondition", "Consent changed. Refresh before saving.");
      if (args.publicConsent && !verifiedInstitutionContact(uid, user, item))
        throw new HttpsError("permission-denied", "Verify this exact phone number before publishing it.");
      tx.update(ref, {publicContactConsent: args.publicConsent,
        contactConsentRevision: revision + 1, updatedAt: FieldValue.serverTimestamp()});
      return {publicConsent: args.publicConsent, consentRevision: revision + 1};
    });
  });
}

/** Scoped and audited approval; reviewer cannot approve their own submission. */
function createReviewInstitutionChangeCallable({db = getFirestore(), auth = getAuth()} = {}) {
  return onCall(OPTIONS, async request => {
    gate();
    const action = parseReviewRequest(request.data);
    if (!action) throw new HttpsError("invalid-argument", "Invalid review decision.");
    const ref = db.collection(SUBMISSIONS).doc(action.id);
    const existing = await ref.get();
    if (!existing.exists || existing.data().status !== "Pending")
      throw new HttpsError("not-found", "Pending submission not found.");
    const {uid} = await verifiedReviewer(request, db, auth, existing.data());
    await db.runTransaction(async tx => {
      const scopeRef = db.collection(REVIEWERS).doc(uid);
      const profileRef = db.collection("users").doc(uid);
      const targetRef = existing.data().institutionId ?
        db.collection(existing.data().category).doc(existing.data().institutionId) :
        db.collection(existing.data().category).doc(`community_${action.id}`);
      const [submission, scope, profile, target] = await Promise.all([
        tx.get(ref), tx.get(scopeRef), tx.get(profileRef), tx.get(targetRef)]);
      const item = submission.data();
      const authUser = await auth.getUser(uid);
      if (!item || item.status !== "Pending" || item.revision !== action.revision ||
          !activePrivacyOwner(uid, profile.data(), authUser) ||
          !institutionReviewer(uid, authUser, scope.data(), item))
        throw new HttpsError("failed-precondition", "Submission or reviewer eligibility changed.");
      if (action.action === "approve") {
        // Re-validate the stored proposal under today's allowlist before it
        // can enter a public collection. Admin SDK bypasses Firestore rules.
        const verified = parseInstitutionInput({category: item.category,
          requestId: item.requestId, values: item.values,
          bilingualFields: item.bilingualFields,
          ...(typeof item.institutionId === "string" ?
            {institutionId: item.institutionId, baseRevision: item.baseRevision} : {})});
        if (!verified) throw new HttpsError("failed-precondition", "Stored submission failed validation.");
        if (item.institutionId) {
          if (!target.exists || !institutionProjection(target.data(), target.id, item.category) ||
              (target.data().revision || 0) !== item.baseRevision)
            throw new HttpsError("failed-precondition", "Institution was changed after submission.");
          const mergedMeta = {...(target.data().bilingualFields || {})};
          for (const field of Object.keys(item.values)) if (target.data()[field] !== item.values[field])
            delete mergedMeta[field];
          Object.assign(mergedMeta, item.bilingualFields || {});
          const changes = {...item.values};
          // The public projection masks unconsented contacts; a blank in that
          // masked editor must never erase the private original phone number.
          if (changes.contactNo === "") delete changes.contactNo;
          tx.update(targetRef, {...typedValues(changes, false), bilingualFields: mergedMeta,
            revision: item.baseRevision + 1, updatedAt: FieldValue.serverTimestamp()});
        } else {
          if (target.exists) throw new HttpsError("already-exists", "Institution already exists.");
          tx.create(targetRef, {...typedValues(item.values, true), bilingualFields: item.bilingualFields || {},
            status: "Approved", ownerUid: item.uid, revision: 1,
            publicContactConsent: false, // Require separate verification before displaying phone
            approvedByUid: uid, createdAt: FieldValue.serverTimestamp(),
            updatedAt: FieldValue.serverTimestamp()});
        }
      }
      tx.update(ref, {status: action.action === "approve" ? "Approved" : "Rejected",
        reviewedByUid: uid, reviewedAt: FieldValue.serverTimestamp(),
        rejectReason: action.reason || null, revision: item.revision + 1});
      tx.create(db.collection(AUDIT).doc(), {submissionId: action.id, reviewerUid: uid,
        authorUid: item.uid, action: action.action, category: item.category,
        institutionId: targetRef.id, reviewedAt: FieldValue.serverTimestamp()});
    });
    return {id: action.id, status: action.action === "approve" ? "Approved" : "Rejected"};
  });
}

module.exports = {createListInstitutionsCallable, createSubmitInstitutionChangeCallable,
  createListPendingInstitutionChangesCallable, createReviewInstitutionChangeCallable,
  createListMyInstitutionChangesCallable, createGetMyInstitutionContactConsentCallable,
  createSetMyInstitutionContactConsentCallable};
```

---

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
    "check": "node --check index.js && node --check specialized_directory.js && node --check specialized_projection.js && node --check specialized_contact_policy.js && node --check specialized_contact.js && node --check community_statistics_policy.js && node --check community_statistics.js && node --check backfill_community_statistics_v2.js && node --check member_activation.js && node --check member_activation_policy.js && node --check audit_member_id_claims_v2.js && node --check member_sign_in_status.js && node --check member_sign_in_policy.js && node --check census_registration_policy.js && node --check census_registration.js && node --check community_statistics_sources.js && node --check census_member_activation_policy.js && node --check census_member_activation.js && node --check member_directory_policy.js && node --check member_directory.js && node --check member_privacy.js && node --check member_privacy_policy.js && node --check family_tree.js && node --check family_tree_policy.js && node --check leadership_publication.js && node --check leadership_publication_policy.js && node --check member_preferences.js && node --check member_preferences_policy.js && node --check profile_save_policy.js && node --check profile_save.js && node --check specialized_writes.js && node --check specialized_write_policy.js && node --check polls_policy.js && node --check polls.js && node --check polls_callable.test.js && node --check registration_catalog_directory.js && node --check public_listing_policy.js && node --check public_listings.js && node --check registration_catalog_directory_policy.js && node --check community_publication_policy.js && node --check community_publication.js && node --check publication_review_policy.js && node --check publication_review.js && node --check publication_review_callable.test.js && node --check census_member_activation_callable.test.js && node --check member_feedback_policy.js && node --check member_feedback.js && node --check member_feedback_callable.test.js && node --check bilingual_translation_policy.js && node --check bilingual_translation.js && node --check bilingual_translation_policy.test.js && node --check bilingual_translation_callable.test.js && node --check profile_bilingual_save.test.js && node --check profile_bilingual_callable.test.js && node --check publication_bilingual_policy.js && node --check publication_bilingual_policy.test.js && node --check bilingual_entry_policy.js && node --check step35_bilingual_workflows.test.js && node --check institution_policy.js && node --check institutions.js && node --check institution_policy.test.js && node --check institutions_callable.test.js && node --check institution_review_queue.test.js && node --check institution_history_consent.test.js",
    "test": "node --test specialized_projection.test.js specialized_contact_policy.test.js community_statistics_policy.test.js member_activation_policy.test.js member_sign_in_policy.test.js census_registration_policy.test.js community_statistics_sources.test.js census_member_activation_policy.test.js member_directory_policy.test.js member_privacy_policy.test.js family_tree_policy.test.js leadership_publication_policy.test.js member_preferences_policy.test.js profile_save_policy.test.js specialized_write_policy.test.js polls_policy.test.js polls_callable.test.js registration_catalog_directory.test.js public_listing_policy.test.js community_publication_policy.test.js publication_review_policy.test.js publication_review_callable.test.js census_member_activation_callable.test.js member_feedback_policy.test.js member_feedback_callable.test.js bilingual_translation_policy.test.js bilingual_translation_callable.test.js profile_bilingual_save.test.js profile_bilingual_callable.test.js publication_bilingual_policy.test.js step35_bilingual_workflows.test.js institution_policy.test.js institutions_callable.test.js institution_review_queue.test.js institution_history_consent.test.js"
  },
  "dependencies": {
    "firebase-admin": "14.5.0",
    "firebase-functions": "7.4.0"
  }
}
```

---

## `security/staging/firestore.indexes.json`

```json
{
  "indexes": [
    {
      "collectionGroup": "enterprisePublicLeadershipV2",
      "queryScope": "COLLECTION",
      "fields": [
        {
          "fieldPath": "samaj",
          "order": "ASCENDING"
        },
        {
          "fieldPath": "__name__",
          "order": "ASCENDING"
        }
      ]
    },
    {
      "collectionGroup": "enterprisePublicLeadershipV2",
      "queryScope": "COLLECTION",
      "fields": [
        {
          "fieldPath": "taluka",
          "order": "ASCENDING"
        },
        {
          "fieldPath": "__name__",
          "order": "ASCENDING"
        }
      ]
    },
    {
      "collectionGroup": "enterprisePublicLeadershipV2",
      "queryScope": "COLLECTION",
      "fields": [
        {
          "fieldPath": "samaj",
          "order": "ASCENDING"
        },
        {
          "fieldPath": "taluka",
          "order": "ASCENDING"
        },
        {
          "fieldPath": "__name__",
          "order": "ASCENDING"
        }
      ]
    },
    {
      "collectionGroup": "enterprisePublicListingsV2",
      "queryScope": "COLLECTION",
      "fields": [
        {
          "fieldPath": "category",
          "order": "ASCENDING"
        },
        {
          "fieldPath": "__name__",
          "order": "ASCENDING"
        }
      ]
    },
    {
      "collectionGroup": "enterpriseCommunitySubmissionsV2",
      "queryScope": "COLLECTION",
      "fields": [
        {
          "fieldPath": "uid",
          "order": "ASCENDING"
        },
        {
          "fieldPath": "kind",
          "order": "ASCENDING"
        },
        {
          "fieldPath": "__name__",
          "order": "ASCENDING"
        }
      ]
    },
    {
      "collectionGroup": "enterpriseCommunitySubmissionsV2",
      "queryScope": "COLLECTION",
      "fields": [
        {
          "fieldPath": "status",
          "order": "ASCENDING"
        },
        {
          "fieldPath": "kind",
          "order": "ASCENDING"
        },
        {
          "fieldPath": "__name__",
          "order": "ASCENDING"
        }
      ]
    },
    {
      "collectionGroup": "news",
      "queryScope": "COLLECTION",
      "fields": [
        {
          "fieldPath": "status",
          "order": "ASCENDING"
        },
        {
          "fieldPath": "timestamp",
          "order": "DESCENDING"
        }
      ]
    },
    {
      "collectionGroup": "news",
      "queryScope": "COLLECTION",
      "fields": [
        {
          "fieldPath": "status",
          "order": "ASCENDING"
        },
        {
          "fieldPath": "type",
          "order": "ASCENDING"
        },
        {
          "fieldPath": "timestamp",
          "order": "DESCENDING"
        }
      ]
    },
    {
      "collectionGroup": "enterpriseInstitutionSubmissionsV2",
      "queryScope": "COLLECTION",
      "fields": [
        {
          "fieldPath": "status",
          "order": "ASCENDING"
        },
        {
          "fieldPath": "category",
          "order": "ASCENDING"
        },
        {
          "fieldPath": "__name__",
          "order": "ASCENDING"
        }
      ]
    },
    {
      "collectionGroup": "enterpriseInstitutionSubmissionsV2",
      "queryScope": "COLLECTION",
      "fields": [
        {
          "fieldPath": "status",
          "order": "ASCENDING"
        },
        {
          "fieldPath": "category",
          "order": "ASCENDING"
        },
        {
          "fieldPath": "values.taluka",
          "order": "ASCENDING"
        },
        {
          "fieldPath": "__name__",
          "order": "ASCENDING"
        }
      ]
    },
    {
      "collectionGroup": "enterpriseInstitutionSubmissionsV2",
      "queryScope": "COLLECTION",
      "fields": [
        {
          "fieldPath": "status",
          "order": "ASCENDING"
        },
        {
          "fieldPath": "category",
          "order": "ASCENDING"
        },
        {
          "fieldPath": "values.taluka",
          "order": "ASCENDING"
        },
        {
          "fieldPath": "values.cityVillage",
          "order": "ASCENDING"
        },
        {
          "fieldPath": "__name__",
          "order": "ASCENDING"
        }
      ]
    },
    {
      "collectionGroup": "enterpriseInstitutionSubmissionsV2",
      "queryScope": "COLLECTION",
      "fields": [
        {
          "fieldPath": "uid",
          "order": "ASCENDING"
        },
        {
          "fieldPath": "category",
          "order": "ASCENDING"
        },
        {
          "fieldPath": "__name__",
          "order": "ASCENDING"
        }
      ]
    }
  ],
  "fieldOverrides": []
}
```

---

## `tools/step37_institution_review_contract.test.cjs`

```javascript
"use strict";
const {test} = require("node:test");
const assert = require("node:assert/strict");
const {readFileSync} = require("node:fs");
const {join} = require("node:path");
const root = join(__dirname, "..");
const code = path => readFileSync(join(root, path), "utf8");
const base = "app/src/main/java/com/kutchmuslim/enterprise/features/religious/";
const ui = code(base + "InstitutionReviewUi.kt");
const screen = code(base + "KmcInstitutionReviewScreen.kt");
const repository = code(base + "InstitutionReviewRepository.kt");
const directory = code(base + "KmcReligiousScreen.kt");
const directoryUi = code(base + "ReligiousUi.kt");
const backend = code("functions/institutions.js");
const policy = code("functions/institution_policy.js");

test("reviewer visual UI contains no Firebase or direct data access", () => {
  assert.match(ui, /internal fun InstitutionReviewUi/);
  assert.match(ui, /internal fun InstitutionReviewDecisionUi/);
  assert.doesNotMatch(ui, /FirebaseAuth|FirebaseFunctions|FirebaseFirestore|getHttpsCallable/);
});
test("UI uses bilingual strings, approved theme and safe dialogs", () => {
  assert.match(ui, /MemberScreen\("Institution Review", "સંસ્થાની સમીક્ષા"/);
  assert.match(ui, /localizedText\("name"/);
  assert.match(ui, /institutionPrayers\.forEach/);
  assert.match(ui, /acknowledged && !busy/);
});
test("coordinator never accesses Firestore and refreshes only after successful decision", () => {
  assert.match(screen, /CallablePages\("listPendingInstitutionChangesV2"/);
  assert.match(screen, /InstitutionReviewRepository\.decide\(/);
  assert.match(screen, /if \(success\) \{/);
  assert.doesNotMatch(screen, /FirebaseFirestore/);
});
test("review operations remain in a separate Firebase repository", () => {
  assert.match(repository, /reviewInstitutionChangeV2/);
  assert.doesNotMatch(repository, /@Composable|MemberScreen|AlertDialog/);
});
test("directory shows reviewer action only for verified custom claim", () => {
  assert.match(directory, /communityInstitutionReviewer/);
  assert.match(directory, /KmcInstitutionReviewScreen\(/);
  assert.match(directoryUi, /if \(canReview\)/);
});
test("backend verifies reviewer scope and rejects self review independently of the UI", () => {
  assert.match(backend, /institutionQueueReviewer\(uid, user, scope\)/);
  assert.match(backend, /item\.uid === uid/);
  assert.match(backend, /institutionReviewer\(uid, user, scope, item\)/);
  assert.match(policy, /communityInstitutionReviewer === true/);
});
test("review queue scans a bounded, indexed server-side scope only", () => {
  assert.match(backend, /where\("status", "==", "Pending"\)/);
  assert.match(backend, /where\("category", "==", args\.category\)/);
  assert.match(backend, /where\("values\.taluka", "==", scope\.taluka\)/);
  assert.match(backend, /query\.limit\(40\)/);
  const indexes = JSON.parse(code("security/staging/firestore.indexes.json"));
  // Later milestones may add owner-only indexes. Keep the three reviewer indexes.
  const reviewerIndexes = indexes.indexes.filter(i =>
    i.collectionGroup === "enterpriseInstitutionSubmissionsV2" &&
    i.fields[0]?.fieldPath === "status" && i.fields[1]?.fieldPath === "category");
  assert.equal(reviewerIndexes.length, 3);
});
test("review queue never exposes author identity, contact or email", () => {
  const projection = policy.slice(policy.indexOf("function institutionQueueProjection"),
    policy.indexOf("function institutionProjection"));
  assert.match(projection, /\["contactNo", "email"\]/);
  assert.doesNotMatch(projection, /uid: raw\.uid/);
});
test("new queue endpoint is app-check protected and disabled outside staging", () => {
  assert.match(backend, /enforceAppCheck: true/);
  assert.match(backend, /function gate\(\)/);
  assert.match(code("functions/index.js"), /exports\.listPendingInstitutionChangesV2/);
  assert.match(policy, /project !== "kutchmuslimcommunity-12f45"/);
});
```

---

## `tools/step38_institution_history_contract.test.cjs`

```javascript
"use strict";
const {test} = require("node:test");
const assert = require("node:assert/strict");
const {readFileSync} = require("node:fs");
const {join} = require("node:path");
const root = join(__dirname, "..");
const code = path => readFileSync(join(root, path), "utf8");
const base = "app/src/main/java/com/kutchmuslim/enterprise/features/religious/";
const ui = code(base + "InstitutionHistoryUi.kt");
const state = code(base + "KmcInstitutionHistoryScreen.kt");
const repo = code(base + "InstitutionHistoryRepository.kt");
const screen = code(base + "KmcReligiousScreen.kt");
const directoryUi = code(base + "ReligiousUi.kt");
const backend = code("functions/institutions.js");
const policy = code("functions/institution_policy.js");
const index = code("functions/index.js");

test("history and contact privacy UI remain Firebase-free", () => {
  assert.match(ui, /internal fun InstitutionHistoryUi/);
  assert.match(ui, /internal fun InstitutionContactConsentUi/);
  assert.doesNotMatch(ui, /FirebaseAuth|FirebaseFunctions|FirebaseFirestore|getHttpsCallable/);
});
test("new UI uses approved screen and both languages with privacy explanation", () => {
  assert.match(ui, /MemberScreen\("My institution submissions", "મારી સંસ્થાની અરજીઓ"/);
  assert.match(ui, /localizedText\("name"/);
  assert.match(ui, /institution number matches your OTP-verified account number/);
  assert.match(ui, /@Preview/);
});
test("state and Firebase network logic remain separate", () => {
  assert.match(state, /CallablePages\("listMyInstitutionChangesV2"/);
  assert.match(state, /InstitutionHistoryRepository\.getConsent/);
  assert.match(state, /InstitutionHistoryRepository\.saveConsent/);
  assert.doesNotMatch(state, /FirebaseFirestore|getHttpsCallable/);
  assert.match(repo, /getMyInstitutionContactConsentV2/);
  assert.match(repo, /setMyInstitutionContactConsentV2/);
  assert.doesNotMatch(repo, /@Composable|AlertDialog|MemberScreen/);
});
test("history reachable from existing institution directory", () => {
  assert.match(screen, /KmcInstitutionHistoryScreen/);
  assert.match(directoryUi, /My institution submissions/);
});
test("backend and exports enforce App Check, owner checks and phone matching", () => {
  assert.match(backend, /enforceAppCheck: true/);
  assert.match(backend, /where\("uid", "==", uid\)/);
  assert.match(backend, /item\?\.ownerUid !== uid/);
  assert.match(backend, /verifiedInstitutionContact\(uid, user, item\)/);
  assert.match(policy, /authUser\.phoneNumber === `\+91\$\{item\.contactNo\}`/);
  for (const name of ["listMyInstitutionChangesV2", "getMyInstitutionContactConsentV2",
    "setMyInstitutionContactConsentV2"]) assert.ok(index.includes(`exports.${name}`));
});
test("owner history query is indexed; public projection excludes email", () => {
  const indexes = JSON.parse(code("security/staging/firestore.indexes.json"));
  assert.ok(indexes.indexes.some(i => i.collectionGroup === "enterpriseInstitutionSubmissionsV2" &&
    ["uid", "category", "__name__"].every((name, n) => i.fields[n]?.fieldPath === name)));
  assert.match(policy, /key === "contactNo" \|\| key === "email"/);
});
```

---

## `tools/ui_bilingual_coverage.json`

```json
{
  "description": "Source-level screen checklist; presence of a UI file is not proof of runtime function. All required screens must be verified before release.",
  "version": 38,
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
      "remaining": "Ambulance request patient/location/notes now store validated private bilingual metadata; physical device, SMS and backend staging tests required; separate Lawyers/Legal directory still needs verified contracts"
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
      "bilingualView": "partial",
      "bilingualEntry": true,
      "remaining": "Step 38 adds bilingual owner-only submission history and phone consent controls. Trust directory, non-owner contact verification, Firebase staging/Emulator/device integration, and complete Masjid/Madresa privacy QA are still pending."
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
      "uiSeparated": false,
      "bilingualView": "partial",
      "bilingualEntry": false,
      "remaining": "Implement independent UI, state, repositories and bilingual form behavior"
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

---

## `tools/verify_step15_windows.ps1`

```powershell
<#
KMC Step 15 verification on the user's Windows development machine.
No Firebase deployments, account writes, production mutations or signing-key operations.
Requires Node 22, JDK 21, Android SDK 37 for Android tests; Firebase CLI/deps
and Java for emulator tests. Run in a PowerShell terminal from any folder:
  powershell -ExecutionPolicy Bypass -File .\tools\verify_step15_windows.ps1
Use -SkipAndroid or -SkipEmulators if those tools are not available.
All result logs appear in verification\windows\.
#>
param(
    [switch]$SkipAndroid,
    [switch]$SkipEmulators
)

$ErrorActionPreference = 'Continue'
$root = (Resolve-Path (Join-Path $PSScriptRoot '..')).Path
Set-Location $root
$logs = Join-Path $root 'verification\windows'
New-Item -ItemType Directory -Force -Path $logs | Out-Null
$results = [System.Collections.Generic.List[object]]::new()

function Run-Check {
    param([string]$Name, [string]$Command, [string[]]$Arguments)
    $file = Join-Path $logs "$Name.log"
    Write-Host "`n>>> $Name" -ForegroundColor Cyan
    try {
        & $Command @Arguments 2>&1 | Out-File -FilePath $file -Encoding utf8
        $status = if ($LASTEXITCODE -eq 0) { 'PASS' } else { 'FAIL' }
        $code = $LASTEXITCODE
    } catch {
        $_ | Out-File -FilePath $file -Append -Encoding utf8
        $status = 'BLOCKED'
        $code = 127
    }
    $results.Add([pscustomobject]@{ name=$Name; status=$status; exitCode=$code; log=$file })
    Write-Host "$status : $Name (exit $code)" -ForegroundColor $(if ($status -eq 'PASS') { 'Green' } else { 'Yellow' })
    if (Test-Path $file) { Get-Content $file -Tail 6 | ForEach-Object { Write-Host $_ } }
}

Run-Check 'step18-toolchain-config' 'node.exe' @('--test','tools/toolchain_consistency.test.cjs')
Run-Check 'step20-directory-publication-contract' 'node.exe' @('--test','tools/step20_contract.test.cjs')
Run-Check 'backend-tests' 'npm.cmd' @('--prefix','functions','test')
Run-Check 'backend-syntax' 'npm.cmd' @('--prefix','functions','run','check')
Run-Check 'step37-institution-review-ui' 'node.exe' @('--test','tools/step37_institution_review_contract.test.cjs')
Run-Check 'step38-institution-history-ui' 'node.exe' @('--test','tools/step38_institution_history_contract.test.cjs')
Run-Check 'staging-offline-security' 'npm.cmd' @('--prefix','security/staging/tests','run','test:offline')
Run-Check 'step22-revocation-and-ci-checks' 'node.exe' @('--test','tools/step22_verification.test.cjs')
# Checks that Kotlin callable names exist in local backend exports. Runtime compatibility remains unverified.
Run-Check 'step19-profile-firestore-audit-tests' 'node.exe' @('--test','tools/client_firestore_access.test.cjs')
# Step 20 removes nine known blocked collection queries. A PASS is source-only;
# continue actual Rules Emulator and callable integration tests.
Run-Check 'step19-client-firestore-audit' 'node.exe' @('tools/audit_client_firestore_access.cjs','--strict')
Run-Check 'native-callable-contract' 'node.exe' @('tools/check_callable_contract.cjs')

if (-not $SkipEmulators) {
    # No live project is used. The firebase CLI executes with project demo-kmc-step9.
    Run-Check 'staging-emulator-dependencies' 'npm.cmd' @('--prefix','security/staging/tests','install','--no-audit','--no-fund')
    Run-Check 'staging-firestore-storage-emulators' 'npm.cmd' @('--prefix','security/staging/tests','run','test:emulator')
}
if (-not $SkipAndroid) {
    $gradle = Join-Path $root 'gradlew.bat'
    Run-Check 'android-debug-build' $gradle @(':app:assembleDebug','--no-daemon')
    Run-Check 'android-unit-tests' $gradle @(':app:testDebugUnitTest','--no-daemon')
    Run-Check 'android-release-aab-build' $gradle @(':app:bundleRelease','--no-daemon')
}

$summary = [pscustomobject]@{
    project = 'Kutch Muslim Community 2.0'
    purpose = 'Step 15 pre-release verification; no deployments or live data modifications'
    testedAt = (Get-Date -Format 'o')
    limitations = @('This script does not establish device compatibility, real SMS OTP, signing-key correctness, production deployment, or Play acceptance.')
    results = $results.ToArray()
}
$summary | ConvertTo-Json -Depth 6 | Set-Content -Path (Join-Path $logs 'STEP15_RESULTS.json') -Encoding UTF8
$failures = @($results | Where-Object { $_.status -ne 'PASS' })
Write-Host "`nVerification summary saved to $logs\STEP15_RESULTS.json"
if ($failures.Count -gt 0) {
    Write-Host "$($failures.Count) check(s) failed or blocked. Project is NOT release-ready." -ForegroundColor Yellow
    exit 1
}
Write-Host 'Automated checks passed. Real-device, staging OTP, signing and Play checks still remain.' -ForegroundColor Green
exit 0
```
