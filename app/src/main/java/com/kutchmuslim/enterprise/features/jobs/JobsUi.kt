package com.kutchmuslim.enterprise.features.jobs

import com.kutchmuslim.enterprise.features.shared.directoryBenchmarkTag

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Home
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import com.kutchmuslim.enterprise.features.shared.ObserveDirectoryScroll
import com.kutchmuslim.enterprise.features.shared.DirectoryReadOrigin
import com.kutchmuslim.enterprise.features.shared.DirectoryReadState
import com.kutchmuslim.enterprise.features.shared.measureDirectoryFilter
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kutchmuslim.enterprise.features.directory.DirectoryProfile
import com.kutchmuslim.enterprise.features.shared.bilingual
import com.kutchmuslim.enterprise.features.shared.isGujarati
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val Blue = Color(0xFF4358B8)
private val Navy = Color(0xFF2D3D98)
private val Purple = Color(0xFF6E47FF)
private val Background = Color(0xFFE7F0FC)
private val Ink = Color(0xFF505662)
private val Border = Color(0xFFE2E5ED)
private val ErrorRed = Color(0xFFA92336)

private val candidateFiltersSaver = listSaver<CandidateFilters, String>(
    save = { it.values() }, restore = { CandidateFilters.fromValues(it) }
)

@Composable
internal fun JobsPageUi(
    filters: JobsFilters,
    onFiltersChange: (JobsFilters) -> Unit,
    listings: List<JobListing>,
    jobsLoading: Boolean,
    jobsMore: Boolean,
    jobsError: String?,
    candidates: List<DirectoryProfile>,
    candidatesLoading: Boolean,
    candidatesMore: Boolean,
    candidatesError: String?,
    onRefreshJobs: () -> Unit,
    onLoadMoreJobs: () -> Unit,
    onRefreshCandidates: () -> Unit,
    onLoadMoreCandidates: () -> Unit,
    onBack: () -> Unit,
    onHome: () -> Unit,
    onCandidates: () -> Unit,
    onPublish: () -> Unit,
    candidatePhotoError: String? = null,
    jobsReadState: DirectoryReadState? = null,
    candidatesReadState: DirectoryReadState? = null
) {
    val gu = isGujarati()
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val jobsListState = rememberLazyListState()
    val candidatesListState = rememberLazyListState()
    val listState = if (tab == 0) jobsListState else candidatesListState
    var filtersOpen by rememberSaveable { mutableStateOf(false) }
    var type by rememberSaveable(filters.type) { mutableStateOf(filters.type) }
    var location by rememberSaveable(filters.location) { mutableStateOf(filters.location) }
    var salary by rememberSaveable(filters.salary) { mutableStateOf(filters.salary) }
    var candidateFilters by rememberSaveable(stateSaver = candidateFiltersSaver) { mutableStateOf(CandidateFilters()) }
    var candidateDraft by rememberSaveable(stateSaver = candidateFiltersSaver) { mutableStateOf(CandidateFilters()) }

    var selectedCandidateUid by rememberSaveable { mutableStateOf<String?>(null) }
    val selectedCandidate = remember(candidates, selectedCandidateUid) {
        candidates.firstOrNull { it.uid == selectedCandidateUid }
    }
    BackHandler(enabled = selectedCandidateUid != null) { selectedCandidateUid = null }
    if (selectedCandidateUid != null) {
        if (selectedCandidate != null) {
            JobCandidateProfilePage(selectedCandidate, gu, { selectedCandidateUid = null }, onHome, onCandidates)
        } else {
            Column(Modifier.fillMaxSize().background(Background)) {
                JobsTopBar(gu, { selectedCandidateUid = null }, onHome)
                Empty(bilingual(gu, "Candidate unavailable. Return to Jobs and refresh. [JOBS_PROFILE_UNAVAILABLE]", "ઉમેદવાર ઉપલબ્ધ નથી. નોકરી વિભાગમાં પાછા જઈ રિફ્રેશ કરો. [JOBS_PROFILE_UNAVAILABLE]"))
            }
        }
        return
    }

    val ownCandidate = remember(candidates) {
        candidates.firstOrNull { it.publicDetails["isOwnProfile"] == "true" }
    }
    val preparedFilters = remember(candidateFilters) { PreparedCandidateFilters(candidateFilters) }
    val visibleCandidates = remember(candidates, preparedFilters) {
        measureDirectoryFilter("jobs", candidates.size) {
            candidates.filter { it.publicDetails["isOwnProfile"] != "true" && preparedFilters.accepts(it) }
        }
    }
    ObserveDirectoryScroll("jobs", listState)

    Column(Modifier.fillMaxSize().background(Background)) {
        JobsTopBar(gu, onBack, onHome)
        // Statistics, tabs and filters are ordinary lazy items: none are pinned.
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 22.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item("statistics") {
                Surface(
                    modifier = Modifier.fillMaxWidth().padding(start = 15.dp, end = 15.dp, top = 10.dp),
                    color = Color.White, shape = RoundedCornerShape(16.dp), shadowElevation = 5.dp
                ) {
                    Column(Modifier.padding(horizontal = 17.dp, vertical = 19.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.BarChart, null, tint = Blue, modifier = Modifier.size(27.dp))
                            Spacer(Modifier.width(11.dp))
                            Text(bilingual(gu, "Job Statistics", "નોકરીના આંકડા"),
                                color = Navy, fontWeight = FontWeight.Bold, fontSize = 19.sp)
                        }
                        StatsLine(bilingual(gu, "Jobs loaded", "લોડ થયેલી નોકરીઓ"),
                            if (listings.isEmpty() && (jobsLoading || jobsError != null)) bilingual(gu, "Unknown", "અજ્ઞાત")
                            else "${listings.size}${if (jobsMore) "+" else ""}")
                        StatsLine(bilingual(gu, "Candidates loaded", "લોડ થયેલા ઉમેદવારો"),
                            if (candidates.isEmpty() && (candidatesLoading || candidatesError != null)) bilingual(gu, "Unknown", "અજ્ઞાત")
                            else "${candidates.size}${if (candidatesMore) "+" else ""}")
                    }
                }
            }

            item("tabs") {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(start = 15.dp, end = 15.dp, top = 18.dp)
                        .height(49.dp).clip(RoundedCornerShape(28.dp))
                        .background(Color(0xFFF0F0F0))
                ) {
                    listOf(
                        bilingual(gu, "Looking for Job", "નોકરીની શોધમાં"),
                        bilingual(gu, "Looking for Candidates", "ઉમેદવારોની શોધમાં")
                    ).forEachIndexed { index, title ->
                        Box(
                            modifier = Modifier.weight(1f).fillMaxHeight()
                                .clip(RoundedCornerShape(28.dp))
                                .background(if (tab == index)
                                    Brush.horizontalGradient(listOf(Purple, Color(0xFF754AFF)))
                                    else Brush.horizontalGradient(listOf(Color(0xFFF0F0F0), Color(0xFFF0F0F0))))
                                .clickable {
                                    if (tab != index) {
                                        tab = index
                                        filtersOpen = false
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(title, modifier = Modifier.padding(horizontal = 6.dp),
                                color = if (tab == index) Color.White else Navy,
                                fontWeight = FontWeight.SemiBold, fontSize = 13.sp,
                                maxLines = 2, overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center)
                        }
                    }
                }
            }

            item("filters") {
                Column {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 22.dp),
                        horizontalArrangement = Arrangement.End) {
                        TextButton(
                            onClick = { if (tab == 0) onRefreshJobs() else onRefreshCandidates() },
                            enabled = if (tab == 0) !jobsLoading else !candidatesLoading
                        ) { Text(bilingual(gu, "Refresh", "રીફ્રેશ"), color = Blue) }
                        TextButton(onClick = {
                            if (!filtersOpen && tab == 1) candidateDraft = candidateFilters
                            filtersOpen = !filtersOpen
                        }) {
                            Icon(Icons.Filled.FilterList, null, tint = Blue, modifier = Modifier.size(21.dp))
                            Spacer(Modifier.width(7.dp))
                            Text(bilingual(gu, "Filters", "ફિલ્ટર") +
                                if (tab == 1 && candidateFilters.activeCount > 0) " (${candidateFilters.activeCount})" else "",
                                color = Blue, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                        }
                    }
                    DirectoryReadStatus(
                        state = if (tab == 0) jobsReadState else candidatesReadState,
                        refreshing = if (tab == 0) jobsLoading else candidatesLoading,
                        gu = gu
                    )
                    if (filtersOpen) {
                        Surface(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 15.dp),
                            color = Color.White, shape = RoundedCornerShape(14.dp), shadowElevation = 3.dp
                        ) {
                            Column(Modifier.padding(13.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                                Text(bilingual(gu,
                                    if (tab == 0) "Job Filters" else "Candidate Filters",
                                    if (tab == 0) "નોકરીના ફિલ્ટર" else "ઉમેદવારના ફિલ્ટર"),
                                    color = Navy, fontWeight = FontWeight.Bold)
                                if (tab == 0) {
                                    FilterField(bilingual(gu, "Job Type", "નોકરીનો પ્રકાર"), type) { type = it }
                                    FilterField(bilingual(gu, "Location", "સ્થળ"), location) { location = it }
                                    FilterField(bilingual(gu, "Salary", "પગાર"), salary) { salary = it }
                                } else {
                                    CandidateFilterFields(candidateDraft, gu) { candidateDraft = it }
                                    Text(bilingual(gu, "Searches loaded candidates only. Load more to check additional pages. English/Gujarati catalog terms are supported.",
                                        "ફક્ત લોડ થયેલા ઉમેદવારોમાં શોધ થાય છે. વધુ પાનાં તપાસવા વધુ ઉમેદવારો લોડ કરો. અંગ્રેજી/ગુજરાતી સૂચિના શબ્દો વાપરી શકો છો."), color = Ink, fontSize = 11.sp)
                                }
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                    TextButton(onClick = {
                                        if (tab == 0) {
                                            type = ""; location = ""; salary = ""
                                            onFiltersChange(JobsFilters())
                                        } else {
                                            candidateDraft = CandidateFilters(); candidateFilters = CandidateFilters()
                                        }
                                        filtersOpen = false
                                    }) { Text(bilingual(gu, "Reset", "રીસેટ"), color = Ink) }
                                    Button(onClick = {
                                        if (tab == 0) onFiltersChange(JobsFilters(type.trim(), location.trim(), salary.trim()))
                                        else candidateFilters = CandidateFilters.fromValues(candidateDraft.values())
                                        filtersOpen = false
                                    }, colors = ButtonDefaults.buttonColors(containerColor = Purple),
                                        shape = RoundedCornerShape(10.dp)) {
                                        Text(bilingual(gu, "Apply", "લાગુ કરો"), color = Color.White)
                                    }
                                }
                                HorizontalDivider(color = Border)
                                TextButton(onClick = {
                                    filtersOpen = false
                                    if (tab == 0) onPublish() else onCandidates()
                                }, modifier = Modifier.fillMaxWidth()) {
                                    Text(bilingual(gu,
                                        if (tab == 0) "Post a Job" else "My Career Profile",
                                        if (tab == 0) "નોકરી ઉમેરો" else "મારી કારકિર્દી પ્રોફાઇલ"),
                                        color = Blue, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                }
            }

            if (tab == 0) {
                when {
                    jobsLoading && listings.isEmpty() -> item("job_spinner") { Loading() }
                    jobsError != null && listings.isEmpty() -> item("job_initial_error") { Retry(jobsError, gu, onRefreshJobs) }
                    listings.isEmpty() -> item("job_empty") {
                        Empty(if (jobsMore) bilingual(gu, "No matches on loaded pages. Load more jobs to continue.", "લોડ થયેલા પાનાંમાં મેળ નથી. વધુ નોકરીઓ લોડ કરો.")
                            else bilingual(gu, "No jobs found matching your criteria", "તમારા માપદંડ મુજબ કોઈ નોકરી મળી નથી"))
                    }
                    else -> {
                        items(listings, key = { "job_${it.id}" }, contentType = { "job_listing" }) { job ->
                            Box(Modifier.padding(horizontal = 15.dp)) { VacancyCard(job, gu) }
                        }
                        if (jobsError != null) item("job_error") { Retry(jobsError, gu, onRefreshJobs) }
                        if (jobsLoading) item("job_progress") { Progress() }
                    }
                }
                if (jobsMore && !jobsLoading && jobsError == null) item("job_more") {
                    More(bilingual(gu, "Load More Jobs", "વધુ નોકરીઓ જુઓ"), onLoadMoreJobs)
                }
            } else {
                if (candidatePhotoError != null) item("candidate_photo_error") {
                    Text(bilingual(gu, "Some candidate photos could not load. Refresh to retry.", "કેટલાક ઉમેદવારના ફોટા લોડ થયા નથી. ફરી પ્રયાસ કરવા રીફ્રેશ કરો.") + " [JOBS_PHOTO_$candidatePhotoError]",
                        color = ErrorRed, modifier = Modifier.padding(horizontal = 15.dp), fontSize = 12.sp)
                }
                item("my_career_profile") {
                    Column(Modifier.fillMaxWidth().padding(horizontal = 15.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(bilingual(gu, "My Candidate Profile", "મારી ઉમેદવાર પ્રોફાઇલ"), color = Navy, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                        ownCandidate?.let { CorporateCandidateCard(person = it, gu = gu, onViewProfile = { selectedCandidateUid = it.uid }) }
                        Button(onClick = onCandidates, modifier = Modifier.fillMaxWidth()) {
                            Text(bilingual(gu, "Edit My Career Profile", "મારી કારકિર્દી પ્રોફાઇલ સુધારો"))
                        }
                        if (ownCandidate == null) Text(bilingual(gu, "If you are looking for work, save your Career Profile to appear here.", "નોકરી શોધતા હો તો અહીં દેખાવા કારકિર્દી પ્રોફાઇલ સાચવો."), color = Navy, fontSize = 13.sp)
                    }
                }
                if (candidateFilters.activeCount > 0) item("candidate_match_count") {
                    Text(bilingual(gu, "Matches in loaded candidates: ${visibleCandidates.size} / ${candidates.size - if (ownCandidate != null) 1 else 0}",
                        "લોડ થયેલા ઉમેદવારોમાં મેળ: ${visibleCandidates.size} / ${candidates.size - if (ownCandidate != null) 1 else 0}"),
                        modifier = Modifier.padding(horizontal = 18.dp), color = Navy, fontSize = 13.sp)
                }
                when {
                    candidatesLoading && visibleCandidates.isEmpty() -> item("candidate_spinner") { Loading() }
                    candidatesError != null && visibleCandidates.isEmpty() -> item("candidate_initial_error") {
                        Retry(candidatesError, gu, onRefreshCandidates)
                    }
                    visibleCandidates.isEmpty() -> item("candidate_empty") {
                        Empty(if (candidatesMore) bilingual(gu, "No matches on loaded pages. Load more candidates to continue.",
                            "લોડ થયેલા પાનાંમાં મેળ નથી. વધુ ઉમેદવારો લોડ કરો.")
                        else bilingual(gu, "No matches among the loaded candidates", "લોડ થયેલા ઉમેદવારોમાં કોઈ મેળ નથી"))
                    }
                    else -> {
                        items(visibleCandidates, key = { "candidate_${it.uid}" }, contentType = { "career_candidate" }) { person ->
                            Box(Modifier.padding(horizontal = 15.dp)) {
                                CorporateCandidateCard(person = person, gu = gu, onViewProfile = { selectedCandidateUid = person.uid })
                            }
                        }
                        if (candidatesError != null) item("candidate_error") { Retry(candidatesError, gu, onRefreshCandidates) }
                        if (candidatesLoading) item("candidate_progress") { Progress() }
                    }
                }
                if (candidatesMore && !candidatesLoading && candidatesError == null) item("candidate_more") {
                    More(bilingual(gu, "Load More Candidates", "વધુ ઉમેદવારો જુઓ"), onLoadMoreCandidates)
                }
            }
            item("footer") {
                Text("© 2025 Community Job Portal",
                    modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                    fontSize = 12.sp, color = Color(0xFFA1A1A1), textAlign = TextAlign.Center)
            }
        }
    }
}

@Composable
private fun JobsTopBar(gu: Boolean, onBack: () -> Unit, onHome: () -> Unit) {
    Surface(color = Blue) {
        Row(Modifier.fillMaxWidth().height(76.dp).padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack,
                    bilingual(gu, "Back", "પાછા"), tint = Color.White, modifier = Modifier.size(30.dp))
            }
            Text(bilingual(gu, "Jobs", "નોકરીઓ"), modifier = Modifier.weight(1f),
                color = Color.White, fontWeight = FontWeight.SemiBold,
                fontSize = 20.sp, textAlign = TextAlign.Center)
            IconButton(onClick = onHome, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Filled.Home, bilingual(gu, "Home", "હોમ"),
                    tint = Color.White, modifier = Modifier.size(28.dp))
            }
        }
    }
}

@Composable
private fun DirectoryReadStatus(state: DirectoryReadState?, refreshing: Boolean, gu: Boolean) {
    if (state == null && !refreshing) return
    // Locale.US keeps the saved synchronization time in ASCII digits in both languages.
    val lastSync = remember(state?.savedAtMillis) {
        state?.savedAtMillis?.takeIf { it > 0 }?.let {
            SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.US).format(Date(it))
        }.orEmpty()
    }
    val status = buildList {
        if (state != null) {
            add(if (state.origin == DirectoryReadOrigin.SAVED) bilingual(gu, "Saved content", "સાચવેલી માહિતી")
                else bilingual(gu, "Updated", "અપડેટ થયું"))
            if (lastSync.isNotBlank()) add(bilingual(gu, "Last sync: $lastSync", "છેલ્લું સમન્વયન: $lastSync"))
        }
        if (refreshing) add(bilingual(gu, "Refreshing…", "રીફ્રેશ થઈ રહ્યું છે…"))
    }.joinToString(" · ")
    Text(status, modifier = Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 4.dp),
        color = Ink, fontSize = 11.sp)
}

@Composable
private fun StatsLine(title: String, count: String) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(title, modifier = Modifier.weight(1f), color = Ink,
            fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
        Text(count, color = Ink, fontSize = 15.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun FilterField(label: String, value: String, changed: (String) -> Unit) {
    OutlinedTextField(value = value, onValueChange = { changed(it.take(100)) },
        label = { Text(label) }, modifier = Modifier.fillMaxWidth(), singleLine = true,
        shape = RoundedCornerShape(11.dp))
}

@Composable
private fun CandidateFilterFields(draft: CandidateFilters, gu: Boolean, change: (CandidateFilters) -> Unit) {
    FilterField(bilingual(gu, "Desired role / occupation", "ઇચ્છિત પદ / વ્યવસાય"), draft.role) { change(draft.copy(role = it)) }
    FilterField(bilingual(gu, "Skills", "કુશળતા"), draft.skills) { change(draft.copy(skills = it)) }
    FilterField(bilingual(gu, "Current location", "હાલનું સ્થળ"), draft.location) { change(draft.copy(location = it)) }
    FilterField(bilingual(gu, "Preferred work location", "પસંદગીનું કાર્યસ્થળ"), draft.preferredLocation) { change(draft.copy(preferredLocation = it)) }
    FilterField(bilingual(gu, "Education / qualification", "શિક્ષણ / લાયકાત"), draft.education) { change(draft.copy(education = it)) }
    FilterField(bilingual(gu, "Samaj", "સમાજ"), draft.samaj) { change(draft.copy(samaj = it)) }
    FilterField(bilingual(gu, "Employment type", "રોજગારનો પ્રકાર"), draft.employmentType) { change(draft.copy(employmentType = it)) }
    FilterField(bilingual(gu, "Work mode", "કામ કરવાની રીત"), draft.workMode) { change(draft.copy(workMode = it)) }
    FilterField(bilingual(gu, "Availability", "ઉપલબ્ધતા"), draft.availability) { change(draft.copy(availability = it)) }
    FilterField(bilingual(gu, "Experience (e.g. Fresher)", "અનુભવ (દા.ત. નવો ઉમેદવાર)"), draft.experience) { change(draft.copy(experience = it)) }
}

@Composable
private fun Loading() {
    Box(Modifier.fillMaxWidth().height(150.dp), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(color = Blue)
    }
}

@Composable
private fun Empty(message: String) {
    Box(Modifier.fillMaxWidth().height(140.dp), contentAlignment = Alignment.Center) {
        Text(message, Modifier.padding(horizontal = 25.dp), color = Ink,
            fontSize = 14.sp, textAlign = TextAlign.Center)
    }
}

@Composable
private fun Retry(message: String, gu: Boolean, again: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally) {
        Text(jobsErrorMessage(message, gu), color = ErrorRed, fontSize = 13.sp, textAlign = TextAlign.Center)
        TextButton(onClick = again) { Text(bilingual(gu, "Retry", "ફરી પ્રયાસ કરો"), color = Blue) }
    }
}

@Composable
private fun Progress() {
    LinearProgressIndicator(Modifier.fillMaxWidth().padding(horizontal = 15.dp), color = Blue)
}

@Composable
private fun More(title: String, onClick: () -> Unit) {
    OutlinedButton(onClick = onClick, modifier = Modifier.fillMaxWidth().padding(horizontal = 15.dp)) {
        Text(title, color = Blue)
    }
}

@Composable
private fun VacancyCard(job: JobListing, gu: Boolean) {
    var expanded by rememberSaveable(job.id) { mutableStateOf(false) }
    Surface(modifier = Modifier.fillMaxWidth(), color = Color.White,
        shape = RoundedCornerShape(15.dp), shadowElevation = 3.dp,
        border = BorderStroke(1.dp, Border)) {
        Column(Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(job.title.ifBlank { bilingual(gu, "Job Opening", "નોકરીની તક") },
                modifier = Modifier.directoryBenchmarkTag("kmc_offline_job".takeIf { job.title.isNotBlank() }),
                color = Navy, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            if (job.company.isNotBlank()) Text(job.company, color = Ink,
                fontSize = 13.sp, fontWeight = FontWeight.Medium)
            JobDetail(bilingual(gu, "Location", "સ્થળ"), job.location)
            JobDetail(bilingual(gu, "Salary", "પગાર"), job.salary)
            JobDetail(bilingual(gu, "Job Type", "નોકરીનો પ્રકાર"), job.type)
            // Employer contact is visible without expanding the listing. The
            // backend only includes a phone after the job publisher authorizes it.
            val employerPhone = verifiedDirectoryMobile(job.contact)
            Surface(color = Color(0xFFF2F6FC), shape = RoundedCornerShape(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(bilingual(gu, "Employer Contact", "નોકરીદાતાનો સંપર્ક"), color = Ink, fontSize = 11.sp)
                        Text(
                            employerPhone ?: bilingual(gu, "Not available", "ઉપલબ્ધ નથી"),
                            color = Navy, fontWeight = FontWeight.SemiBold, fontSize = 14.sp
                        )
                    }
                    val context = androidx.compose.ui.platform.LocalContext.current
                    Button(
                        onClick = {
                            employerPhone?.let { number ->
                                runCatching {
                                    context.startActivity(
                                        android.content.Intent(
                                            android.content.Intent.ACTION_DIAL,
                                            android.net.Uri.parse("tel:$number")
                                        )
                                    )
                                }
                            }
                        },
                        enabled = employerPhone != null,
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 9.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF087F75))
                    ) {
                        Icon(androidx.compose.material.icons.Icons.Filled.Call,
                            contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(5.dp))
                        Text(bilingual(gu, "Call Employer", "નોકરીદાતાને ફોન કરો"), fontSize = 12.sp)
                    }
                }
            }
            if (expanded) {
                JobDetail(bilingual(gu, "Qualification", "લાયકાત"), job.qualification)
                if (job.description.isNotBlank()) {
                    Text(job.description, color = Ink, fontSize = 12.sp, lineHeight = 17.sp)
                }
            }
            TextButton(onClick = { expanded = !expanded }) {
                Text(bilingual(gu, if (expanded) "Less Details" else "View Details",
                    if (expanded) "ઓછી વિગત" else "વિગત જુઓ"), color = Blue, fontSize = 13.sp)
            }
        }
    }
}

@Composable
private fun JobDetail(label: String, value: String) {
    if (value.isBlank()) return
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Top) {
        Text("$label:", modifier = Modifier.weight(1f),
            color = Ink, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        Text(value, modifier = Modifier.weight(1.4f),
            color = Ink, fontSize = 12.sp, lineHeight = 16.sp)
    }
}
