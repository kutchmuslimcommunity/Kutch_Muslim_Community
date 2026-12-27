
package com.kutchmuslim.enterprise.features.help

import androidx.compose.runtime.*
import com.kutchmuslim.enterprise.core.common.bilingual.BilingualText
import com.kutchmuslim.enterprise.features.bilingual.BilingualConversionRepository
import com.kutchmuslim.enterprise.features.emergency.KmcEmergencyScreen
import com.kutchmuslim.enterprise.features.registration.RegistrationCatalog
import com.kutchmuslim.enterprise.features.shared.CallablePages
import com.kutchmuslim.enterprise.features.shared.isGujarati
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun KmcHelpScreen(
    verifiedUid: String,
    onBack: () -> Unit,
    onHome: () -> Unit,
    section: KmcHelpSection = KmcHelpSection.ALL,
    localOnly: Boolean = false
) {
    key(verifiedUid, section) {
        if (section == KmcHelpSection.EMERGENCY) {
            // Emergency is now an independent feature.
            KmcEmergencyScreen(
                verifiedUid = verifiedUid,
                onBack = onBack,
                onHome = onHome, localOnly = localOnly
            )
        } else {
            HelpScreenContent(
                verifiedUid = verifiedUid,
                onBack = onBack,
                onHome = onHome,
                section = section, localOnly = localOnly
            )
        }
    }
}

@Composable
private fun HelpScreenContent(
    verifiedUid: String,
    onBack: () -> Unit,
    onHome: () -> Unit,
    section: KmcHelpSection, localOnly: Boolean
) {
    val language = if (isGujarati()) "gu" else "en"
    val categories = remember(section) {
        section.categories()
    }

    var tab by remember(section) {
        mutableIntStateOf(0)
    }

    val backendTab = categories[tab].serverTab

    var bloodGroup by remember {
        mutableStateOf("")
    }

    var taluka by remember {
        mutableStateOf("")
    }

    val donors = remember(bloodGroup, taluka) {
        CallablePages(
            "listCommunityPublicListingsV2",
            {
                buildMap<String, Any> {
                    put("category", "blood")

                    if (bloodGroup.isNotBlank()) {
                        put("bloodGroup", bloodGroup)
                    }

                    if (taluka.isNotBlank()) {
                        put("taluka", taluka)
                    }
                }
            }, localOnly = localOnly
        )
    }

    val ambulances = remember {
        CallablePages(
            "listCommunityPublicListingsV2",
            { mapOf("category" to "ambulance") }, localOnly = localOnly
        )
    }

    val doctors = remember {
        CallablePages(
            "listCommunityPublicListingsV2",
            { mapOf("category" to "doctor") }, localOnly = localOnly
        )
    }

    val lawyers = remember {
        CallablePages(
            "listCommunityPublicListingsV2",
            { mapOf("category" to "lawyer") }, localOnly = localOnly
        )
    }

    val legal = remember {
        CallablePages(
            "listCommunityPublicListingsV2",
            { mapOf("category" to "legal") }, localOnly = localOnly
        )
    }

    val repository = remember {
        HelpRepository()
    }

    var bookingService by remember {
        mutableStateOf<HelpDirectoryItem?>(null)
    }

    var bookingBusy by remember {
        mutableStateOf(false)
    }

    var bookingDone by remember {
        mutableStateOf(false)
    }

    var bookingError by remember {
        mutableStateOf(false)
    }

    var bookingRequestId by remember {
        mutableStateOf("")
    }

    var bookingDraft by remember {
        mutableStateOf(AmbulanceRequestDraft())
    }

    val bookingBilingual = remember {
        mutableStateMapOf<String, BilingualText>()
    }

    val translator = remember {
        BilingualConversionRepository()
    }

    val conversionScope = rememberCoroutineScope()

    val translationJobs = remember {
        mutableMapOf<String, Job>()
    }

    DisposableEffect(Unit) {
        onDispose {
            translationJobs.values.forEach { it.cancel() }
            translationJobs.clear()
        }
    }

    fun changeBooking(key: String, text: String) {
        bookingDraft = when (key) {
            "patientName" ->
                bookingDraft.copy(patientName = text)

            "mobile" ->
                bookingDraft.copy(mobile = text)

            "pickupLocation" ->
                bookingDraft.copy(pickupLocation = text)

            "dropLocation" ->
                bookingDraft.copy(destination = text)

            "requiredDateTime" ->
                bookingDraft.copy(requiredDateTime = text)

            "notes" ->
                bookingDraft.copy(notes = text)

            else -> bookingDraft
        }

        translationJobs.remove(key)?.cancel()

        val kind = AmbulanceBilingualPolicy.kinds[key] ?: return
        val next = BilingualText.fromInput(text)

        bookingBilingual[key] = next

        if (
            next.originalText.length < 2 ||
            next.originalText.length > 800 ||
            next.sourceLanguage !in setOf("en", "gu")
        ) return

        translationJobs[key] = conversionScope.launch {
            delay(650)

            val suggestion = translator.suggest(
                next.originalText,
                kind
            )

            if (bookingBilingual[key] == next) {
                bookingBilingual[key] =
                    if (suggestion == null) {
                        next.copy(
                            counterpartStatus = "unavailable"
                        )
                    } else {
                        next.withSuggestion(suggestion)
                    }
            }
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
        section = section,
        tab = tab,
        backendTab = backendTab,
        onTabChange = { tab = it },
        bloodGroup = bloodGroup,
        onBloodGroupChange = { bloodGroup = it },
        taluka = taluka,
        onTalukaChange = { taluka = it },
        talukaOptions = listOf("") +
                RegistrationCatalog.taluka.map { it.id },
        records = page.rows.map {
            it.asHelpDirectoryItem(
                backendTab,
                language
            )
        },
        loading = page.loading,
        more = page.more,
        error = page.error,
        onRefresh = page::refresh,
        onLoadMore = page::load,
        bookingService = bookingService,
        bookingBusy = bookingBusy,
        bookingDraft = bookingDraft,
        bookingBilingual = bookingBilingual,
        bookingDone = bookingDone,
        bookingError = bookingError,
        onBookingValueChange = ::changeBooking,
        onBookingCounterpartChange = { field, text ->
            translationJobs.remove(field)?.cancel()

            val current = bookingBilingual[field]
                ?: BilingualText.fromInput(
                    AmbulanceBilingualPolicy.canonical(
                        bookingDraft,
                        field
                    )
                )

            bookingBilingual[field] =
                current.withManualCounterpart(text)
        },
        onOpenBooking = booking@{ service ->
            if (localOnly) return@booking
            resetBooking()
            bookingService = service
            bookingRequestId = repository.newRequestId()
            bookingBusy = false
            bookingDone = false
            bookingError = false
        },
        onCloseBooking = {
            bookingService = null
            resetBooking()
        },
        onSubmitBooking = { draft ->
            val service = bookingService

            if (
                !localOnly && !bookingBusy &&
                !bookingDone &&
                service != null &&
                HelpRequestPolicy.valid(draft)
            ) {
                bookingBusy = true
                bookingError = false

                repository.requestAmbulance(
                    verifiedUid = verifiedUid,
                    serviceId = service.id,
                    draft = draft,
                    bilingualDrafts = bookingBilingual.toMap(),
                    requestId = bookingRequestId,
                    onSuccess = {
                        bookingBusy = false
                        bookingDone = true
                    },
                    onFailure = {
                        bookingBusy = false
                        bookingError = true
                    }
                )
            } else if (!HelpRequestPolicy.valid(draft)) {
                bookingError = true
            }
        },
        onBack = onBack,
        onHome = onHome,
        // Display already-loaded counts only; do not trigger extra requests.
        assistanceCounts = if (section == KmcHelpSection.ASSISTANCE) {
            listOf(doctors, lawyers, legal).map { listing ->
                if (listing.rows.isEmpty() && (listing.more || listing.error != null)) "—"
                else listing.rows.size.toString() + if (listing.more) "+" else ""
            }
        } else listOf("—", "—", "—")
    )
}
