
package com.kutchmuslim.enterprise.features.emergency.ambulance

import androidx.compose.runtime.*
import androidx.compose.foundation.lazy.LazyListScope
import com.kutchmuslim.enterprise.core.common.bilingual.BilingualText
import com.kutchmuslim.enterprise.features.bilingual.BilingualConversionRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.UUID

internal class AmbulanceScreenState(
    private val verifiedUid: String, val localOnly: Boolean = false
) {
    val repository = AmbulanceRepository(verifiedUid, localOnly)

    var bookingService by mutableStateOf<AmbulanceListing?>(null)
        private set

    var draft by mutableStateOf(AmbulanceDraft())
        private set

    val bilingual = mutableStateMapOf<String, BilingualText>()

    var busy by mutableStateOf(false)
        private set

    var submitted by mutableStateOf(false)
        private set

    var error by mutableStateOf<String?>(null)
        private set

    private var requestId = ""
    private var attempted = false

    fun openBooking(service: AmbulanceListing) {
        if (localOnly || busy) return

        bookingService = service
        draft = AmbulanceDraft()
        bilingual.clear()
        requestId = UUID.randomUUID().toString()
        attempted = false
        busy = false
        submitted = false
        error = null
    }

    fun closeBooking() {
        if (busy) return

        bookingService = null
        draft = AmbulanceDraft()
        bilingual.clear()
        requestId = ""
        attempted = false
        submitted = false
        error = null
    }

    fun update(key: String, value: String) {
        if (busy || submitted) return

        val newDraft = when (key) {
            "patientName" ->
                draft.copy(patientName = value.take(120))

            "mobile" ->
                draft.copy(
                    mobile = value.filter(Char::isDigit).take(10)
                )

            "pickupLocation" ->
                draft.copy(pickupLocation = value.take(180))

            "dropLocation" ->
                draft.copy(destination = value.take(180))

            "requiredDateTime" ->
                draft.copy(requiredDateTime = value.take(60))

            "notes" ->
                draft.copy(notes = value.take(300))

            else -> return
        }

        if (newDraft == draft) return

        if (attempted) {
            requestId = UUID.randomUUID().toString()
            attempted = false
        }

        draft = newDraft
        error = null

        if (key in AmbulancePolicy.bilingualKinds) {
            bilingual[key] = BilingualText.fromInput(
                AmbulancePolicy.canonical(draft, key)
            )
        }
    }

    fun updateCounterpart(key: String, text: String) {
        if (busy || submitted ||
            key !in AmbulancePolicy.bilingualKinds) return

        if (attempted) {
            requestId = UUID.randomUUID().toString()
            attempted = false
        }

        val current = bilingual[key]
            ?: BilingualText.fromInput(
                AmbulancePolicy.canonical(draft, key)
            )

        bilingual[key] = current.withManualCounterpart(text)
        error = null
    }

    fun submit() {
        if (localOnly) return
        val service = bookingService ?: return

        if (busy || submitted) return

        if (!AmbulancePolicy.valid(draft)) {
            error = "Check all required fields, mobile number and date/time."
            return
        }

        busy = true
        attempted = true
        error = null

        val activeId = requestId
        val activeService = service.id

        repository.submitBooking(
            serviceId = service.id,
            requestId = activeId,
            draft = draft,
            bilingual = bilingual.toMap(),
            onSuccess = {
                if (
                    bookingService?.id == activeService &&
                    requestId == activeId
                ) {
                    busy = false
                    submitted = true
                    error = null
                }
            },
            onFailure = { problem ->
                if (
                    bookingService?.id == activeService &&
                    requestId == activeId
                ) {
                    busy = false
                    error = problem
                }
            }
        )
    }
}

@Composable
internal fun rememberAmbulanceScreenState(
    verifiedUid: String, localOnly: Boolean = false
): AmbulanceScreenState {
    val state = remember(verifiedUid) {
        AmbulanceScreenState(verifiedUid, localOnly)
    }

    LaunchedEffect(state.repository) {
        state.repository.load()
    }

    return state
}

@Composable
internal fun AmbulanceScreen(
    state: AmbulanceScreenState,
    gu: Boolean,
    header: LazyListScope.() -> Unit
) {
    val translator = remember {
        BilingualConversionRepository()
    }

    val scope = rememberCoroutineScope()

    val jobs = remember {
        mutableMapOf<String, Job>()
    }

    DisposableEffect(state) {
        onDispose {
            jobs.values.forEach { it.cancel() }
            jobs.clear()
        }
    }

    fun updateField(key: String, text: String) {
        jobs.remove(key)?.cancel()
        state.update(key, text)

        val kind = AmbulancePolicy.bilingualKinds[key] ?: return
        val value = state.bilingual[key] ?: return

        if (
            value.originalText.length < 2 ||
            value.originalText.length > 800 ||
            value.sourceLanguage !in setOf("en", "gu")
        ) return

        jobs[key] = scope.launch {
            delay(650)

            val suggestion = translator.suggest(
                value.originalText,
                kind
            )

            if (state.bilingual[key] == value) {
                state.bilingual[key] =
                    if (suggestion == null) {
                        value.copy(
                            counterpartStatus = "unavailable"
                        )
                    } else {
                        value.withSuggestion(suggestion)
                    }
            }
        }
    }

    AmbulanceDirectoryUi(
        gu = gu,
        header = header,
        records = state.repository.ambulances,
        loading = state.repository.loading,
        error = state.repository.error,
        hasMore = state.repository.hasMore,
        onRefresh = state.repository::refresh,
        onLoadMore = state.repository::load,
        onBooking = state::openBooking
    )

    val service = state.bookingService

    if (service != null) {
        AmbulanceBookingUi(
            gu = gu,
            service = service,
            draft = state.draft,
            translations = state.bilingual,
            busy = state.busy,
            submitted = state.submitted,
            error = state.error,
            onFieldChange = ::updateField,
            onCounterpartChange = { key, text ->
                jobs.remove(key)?.cancel()
                state.updateCounterpart(key, text)
            },
            onSubmit = {
                jobs.values.forEach { it.cancel() }
                jobs.clear()
                state.submit()
            },
            onClose = {
                jobs.values.forEach { it.cancel() }
                jobs.clear()
                state.closeBooking()
            }
        )
    }
}
