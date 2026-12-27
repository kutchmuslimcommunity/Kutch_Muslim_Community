
package com.kutchmuslim.enterprise.features.directory

import androidx.compose.runtime.*
import com.kutchmuslim.enterprise.core.localization.LocalKmcLanguage
import com.kutchmuslim.enterprise.features.matrimonial.KmcMatrimonialScreen

@Composable
fun KmcSpecializedDirectoryScreen(
    type: String,
    onBack: () -> Unit,
    onHome: () -> Unit,
    onEditMatrimonial: () -> Unit = {},
    localOnly: Boolean = false
) {
    if (type == "matrimonial") {
        KmcMatrimonialScreen(
            onBack = onBack,
            onHome = onHome,
            onEditOwn = onEditMatrimonial,
            localOnly = localOnly
        )
        return
    }

    // Career continues using the existing shared directory UI.
    val gu = LocalKmcLanguage.current == "gu"
    fun tr(en: String, guValue: String) =
        if (gu) guValue else en

    val repository = remember(localOnly) { SpecializedDirectoryRepository(localOnly) }
    val contacts = remember { SpecializedContactRepository() }
    val uid = SpecializedDirectoryRepository.signedInUid()

    var contactsOpen by remember(uid) { mutableStateOf(false) }
    var sendingTo by remember(uid) { mutableStateOf<String?>(null) }
    var notice by remember(uid) { mutableStateOf<String?>(null) }

    var members by remember(uid) {
        mutableStateOf<List<DirectoryProfile>>(emptyList())
    }
    var cursor by remember(uid) { mutableStateOf<String?>(null) }
    var busy by remember(uid) { mutableStateOf(false) }
    var loaded by remember(uid) { mutableStateOf(false) }
    var error by remember(uid) { mutableStateOf<String?>(null) }

    var query by remember(uid) { mutableStateOf("") }
    var gender by remember(uid) { mutableStateOf("All") }
    var samaj by remember(uid) { mutableStateOf("") }
    var ageBand by remember(uid) { mutableStateOf("") }
    var marital by remember(uid) { mutableStateOf("") }
    var education by remember(uid) { mutableStateOf("") }
    var filtersOpen by remember(uid) { mutableStateOf(false) }
    var selected by remember(uid) {
        mutableStateOf<DirectoryProfile?>(null)
    }

    var reload by remember(uid) { mutableIntStateOf(0) }
    var generation by remember(uid) { mutableIntStateOf(0) }

    fun load(reset: Boolean) {
        if (uid.isBlank()) {
            loaded = true
            error = tr("Please sign in", "કૃપા કરીને લૉગિન કરો")
            return
        }
        if (busy && !reset) return
        if (!reset && cursor.isNullOrBlank()) return

        if (reset) {
            generation++
            cursor = null
        }
        val serial = generation
        busy = true
        error = null

        repository.load(
            "career",
            if (reset) null else cursor,
            force = reset && reload > 0
        ) { page, problem ->
            if (serial != generation ||
                SpecializedDirectoryRepository.signedInUid() != uid) {
                return@load
            }

            busy = false
            loaded = true
            if (page != null) {
                members = (
                        if (reset) page.members else members + page.members
                        ).distinctBy { it.uid }
                cursor = page.cursor
            } else {
                error = problem ?: "Career directory unavailable"
            }
        }
    }

    LaunchedEffect(uid, reload) {
        load(reset = true)
    }

    val displayed = members.filter { person ->
        person.uid != uid &&
                (samaj.isBlank() || person.samaj.equals(samaj, true)) &&
                (education.isBlank() ||
                        person.education.equals(education, true)) &&
                (query.isBlank() || listOf(
                    person.name, person.surname, person.memberId,
                    person.title, person.location, person.education
                ).any { it.contains(query.trim(), true) })
    }

    SpecializedDirectoryUi(
        type = "career",
        gu = gu,
        currentUid = uid,
        members = members,
        displayed = displayed,
        loaded = loaded,
        busy = busy,
        error = error,
        nextCursor = cursor,
        sendingTo = sendingTo,
        contactNotice = notice,
        query = query,
        gender = gender,
        samaj = samaj,
        ageBand = ageBand,
        marital = marital,
        education = education,
        filtersOpen = filtersOpen,
        selected = selected,
        onBack = onBack,
        onHome = onHome,
        onQuery = { query = it },
        onGender = { gender = it },
        onSamaj = { samaj = it },
        onAgeBand = { ageBand = it },
        onMarital = { marital = it },
        onEducation = { education = it },
        onFiltersOpen = { filtersOpen = it },
        onSelected = { selected = it },
        onContactsOpen = { if (localOnly) notice = tr("Connect to manage contact requests.", "સંપર્ક વિનંતી માટે ઇન્ટરનેટ જોડો.") else contactsOpen = true },
        onClear = {
            query = ""
            gender = "All"
            samaj = ""
            ageBand = ""
            marital = ""
            education = ""
        },
        onRetry = { reload++ },
        onMore = { load(reset = false) },
        onRequestContact = { person ->
            if (localOnly) {
                notice = tr("Connect to request contact.", "સંપર્ક વિનંતી માટે ઇન્ટરનેટ જોડો.")
            } else if (uid.isNotBlank() && person.uid != uid && sendingTo == null) {
                sendingTo = person.uid
                notice = null
                contacts.request("career", person.uid) { problem ->
                    if (SpecializedDirectoryRepository.signedInUid() == uid) {
                        sendingTo = null
                        notice = problem ?: tr(
                            "Contact request sent",
                            "સંપર્ક વિનંતી મોકલાઈ"
                        )
                    }
                }
            }
        }
    )

    if (contactsOpen) {
        SpecializedContactRequestsDialog(
            type = "career",
            gu = gu,
            repository = contacts,
            onDismiss = { contactsOpen = false }
        )
    }
}
