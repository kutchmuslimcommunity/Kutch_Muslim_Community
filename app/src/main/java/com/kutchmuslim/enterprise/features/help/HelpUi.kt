package com.kutchmuslim.enterprise.features.help

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import com.kutchmuslim.enterprise.core.common.bilingual.BilingualText
import com.kutchmuslim.enterprise.features.bilingual.BilingualEntryUi
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.kutchmuslim.enterprise.features.shared.*

/** Presentation only. No Firebase, HTTP, repository calls, or authentication logic. */
@Composable
internal fun HelpPageUi(
    section: KmcHelpSection, tab: Int, backendTab: Int, onTabChange: (Int) -> Unit,
    bloodGroup: String, onBloodGroupChange: (String) -> Unit,
    taluka: String, onTalukaChange: (String) -> Unit, talukaOptions: List<String>,
    records: List<HelpDirectoryItem>, loading: Boolean, more: Boolean, error: String?,
    onRefresh: () -> Unit, onLoadMore: () -> Unit,
    bookingService: HelpDirectoryItem?, bookingBusy: Boolean, bookingDone: Boolean, bookingError: Boolean,
    bookingDraft: AmbulanceRequestDraft, bookingBilingual: Map<String, BilingualText>,
    onBookingValueChange: (String, String) -> Unit,
    onBookingCounterpartChange: (String, String) -> Unit,
    onOpenBooking: (HelpDirectoryItem) -> Unit,
    onCloseBooking: () -> Unit,
    onSubmitBooking: (AmbulanceRequestDraft) -> Unit,
    onBack: () -> Unit, onHome: () -> Unit,
    assistanceCounts: List<String> = listOf("—", "—", "—")
) {
    val gu = isGujarati()
    if (section == KmcHelpSection.ASSISTANCE) {
        AssistanceUi(gu, tab, assistanceCounts, records, loading, more, error,
            onTabChange, onRefresh, onLoadMore, onBack, onHome)
        return
    }
    val headings = when (section) {
        KmcHelpSection.ALL -> "Help" to "મદદ"
        KmcHelpSection.EMERGENCY -> "Emergency" to "કટોકટી"
        KmcHelpSection.ASSISTANCE -> "Assistance" to "સહાય"
    }
    MemberScreen(headings.first, headings.second, onBack, onHome) {
        Tabs(section.categories().map { bilingual(gu, it.en, it.gu) }, tab, onTabChange)
        if (section == KmcHelpSection.EMERGENCY || section == KmcHelpSection.ALL && backendTab <= 1) {
            Panel(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                Heading(bilingual(gu, "Urgent help", "તાત્કાલિક મદદ"))
                Text(bilingual(gu,
                    "For emergencies, call 112 directly. Directory numbers and ambulance booking requests are not guaranteed emergency dispatch.",
                    "કટોકટીમાં સીધો 112 પર કૉલ કરો. યાદીના નંબરો અને એમ્બ્યુલન્સ બુકિંગ વિનંતી દ્વારા તાત્કાલિક સેવા મળવાની ખાતરી નથી."),
                    color = KmcInk)
                PhoneDial("112", bilingual(gu, "Call emergency helpline", "કટોકટી હેલ્પલાઇન પર કૉલ કરો"))
            }
        }
        if (backendTab == 0) {
            Row(Modifier.fillMaxWidth().padding(10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.weight(1f)) {
                    SelectEntry(bilingual(gu, "Blood Group", "બ્લડ ગ્રુપ"), bloodGroup,
                        listOf("", "A+", "A-", "B+", "B-", "AB+", "AB-", "O+", "O-"), onBloodGroupChange)
                }
                Box(Modifier.weight(1f)) {
                    SelectEntry(bilingual(gu, "Taluka", "તાલુકો"), taluka,
                        talukaOptions, onTalukaChange)
                }
            }
        }
        LazyColumn(
            Modifier.fillMaxSize(), contentPadding = PaddingValues(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item("refresh") {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(bilingual(gu, "Approved records loaded: ${records.size}",
                        "લોડ થયેલી મંજૂર નોંધો: ${records.size}"), color = KmcMuted)
                    TextButton(onClick = onRefresh, enabled = !loading) {
                        Text(bilingual(gu, "Refresh", "રિફ્રેશ"), color = KmcBlue)
                    }
                }
            }
            if (error != null) item("error") { PageNotice(error, onRefresh) }
            if (records.isEmpty() && !loading && error == null) item("empty") {
                PageNotice(bilingual(gu, "No approved listings available.", "હાલમાં કોઈ મંજૂર માહિતી ઉપલબ્ધ નથી."))
            }
            items(records, key = { it.id }) { record ->
                when (backendTab) {
                    0 -> Panel {
                        Heading("🩸  " + record.name)
                        Detail(bilingual(gu, "Blood Group", "બ્લડ ગ્રુપ"), record.bloodGroup)
                        Detail(bilingual(gu, "Gender", "લિંગ"), record.gender)
                        Detail(bilingual(gu, "Age", "ઉંમર"), record.age)
                        Detail(bilingual(gu, "Taluka / Village", "તાલુકો / ગામ"), record.location)
                        PhoneDial(record.phone)
                    }
                    1 -> Panel {
                        Heading("🚑  " + record.name)
                        Detail(bilingual(gu, "Location", "સ્થળ"), record.location)
                        Detail(bilingual(gu, "Service", "સેવા"), record.service)
                        PhoneDial(record.phone)
                        OutlinedButton(onClick = { onOpenBooking(record) }) {
                            Text(bilingual(gu, "Request Booking", "બુકિંગ વિનંતી"), color = KmcBlue)
                        }
                    }
                    else -> Panel {
                        Heading((if (backendTab == 2) "🩺" else "⚖️") + "  " + record.name, Modifier.directoryBenchmarkTag("kmc_offline_assistance".takeIf { record.name.isNotBlank() }))
                        Detail(bilingual(gu, "Specialization", "વિશેષતા"), record.specialization)
                        Detail(bilingual(gu, "Organization", "સંસ્થા"), record.organisation)
                        Detail(bilingual(gu, "Location", "સ્થળ"), record.location)
                        Detail(bilingual(gu, "Timings", "સમય"), record.timings)
                        Text(if (record.verified) "✓ " + bilingual(gu, "Verified", "ચકાસાયેલ")
                        else bilingual(gu, "Credentials not verified in this listing", "આ નોંધમાં લાયકાત ચકાસાયેલ નથી"),
                            color = if (record.verified) KmcBlue else KmcMuted)
                        PhoneDial(record.phone)
                    }
                }
            }
            if (loading) item("loading") { LinearProgressIndicator(Modifier.fillMaxWidth(), color = KmcBlue) }
            if (more && !loading) item("more") {
                OutlinedButton(onClick = onLoadMore, modifier = Modifier.fillMaxWidth()) {
                    Text(bilingual(gu, "Load more", "વધુ જુઓ"), color = KmcBlue)
                }
            }
        }
    }
    if (bookingService != null) {
        AmbulanceBookingUi(
            key = bookingService.id,
            busy = bookingBusy, submitted = bookingDone, error = bookingError,
            draft = bookingDraft, bilingualDrafts = bookingBilingual,
            onValueChange = onBookingValueChange,
            onCounterpartChange = onBookingCounterpartChange,
            onClose = onCloseBooking, onSubmit = onSubmitBooking
        )
    }
}

@Composable
private fun AmbulanceBookingUi(
    key: String, busy: Boolean, submitted: Boolean, error: Boolean,
    draft: AmbulanceRequestDraft, bilingualDrafts: Map<String, BilingualText>,
    onValueChange: (String, String) -> Unit, onCounterpartChange: (String, String) -> Unit,
    onClose: () -> Unit, onSubmit: (AmbulanceRequestDraft) -> Unit
) {
    val gu = isGujarati()
    AlertDialog(
        onDismissRequest = { if (!busy) onClose() }, containerColor = KmcWhite,
        title = { Text(bilingual(gu, "Ambulance Request", "એમ્બ્યુલન્સ વિનંતી"), color = KmcInk) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                BilingualEntryUi(
                    bilingual(gu, "Patient Name", "દર્દીનું નામ"), draft.patientName,
                    bilingualDrafts["patientName"], gu, 120,
                    onOriginalChange = { onValueChange("patientName", it) },
                    onCounterpartChange = { onCounterpartChange("patientName", it) })
                EntryField(bilingual(gu, "Contact Mobile", "મોબાઇલ"), draft.mobile,
                    { onValueChange("mobile", it) }, 10, number = true)
                BilingualEntryUi(
                    bilingual(gu, "Pickup Location", "પિકઅપ સ્થળ"), draft.pickupLocation,
                    bilingualDrafts["pickupLocation"], gu, 180,
                    onOriginalChange = { onValueChange("pickupLocation", it) },
                    onCounterpartChange = { onCounterpartChange("pickupLocation", it) })
                BilingualEntryUi(
                    bilingual(gu, "Destination", "પહોંચવાનું સ્થળ"), draft.destination,
                    bilingualDrafts["dropLocation"], gu, 180,
                    onOriginalChange = { onValueChange("dropLocation", it) },
                    onCounterpartChange = { onCounterpartChange("dropLocation", it) })
                EntryField(bilingual(gu, "Date / Time (YYYY-MM-DD HH:mm, IST)", "તારીખ / સમય (YYYY-MM-DD HH:mm, IST)"), draft.requiredDateTime,
                    { onValueChange("requiredDateTime", it) }, 60)
                BilingualEntryUi(
                    bilingual(gu, "Additional Notes", "વધારાની વિગતો"), draft.notes,
                    bilingualDrafts["notes"], gu, 300, multiline = true,
                    onOriginalChange = { onValueChange("notes", it) },
                    onCounterpartChange = { onCounterpartChange("notes", it) })
                Text(bilingual(gu,
                    "This is a request, not confirmed dispatch. In an emergency call local emergency services.",
                    "આ વિનંતી છે, પુષ્ટિ થયેલી સેવા નથી. તાત્કાલિક સ્થિતિમાં સ્થાનિક ઇમરજન્સી સેવાનો સંપર્ક કરો."),
                    color = KmcMuted)
                if (error) Text(bilingual(gu,
                    "Check all required fields or retry your request.", "જરૂરી વિગતો તપાસો અથવા ફરી પ્રયાસ કરો."), color = MaterialTheme.colorScheme.error)
                if (submitted) Text(bilingual(gu,
                    "Request sent; awaiting service confirmation.", "વિનંતી મોકલી; સેવાની પુષ્ટિની રાહ જુઓ."), color = KmcBlue)
            }
        },
        confirmButton = {
            Button(enabled = !busy && !submitted, onClick = { onSubmit(draft) }) {
                Text(bilingual(gu, "Send Request", "વિનંતી મોકલો"), color = KmcWhite)
            }
        },
        dismissButton = {
            TextButton(enabled = !busy, onClick = onClose) {
                Text(bilingual(gu, "Close", "બંધ કરો"), color = KmcBlue)
            }
        }
    )
}
