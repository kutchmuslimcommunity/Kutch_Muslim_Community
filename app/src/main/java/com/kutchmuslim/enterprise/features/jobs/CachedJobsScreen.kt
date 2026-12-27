package com.kutchmuslim.enterprise.features.jobs

import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import com.google.firebase.auth.FirebaseAuth
import com.kutchmuslim.enterprise.features.directory.DirectoryProfile
import com.kutchmuslim.enterprise.features.directory.SpecializedDirectoryRepository
import com.kutchmuslim.enterprise.features.shared.CallablePages
import com.kutchmuslim.enterprise.features.shared.DirectoryReadState
import com.kutchmuslim.enterprise.features.shared.isGujarati

/** Reuses approved Jobs UI without live RAM contact/photo sessions. */
@Composable
internal fun CachedJobsScreen(onBack: () -> Unit, onHome: () -> Unit,
    onCandidates: () -> Unit, onPublish: () -> Unit) {
    val uid = FirebaseAuth.getInstance().currentUser?.uid.orEmpty()
    var filters by rememberSaveable(uid, stateSaver = jobsFiltersSaver) { mutableStateOf(JobsFilters()) }
    val jobs = remember(uid, filters) { CallablePages("listCommunityPublicListingsV2", {
        buildMap<String, Any> {
            put("category", "job")
            if (filters.type.isNotBlank()) put("type", filters.type)
            if (filters.location.isNotBlank()) put("location", filters.location)
            if (filters.salary.isNotBlank()) put("salary", filters.salary)
        }
    }, localOnly = true, isCurrent = { uid.isNotBlank() && FirebaseAuth.getInstance().currentUser?.uid == uid }) }
    LaunchedEffect(jobs) { jobs.load() }
    val repo = remember(uid) { SpecializedDirectoryRepository(localOnly = true) }
    var rows by remember(uid) { mutableStateOf<List<DirectoryProfile>>(emptyList()) }
    var cursor by remember(uid) { mutableStateOf<String?>(null) }
    var loading by remember(uid) { mutableStateOf(false) }
    var error by remember(uid) { mutableStateOf<String?>(null) }
    var candidateReadState by remember(uid) { mutableStateOf<DirectoryReadState?>(null) }
    var generation by remember(uid) { mutableIntStateOf(0) }
    fun load(reset: Boolean) {
        if (FirebaseAuth.getInstance().currentUser?.uid != uid) return
        if (!reset && (loading || cursor == null)) return
        val request = ++generation
        val previous = if (reset) null else cursor
        val prior = if (reset) emptyList() else rows
        loading = true
        error = null
        // Keep the visible page during refresh; only a successful replacement changes rows.
        repo.load("career", previous, onSettled = {
            if (request == generation && FirebaseAuth.getInstance().currentUser?.uid == uid) loading = false
        }, onAccessRevoked = {
            if (request == generation && FirebaseAuth.getInstance().currentUser?.uid == uid) {
                rows = emptyList()
                cursor = null
                candidateReadState = null
            }
        }, onReadState = { state ->
            if (request == generation && FirebaseAuth.getInstance().currentUser?.uid == uid) candidateReadState = state
        }) { page, problem ->
            if (request == generation && FirebaseAuth.getInstance().currentUser?.uid == uid) {
                if (page == null) error = problem
                else {
                    rows = mergeCandidatePage(prior, page.members)
                    cursor = page.cursor?.takeIf { it != previous }
                }
            }
        }
    }
    DisposableEffect(uid, repo) { onDispose { generation++ } }
    LaunchedEffect(uid, repo) { load(true) }
    val language = if (isGujarati()) "gu" else "en"
    val listings = remember(jobs.rows.toList(), language) {
        jobs.rows.filter { it.isPublic() }.map { it.asJobListing(language) }
    }
    JobsPageUi(filters, { filters = it }, listings,
        jobs.loading, jobs.more, jobs.error, rows, loading, cursor != null, error,
        jobs::refresh, jobs::load, { load(true) }, { load(false) }, onBack, onHome, onCandidates, onPublish,
        jobsReadState = jobs.readState, candidatesReadState = candidateReadState)
}
