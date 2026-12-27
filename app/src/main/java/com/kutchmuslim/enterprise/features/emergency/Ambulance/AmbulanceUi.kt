
package com.kutchmuslim.enterprise.features.emergency.ambulance

import com.kutchmuslim.enterprise.features.shared.directoryBenchmarkTag

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kutchmuslim.enterprise.core.common.bilingual.BilingualText
import com.kutchmuslim.enterprise.features.bilingual.BilingualEntryUi
import com.kutchmuslim.enterprise.features.shared.EntryField
import com.kutchmuslim.enterprise.features.shared.PhoneDial

private val Blue = Color(0xFF4358B8)
private val Purple = Color(0xFF7047FF)
private val Teal = Color(0xFF087F8C)
private val Ink = Color(0xFF505662)
private val White = Color.White
private val Red = Color(0xFFB42338)

private fun tr(gu: Boolean, en: String, guText: String) =
    if (gu) guText else en

@Composable
internal fun AmbulanceDirectoryUi(
    gu: Boolean,
    header: LazyListScope.() -> Unit,
    records: List<AmbulanceListing>,
    loading: Boolean,
    error: String?,
    hasMore: Boolean,
    onRefresh: () -> Unit,
    onLoadMore: () -> Unit,
    onBooking: (AmbulanceListing) -> Unit
) {
    var query by rememberSaveable { mutableStateOf("") }
    var filterOpen by rememberSaveable { mutableStateOf(false) }
    var draftSearch by rememberSaveable { mutableStateOf("") }

    val filtered = records.filter {
        query.isBlank() ||
                listOf(it.name, it.location, it.type)
                    .any { value -> value.contains(query.trim(), true) }
    }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 22.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)) {
        header()
        item("ambulance_filters") {
            Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                tr(gu, "Ambulance Services", "એમ્બ્યુલન્સ સેવાઓ"),
                modifier = Modifier.weight(1f),
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = Ink
            )

            TextButton(
                onClick = {
                    draftSearch = query
                    filterOpen = !filterOpen
                }
            ) {
                Icon(Icons.Filled.FilterList, null, tint = Blue, modifier = Modifier.size(21.dp))
                Spacer(Modifier.width(7.dp))
                Text(
                    tr(gu, "Filters", "ફિલ્ટર"),
                    color = Blue
                )
            }


        }

        if (filterOpen) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 15.dp),
                color = White,
                shape = RoundedCornerShape(13.dp),
                shadowElevation = 3.dp
            ) {
                Column(
                    modifier = Modifier.padding(13.dp),
                    verticalArrangement = Arrangement.spacedBy(9.dp)
                ) {
                    OutlinedTextField(
                        value = draftSearch,
                        onValueChange = {
                            draftSearch = it.take(80)
                        },
                        label = {
                            Text(
                                tr(
                                    gu,
                                    "Service or location",
                                    "સેવા અથવા સ્થળ"
                                )
                            )
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Text(
                        tr(
                            gu,
                            "Search applies to loaded listings.",
                            "શોધ લોડ થયેલી નોંધો પર લાગુ પડે છે."
                        ),
                        color = Ink,
                        fontSize = 11.sp
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(onClick = {
                            draftSearch = ""
                            query = ""
                            filterOpen = false
                        }) {
                            Text(
                                tr(gu, "Reset", "રીસેટ"),
                                color = Ink
                            )
                        }

                        Button(
                            onClick = {
                                query = draftSearch.trim()
                                filterOpen = false
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Purple
                            )
                        ) {
                            Text(tr(gu, "Apply", "લાગુ કરો"))
                        }
                    }
                }
            }
        }

            }
        }
        items(filtered, key = { it.id }) { listing ->
            Box(Modifier.padding(horizontal = 15.dp)) { AmbulanceListingCard(gu, listing, onBooking) }
        }
        if (loading) item("ambulance_loading") { LinearProgressIndicator(Modifier.fillMaxWidth().padding(horizontal = 15.dp), color = Blue) }
        if (error != null) item("ambulance_error") {
            Column(Modifier.fillMaxWidth().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(error, color = Red, textAlign = TextAlign.Center)
                TextButton(onClick = onRefresh) { Text(tr(gu, "Retry", "ફરી પ્રયાસ કરો"), color = Blue) }
            }
        }
        if (!loading && error == null && filtered.isEmpty()) item("ambulance_empty") {
            Text(tr(gu,"No matching ambulance services found", "મેળ ખાતી એમ્બ્યુલન્સ સેવા મળી નથી"),
                Modifier.fillMaxWidth().padding(20.dp), color = Ink, textAlign = TextAlign.Center)
        }
        if (hasMore && !loading) item("ambulance_more") {
            OutlinedButton(onClick = onLoadMore, modifier = Modifier.fillMaxWidth().padding(horizontal = 15.dp)) {
                Text(tr(gu,"Load More", "વધુ જુઓ"), color = Blue)
            }
        }
    }
}

@Composable
private fun AmbulanceListingCard(
    gu: Boolean,
    listing: AmbulanceListing,
    onBooking: (AmbulanceListing) -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = White,
        shape = RoundedCornerShape(15.dp),
        shadowElevation = 3.dp,
        border = BorderStroke(
            1.dp,
            Teal.copy(alpha = 0.20f)
        )
    ) {
        Column(
            modifier = Modifier.padding(15.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("🚑", fontSize = 30.sp)

                Column(Modifier.weight(1f)) {
                    Text(
                        listing.name.ifBlank {
                            tr(gu, "Ambulance Service", "એમ્બ્યુલન્સ સેવા")
                        },
                        modifier = Modifier.directoryBenchmarkTag("kmc_offline_ambulance".takeIf { listing.name.isNotBlank() }),
                        color = Blue,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp
                    )

                    if (listing.type.isNotBlank()) {
                        Text(
                            listing.type,
                            color = Teal,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            HorizontalDivider(
                color = Teal.copy(alpha = 0.15f)
            )

            if (listing.location.isNotBlank()) {
                Text(
                    "${tr(gu, "Location", "સ્થળ")}: " +
                            listing.location,
                    color = Ink,
                    fontSize = 12.sp
                )
            }

            if (listing.phone.isNotBlank()) {
                PhoneDial(
                    listing.phone,
                    tr(
                        gu,
                        "Call Ambulance",
                        "એમ્બ્યુલન્સને ફોન કરો"
                    )
                )
            }

            OutlinedButton(
                onClick = { onBooking(listing) },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp)
            ) {
                Text(
                    tr(
                        gu,
                        "Request Booking",
                        "બુકિંગ વિનંતી"
                    ),
                    color = Blue,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
internal fun AmbulanceBookingUi(
    gu: Boolean,
    service: AmbulanceListing,
    draft: AmbulanceDraft,
    translations: Map<String, BilingualText>,
    busy: Boolean,
    submitted: Boolean,
    error: String?,
    onFieldChange: (String, String) -> Unit,
    onCounterpartChange: (String, String) -> Unit,
    onSubmit: () -> Unit,
    onClose: () -> Unit
) {
    AlertDialog(
        onDismissRequest = {
            if (!busy) onClose()
        },
        containerColor = White,
        title = {
            Text(
                tr(
                    gu,
                    "Ambulance Request",
                    "એમ્બ્યુલન્સ વિનંતી"
                ),
                color = Blue,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 440.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Text(
                    service.name,
                    color = Ink,
                    fontWeight = FontWeight.SemiBold
                )

                BilingualEntryUi(
                    label = tr(
                        gu,
                        "Patient Name",
                        "દર્દીનું નામ"
                    ),
                    value = draft.patientName,
                    draft = translations["patientName"],
                    gu = gu,
                    maxLength = 120,
                    onOriginalChange = {
                        onFieldChange("patientName", it)
                    },
                    onCounterpartChange = {
                        onCounterpartChange("patientName", it)
                    }
                )

                EntryField(
                    tr(gu, "Mobile", "મોબાઇલ"),
                    draft.mobile,
                    { onFieldChange("mobile", it) },
                    10,
                    number = true
                )

                BilingualEntryUi(
                    label = tr(
                        gu,
                        "Pickup Location",
                        "પિકઅપ સ્થળ"
                    ),
                    value = draft.pickupLocation,
                    draft = translations["pickupLocation"],
                    gu = gu,
                    maxLength = 180,
                    onOriginalChange = {
                        onFieldChange("pickupLocation", it)
                    },
                    onCounterpartChange = {
                        onCounterpartChange("pickupLocation", it)
                    }
                )

                BilingualEntryUi(
                    label = tr(
                        gu,
                        "Destination",
                        "પહોંચવાનું સ્થળ"
                    ),
                    value = draft.destination,
                    draft = translations["dropLocation"],
                    gu = gu,
                    maxLength = 180,
                    onOriginalChange = {
                        onFieldChange("dropLocation", it)
                    },
                    onCounterpartChange = {
                        onCounterpartChange("dropLocation", it)
                    }
                )

                EntryField(
                    tr(
                        gu,
                        "Date / Time (YYYY-MM-DD HH:mm, IST)",
                        "તારીખ / સમય (YYYY-MM-DD HH:mm, IST)"
                    ),
                    draft.requiredDateTime,
                    {
                        onFieldChange("requiredDateTime", it)
                    },
                    60
                )

                BilingualEntryUi(
                    label = tr(
                        gu,
                        "Additional Notes",
                        "વધારાની વિગતો"
                    ),
                    value = draft.notes,
                    draft = translations["notes"],
                    gu = gu,
                    maxLength = 300,
                    multiline = true,
                    onOriginalChange = {
                        onFieldChange("notes", it)
                    },
                    onCounterpartChange = {
                        onCounterpartChange("notes", it)
                    }
                )

                Text(
                    tr(
                        gu,
                        "This is a request, not a confirmed ambulance dispatch.",
                        "આ વિનંતી છે, પુષ્ટિ થયેલી એમ્બ્યુલન્સ સેવા નથી."
                    ),
                    color = Ink,
                    fontSize = 11.sp
                )

                if (error != null) {
                    Text(
                        error,
                        color = Red,
                        fontSize = 12.sp
                    )
                }

                if (submitted) {
                    Text(
                        tr(
                            gu,
                            "Request received by server. Status: Pending.",
                            "સર્વરને વિનંતી મળી. સ્થિતિ: બાકી."
                        ),
                        color = Teal,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onSubmit,
                enabled = !busy && !submitted,
                colors = ButtonDefaults.buttonColors(
                    containerColor = Purple
                )
            ) {
                Text(
                    tr(gu, "Send Request", "વિનંતી મોકલો"),
                    color = White
                )
            }
        },
        dismissButton = {
            TextButton(
                onClick = onClose,
                enabled = !busy
            ) {
                Text(
                    tr(gu, "Close", "બંધ કરો"),
                    color = Blue
                )
            }
        }
    )
}
