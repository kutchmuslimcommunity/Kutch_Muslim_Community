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
            bilingual(gu, "Madresa", "મદ્રેસા"),
            bilingual(gu, "Trust", "ટ્રસ્ટ")), tab, onTab)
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
                        if (contact.publicConsent && !contact.verifiedContact)
                            "Public visibility is suspended: your verified account phone no longer matches. Choose Hide phone number to withdraw the old consent."
                        else if (contact.publicConsent) "Institution phone is currently public."
                        else "Institution phone is currently hidden.",
                        if (contact.publicConsent && !contact.verifiedContact)
                            "જાહેર દેખાવ અટકાવ્યો છે: તમારા ચકાસાયેલા ખાતાનો ફોન હવે મેળ ખાતો નથી. અગાઉની સંમતિ પાછી ખેંચવા ફોન નંબર છુપાવો પસંદ કરો."
                        else if (contact.publicConsent) "સંસ્થાનો ફોન હાલમાં જાહેર છે."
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
