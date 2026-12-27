package com.kutchmuslim.enterprise.features.jobs

import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import android.os.SystemClock
import android.util.Log
import kotlinx.coroutines.delay
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import com.google.firebase.auth.FirebaseAuth
import com.kutchmuslim.enterprise.core.common.bilingual.BilingualText
import com.kutchmuslim.enterprise.features.directory.DirectoryProfile
import com.kutchmuslim.enterprise.features.directory.SpecializedDirectoryRepository
import com.kutchmuslim.enterprise.features.shared.DirectoryPhotoWork
import com.kutchmuslim.enterprise.features.shared.CallablePages
import com.kutchmuslim.enterprise.features.shared.PublicRecord
import com.kutchmuslim.enterprise.features.shared.DirectoryReadState
import com.kutchmuslim.enterprise.features.shared.isGujarati

@Composable
fun KmcJobsScreen(
    onBack: () -> Unit,
    onHome: () -> Unit,
    onCandidates: () -> Unit,
    onPublish: () -> Unit
) {
    val uid = FirebaseAuth.getInstance().currentUser?.uid.orEmpty()
    val session = remember(uid) { JobsCandidateSessions.obtain(uid) }
    var filters by rememberSaveable(uid, stateSaver = jobsFiltersSaver) { mutableStateOf(JobsFilters()) }
    val jobs = remember(uid, filters, session) {
        val queryFilters = filters
        CallablePages("listCommunityPublicListingsV2", {
            buildMap<String, Any> {
                put("category", "job")
                if (queryFilters.type.isNotBlank()) put("type", queryFilters.type)
                if (queryFilters.location.isNotBlank()) put("location", queryFilters.location)
                if (queryFilters.salary.isNotBlank()) put("salary", queryFilters.salary)
            }
        }, isCurrent = { JobsCandidateSessions.isCurrent(session) && FirebaseAuth.getInstance().currentUser?.uid == uid })
    }
    LaunchedEffect(jobs) { jobs.load() }

    val candidatesRepo = session.repository
    var candidates by session::candidates
    var candidateCursor by session::candidateCursor
    var candidatesLoading by session::candidatesLoading
    var candidatesMore by session::candidatesMore
    var candidatesError by session::candidatesError
    var generation by session::generation
    var candidatePhotoUrls by session::candidatePhotoUrls
    var requestedPhotoUids by session::requestedPhotoUids
    var photoRefreshRevision by session::photoRefreshRevision
    var photoError by session::photoError

    // One bounded batch in flight. A failed batch does not invalidate the directory
    // or the successfully loaded photos; unresolved IDs receive one bounded retry.
    val photoEnvironment = rememberJobsPhotoWorkState()
    // Keep live delegated reads in authorization callbacks; policy-only changes do not restart them.
    val photoWorkState by remember(photoEnvironment) { derivedStateOf { photoEnvironment.value.work } }
    val prefetchPolicy by remember(photoEnvironment) { derivedStateOf { photoEnvironment.value.prefetch } }
    val photoLifecycle = LocalLifecycleOwner.current.lifecycle
    val candidateIds = remember(candidates) { candidates.map { it.uid } }
    LaunchedEffect(uid, candidateIds, photoRefreshRevision, session.photoWorkRevision, photoWorkState) {
        if (uid.isBlank() || session.photoRequestInFlight || session.photoAccessDenied) return@LaunchedEffect
        if (photoError != null) delay(350L)
        if (!JobsCandidateSessions.isCurrent(session) || session.photoRequestInFlight || session.photoAccessDenied ||
            FirebaseAuth.getInstance().currentUser?.uid != uid) return@LaunchedEffect
        val needed = candidates.map { it.uid }.distinct()
            .filterNot { it in requestedPhotoUids || (session.photoAttempts[it] ?: 0) >= 2 }
            .take(15)
        if (needed.isEmpty()) return@LaunchedEffect
        if (photoWorkState == JobsPhotoWorkState.PAUSED) {
            DirectoryPhotoWork.event("jobs", "authorization_paused_background")
            return@LaunchedEffect
        }
        if (photoWorkState == JobsPhotoWorkState.OFFLINE || !JobsPhotoConnectivity.hasNetwork()) {
            DirectoryPhotoWork.event("jobs", "authorization_skipped_offline")
            return@LaunchedEffect
        }
        session.photoRequestInFlight = true
        requestedPhotoUids = requestedPhotoUids + needed
        needed.forEach { id -> session.photoAttempts[id] = (session.photoAttempts[id] ?: 0) + 1 }
        val requestRevision = photoRefreshRevision
        JobCandidatePhotoRepository.load(needed, mayContinue = {
            photoWorkState == JobsPhotoWorkState.READY && JobsCandidateSessions.isCurrent(session) &&
                requestRevision == session.photoRefreshRevision
        }) { result ->
            if (!JobsCandidateSessions.isCurrent(session) ||
                FirebaseAuth.getInstance().currentUser?.uid != uid ||
                requestRevision != photoRefreshRevision) return@load
            session.photoRequestInFlight = false
            val error = result.errorCode
            if (error == JobCandidatePhotoRepository.OFFLINE_DEFERRED || error == JobCandidatePhotoRepository.PAUSED_DEFERRED) {
                // A skipped transport is not a failed authorization or a consumed retry.
                val unresolved = needed.filterNot { it in result.urls }
                requestedPhotoUids = requestedPhotoUids - unresolved.toSet()
                unresolved.forEach { id ->
                    session.photoAttempts[id] = ((session.photoAttempts[id] ?: 1) - 1).coerceAtLeast(0)
                }
                // Recheck a newer route or already-restored connection; the state guard prevents offline loops.
                session.photoWorkRevision++
                return@load
            }
            if (error in setOf("PERMISSION_DENIED", "UNAUTHENTICATED", "SIGNED_OUT")) {
                session.photoAccessDenied = true
                JobsPhotoMemory.clear()
                JobsPhotoMemory.purgeDisk()
                candidatePhotoUrls = emptyMap()
                // No automatic retry after permission denial; explicit Refresh reauthorizes.
                requestedPhotoUids = candidates.map { it.uid }.toSet()
                photoError = error
                Log.w("KMCJobPhoto", "JOBS_PHOTO_ACCESS_DENIED")
                return@load
            }
            val currentIds = candidates.map { it.uid }.toSet()
            // A successful authorization with no photo withdraws the old reference.
            // A transient error cannot extend any existing authorization lease.
            candidatePhotoUrls = candidatePhotoUrls.filterKeys { it in currentIds && (error != null || it !in needed) } +
                result.urls.filterKeys { it in currentIds && it in needed }
            if (error != null) {
                val unresolved = needed.filterNot { it in result.urls }
                requestedPhotoUids = requestedPhotoUids - unresolved.toSet()
                session.failedPhotoUids.addAll(unresolved)
                photoError = error
            } else {
                session.failedPhotoUids.removeAll(needed.toSet())
            }
            session.failedPhotoUids.removeAll(result.urls.keys)
            if (session.failedPhotoUids.isEmpty() && error == null) photoError = null
            Log.i("KMCJobPhoto", "JOBS_PHOTO_BATCH_DONE requested=${needed.size}, delivered=${result.urls.size}, error=${error ?: "NONE"}")
            session.photoWorkRevision++
        }
    }

    // Refresh only references approaching expiry; retain the old, still-valid
    // image while Firebase authorizes the same Storage generation again.
    LaunchedEffect(session, photoWorkState) {
        if (photoWorkState != JobsPhotoWorkState.READY) return@LaunchedEffect
        while (JobsCandidateSessions.isCurrent(session) && uid.isNotBlank() && photoWorkState == JobsPhotoWorkState.READY) {
            val now = SystemClock.elapsedRealtime()
            if (!session.photoAccessDenied && !session.photoRequestInFlight) {
                val renew = candidatePhotoUrls.filter { (_, raw) ->
                    val issued = JobPhotoReference.parse(raw).issued
                    issued != null && now - issued >= 75_000L
                }.keys.filter { it in requestedPhotoUids }
                if (renew.isNotEmpty()) {
                    requestedPhotoUids = requestedPhotoUids - renew.toSet()
                    renew.forEach { session.photoAttempts[it] = 0 }
                    session.photoWorkRevision++
                }
            }
            delay(10_000L)
        }
    }

    // Prepare a small first-screen set while the user reads the statistics or
    // vacancy tab. The list itself never waits on photo downloads.
    val firstPhotoRefs = remember(candidates, candidatePhotoUrls) {
        candidates.sortedByDescending { it.publicDetails["isOwnProfile"] == "true" }
            .mapNotNull { person -> candidatePhotoUrls[person.uid]?.let { person.uid to it } }
            .take(4)
    }
    val prewarmRevision = photoRefreshRevision
    LaunchedEffect(uid, firstPhotoRefs, prewarmRevision, photoWorkState, prefetchPolicy) {
        if (photoWorkState != JobsPhotoWorkState.READY) return@LaunchedEffect
        photoLifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            if (photoWorkState == JobsPhotoWorkState.READY && uid.isNotBlank() && firstPhotoRefs.isNotEmpty() &&
                JobsCandidateSessions.isCurrent(session) && prewarmRevision == session.photoRefreshRevision &&
                FirebaseAuth.getInstance().currentUser?.uid == uid) {
                if (prefetchPolicy != JobsPrefetchPolicy.Decision.ALLOW) {
                    DirectoryPhotoWork.event("jobs", "prefetch_deferred_${prefetchPolicy.name.lowercase(java.util.Locale.ROOT)}")
                } else {
                    val token = JobsPhotoMemory.ticket(uid)
                    coroutineScope {
                        firstPhotoRefs.forEach { (candidateUid, reference) ->
                            launch {
                                if (prefetchPolicy == JobsPrefetchPolicy.Decision.ALLOW && photoWorkState == JobsPhotoWorkState.READY) {
                                    DirectoryPhotoWork.event("jobs", "prefetch_started")
                                    prewarmJobPhoto(uid, candidateUid, reference, token)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    fun loadCandidates(reset: Boolean, force: Boolean = false) {
        if (uid.isBlank()) {
            candidatesError = "Sign in to view candidates"
            candidatesMore = false
            return
        }
        if (candidatesLoading && !reset) return
        if (!reset && !candidatesMore) return
        if (reset) {
            generation++
            session.startedAt = SystemClock.elapsedRealtime()
            JobsPhotoMemory.resetAuthorization(uid)
            photoRefreshRevision++
            requestedPhotoUids = emptySet()
            session.photoAttempts.clear()
            session.failedPhotoUids.clear()
            session.photoRequestInFlight = false
            session.photoAccessDenied = false
            candidatePhotoUrls = emptyMap()
            // Keep the reviewed row content while refreshing. Live contact/CV
            // and photo access must be confirmed again, never extended by failure.
            candidates = candidates.map { it.withoutLiveJobsAccess() }
            photoError = null
            candidateCursor = null
            candidatesMore = true
        }
        val serial = generation
        val oldCursor = candidateCursor
        // Both cached and live emissions replace the same page, never append twice.
        val preceding = if (reset) emptyList() else candidates
        candidatesLoading = true
        candidatesError = null
        candidatesRepo.load("career", oldCursor, force = force,
            onSettled = {
                if (JobsCandidateSessions.isCurrent(session) && serial == generation && FirebaseAuth.getInstance().currentUser?.uid == uid) {
                    candidatesLoading = false
                    Log.i("KMCJobsPerf", "JOBS_DIRECTORY_SETTLED rows=${candidates.size} elapsedMs=${SystemClock.elapsedRealtime() - session.startedAt}")
                }
            },
            onAccessRevoked = {
                if (JobsCandidateSessions.isCurrent(session) && serial == generation && FirebaseAuth.getInstance().currentUser?.uid == uid) {
                    JobsPhotoMemory.clear()
                    JobsPhotoMemory.purgeDisk()
                    session.startedAt = 0L
                    candidates = emptyList()
                    candidateCursor = null
                    candidatesMore = false
                    session.candidateReadState = null
                    photoRefreshRevision++
                    candidatePhotoUrls = emptyMap()
                    requestedPhotoUids = emptySet()
                    session.photoAttempts.clear()
                    session.failedPhotoUids.clear()
                    session.photoRequestInFlight = false
                    session.photoAccessDenied = true
                }
            },
            onReadState = { state ->
                if (JobsCandidateSessions.isCurrent(session) && serial == generation && FirebaseAuth.getInstance().currentUser?.uid == uid) {
                    session.candidateReadState = state
                }
            }
        ) { page, error ->
            if (serial != generation || FirebaseAuth.getInstance().currentUser?.uid != uid || !JobsCandidateSessions.isCurrent(session)) {
                return@load
            }
            if (page == null) {
                candidatesError = error ?: "Unable to load candidates"
                return@load
            }
            if (candidates.isEmpty() && page.members.isNotEmpty()) {
                Log.i("KMCJobsPerf", "JOBS_FIRST_ROWS elapsedMs=${SystemClock.elapsedRealtime() - session.startedAt}")
            }
            candidates = mergeCandidatePage(preceding, page.members)
            candidateCursor = page.cursor
            candidatesMore = !page.cursor.isNullOrBlank() && page.cursor != oldCursor
        }
    }

    LaunchedEffect(session) {
        if (session.startedAt == 0L && !candidatesLoading) {
            loadCandidates(reset = true, force = true)
        }
    }
    val language = if (isGujarati()) "gu" else "en"
    val listingRows by remember(jobs) { derivedStateOf { jobs.rows.toList() } }
    val listings = remember(listingRows, language) {
        listingRows.filter { it.isPublic() }.map { it.asJobListing(language) }
    }
    val displayedCandidates = remember(candidates, candidatePhotoUrls) {
        candidates.map { person ->
            val url = candidatePhotoUrls[person.uid]
            if (url.isNullOrBlank()) person
            else person.copy(publicDetails = person.publicDetails + ("photoUrl" to url))
        }
    }

    JobsPageUi(
        filters = filters,
        onFiltersChange = { filters = it },
        listings = listings,
        jobsLoading = jobs.loading,
        jobsMore = jobs.more,
        jobsError = jobs.error,
        candidates = displayedCandidates,
        candidatesLoading = candidatesLoading,
        candidatesMore = candidatesMore,
        candidatesError = candidatesError,
        onRefreshJobs = jobs::refresh,
        onLoadMoreJobs = jobs::load,
        onRefreshCandidates = { loadCandidates(reset = true, force = true) },
        onLoadMoreCandidates = { loadCandidates(reset = false) },
        onBack = onBack,
        onHome = onHome,
        onCandidates = {
            // An owner edit can change eligibility, contact and photo. Do not reuse
            // the old snapshot after returning from the editor.
            session.startedAt = 0L
            onCandidates()
        },
        onPublish = onPublish,
        candidatePhotoError = photoError,
        jobsReadState = jobs.readState,
        candidatesReadState = session.candidateReadState
    )
}


/** Short-lived, RAM-only state, including published contacts and authorized photo links.
 * The directory and bitmap caches are not shared between signed-in accounts.
 * A fresh page entry reuses the existing state (including pending requests).
 */
private class JobsCandidateSession(val uid: String) {
    val repository = SpecializedDirectoryRepository()
    var startedAt = 0L
    var candidates by mutableStateOf<List<DirectoryProfile>>(emptyList())
    var candidateCursor by mutableStateOf<String?>(null)
    var candidatesLoading by mutableStateOf(false)
    var candidatesMore by mutableStateOf(true)
    var candidatesError by mutableStateOf<String?>(null)
    var candidateReadState by mutableStateOf<DirectoryReadState?>(null)
    var generation by mutableIntStateOf(0)
    var candidatePhotoUrls by mutableStateOf<Map<String, String>>(emptyMap())
    var requestedPhotoUids by mutableStateOf<Set<String>>(emptySet())
    var photoRefreshRevision by mutableIntStateOf(0)
    var photoError by mutableStateOf<String?>(null)
    var photoWorkRevision by mutableIntStateOf(0)
    var photoRequestInFlight = false
    var photoAccessDenied = false
    val photoAttempts = mutableMapOf<String, Int>()
    val failedPhotoUids = mutableSetOf<String>()
}

// Accessed on the main thread (Compose and Firebase main-thread callbacks).
private object JobsCandidateSessions {
    private const val REUSE_MS = 90_000L
    private const val MAX_WARM_ROWS = 150
    private var active: JobsCandidateSession? = null
    private val auth = FirebaseAuth.getInstance()
    init {
        auth.addAuthStateListener { source ->
            if (active?.uid != source.currentUser?.uid) {
                active = null
                JobsPhotoMemory.clear()
            }
        }
    }
    fun obtain(uid: String): JobsCandidateSession {
        val existing = active
        val age = SystemClock.elapsedRealtime() - (existing?.startedAt ?: 0L)
        if (uid.isNotBlank() && existing?.uid == uid && existing.startedAt != 0L &&
            age in 0..REUSE_MS && existing.candidates.size <= MAX_WARM_ROWS &&
            existing.candidatesError == null) {
            // A transient photo error must not discard already authorized rows or
            // successful photos. Allow one new bounded retry on a fresh visit.
            if (!existing.photoRequestInFlight) {
                existing.failedPhotoUids.forEach { existing.photoAttempts.remove(it) }
            }
            Log.i("KMCJobsPerf", "JOBS_WARM_RETURN rows=${existing.candidates.size} ageMs=$age")
            return existing
        }
        Log.i("KMCJobsPerf", "JOBS_COLD_RETURN")
        return JobsCandidateSession(uid).also { active = it }
    }
    fun isCurrent(session: JobsCandidateSession): Boolean = active === session
}

internal fun PublicRecord.asJobListing(language: String) = JobListing(
    id = id,
    title = BilingualText.fromDocument(fields, "title").display(language)
        .ifBlank { first("title", "jobTitle") },
    company = BilingualText.fromDocument(fields, "company").display(language)
        .ifBlank { first("company", "companyName", "employer") },
    location = listOf(
        BilingualText.fromDocument(fields, "location").display(language)
            .ifBlank { first("location", "cityVillage") },
        text("taluka")
    ).filter(String::isNotBlank).joinToString(", "),
    type = first("type", "jobType", "employmentType"),
    salary = first("salary", "salaryRange"),
    qualification = BilingualText.fromDocument(fields, "qualification").display(language)
        .ifBlank { first("qualification", "education") },
    description = BilingualText.fromDocument(fields, "description").display(language)
        .ifBlank { first("description", "text") },
    contact = first("contact", "contactNumber", "contactMobile", "phone")
)
