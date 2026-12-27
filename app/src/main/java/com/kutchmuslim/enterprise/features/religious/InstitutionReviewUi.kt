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

/** Visual-only reviewer interface: no Firebase, credentials, or business rules. */
@Composable
internal fun InstitutionReviewUi(
    gu: Boolean,
    tab: Int,
    rows: List<PublicRecord>,
    loading: Boolean,
    more: Boolean,
    error: String?,
    notice: String,
    busy: Boolean,
    onTab: (Int) -> Unit,
    onRefresh: () -> Unit,
    onMore: () -> Unit,
    onDecision: (PublicRecord, String) -> Unit,
    onBack: () -> Unit,
    onHome: () -> Unit
) {
    MemberScreen("Institution Review", "સંસ્થાની સમીક્ષા", onBack, onHome) {
        Tabs(listOf(bilingual(gu, "Masjid", "મસ્જિદ"),
            bilingual(gu, "Madresa", "મદ્રેસા"),
            bilingual(gu, "Trust", "ટ્રસ્ટ")), tab, onTab)
        Text(bilingual(gu,
            "Only authorized reviewers can approve changes. Verify institution details independently.",
            "માત્ર અધિકૃત સમીક્ષક ફેરફારો મંજૂર કરી શકે છે. સંસ્થાની વિગતો અલગથી ચકાસો."),
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            color = KmcMuted)
        if (notice.isNotBlank()) Text(notice, modifier = Modifier.padding(horizontal = 12.dp))
        PublicList(rows, loading, more, error, onRefresh, onMore) { row ->
            Panel {
                Heading(row.localizedText("name", if (gu) "gu" else "en")
                    .ifBlank { bilingual(gu, "Name unavailable", "નામ ઉપલબ્ધ નથી") })
                Detail(bilingual(gu, "Change type", "ફેરફારનો પ્રકાર"),
                    if (row.text("institutionId").isBlank())
                        bilingual(gu, "New institution", "નવી સંસ્થા")
                    else bilingual(gu, "Update existing institution", "હાલની સંસ્થામાં સુધારો"))
                Detail(bilingual(gu, "Taluka", "તાલુકો"), row.text("taluka"))
                Detail(bilingual(gu, "Village", "ગામ"),
                    row.localizedText("cityVillage", if (gu) "gu" else "en"))
                Detail(bilingual(gu, "Other-language name", "બીજી ભાષામાં નામ"),
                    row.localizedText("name", if (gu) "en" else "gu"))
                Detail(bilingual(gu, "Waqf registration", "વકફ નોંધણી"), row.text("waqfNo"))
                Detail(bilingual(gu, "Trust registration", "ટ્રસ્ટ નોંધણી"), row.text("registrationNo"))
                if (row.text("contactProvided") == "true" || row.text("emailProvided") == "true") {
                    Text(bilingual(gu,
                        "Private contact information is hidden in this queue.",
                        "ખાનગી સંપર્ક માહિતી આ યાદીમાં છુપાવેલી છે."), color = KmcMuted)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(enabled = !busy, onClick = { onDecision(row, "approve") }) {
                        Text(bilingual(gu, "Review & approve", "ચકાસી મંજૂર કરો"))
                    }
                    OutlinedButton(enabled = !busy, onClick = { onDecision(row, "reject") }) {
                        Text(bilingual(gu, "Reject", "નામંજૂર"))
                    }
                }
            }
        }
    }
}

@Composable
internal fun InstitutionReviewDecisionUi(
    gu: Boolean,
    record: PublicRecord,
    action: String,
    reason: String,
    acknowledged: Boolean,
    busy: Boolean,
    onReason: (String) -> Unit,
    onAcknowledged: (Boolean) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val approve = action == "approve"
    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text(bilingual(gu,
            if (approve) "Approve institution change?" else "Reject institution change?",
            if (approve) "સંસ્થાનો ફેરફાર મંજૂર કરવો?" else "સંસ્થાનો ફેરફાર નામંજૂર કરવો?")) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Text(record.localizedText("name", if (gu) "gu" else "en"))
                Detail(bilingual(gu, "Taluka", "તાલુકો"), record.text("taluka"))
                Detail(bilingual(gu, "Village", "ગામ"),
                    record.localizedText("cityVillage", if (gu) "gu" else "en"))
                Detail(bilingual(gu, "Area", "વિસ્તાર"),
                    record.localizedText("area", if (gu) "gu" else "en"))
                Detail(bilingual(gu, "Imam", "ઇમામ"),
                    record.localizedText("imamName", if (gu) "gu" else "en"))
                Detail(bilingual(gu, "Mutawalli", "મુતવલ્લી"),
                    record.localizedText("mutawalliName", if (gu) "gu" else "en"))
                Detail(bilingual(gu, "Maulana", "મૌલાના"),
                    record.localizedText("maulanaName", if (gu) "gu" else "en"))
                Detail(bilingual(gu, "Courses", "અભ્યાસક્રમ"),
                    record.localizedText("courses", if (gu) "gu" else "en"))
                Detail(bilingual(gu, "Facilities", "સુવિધાઓ"),
                    record.localizedText("facilities", if (gu) "gu" else "en"))
                Detail(bilingual(gu, "Trust registration", "ટ્રસ્ટ નોંધણી"), record.text("registrationNo"))
                Detail(bilingual(gu, "Trust type", "ટ્રસ્ટનો પ્રકાર"),
                    record.localizedText("trustType", if (gu) "gu" else "en"))
                Detail(bilingual(gu, "Chairperson", "પ્રમુખ"),
                    record.localizedText("chairpersonName", if (gu) "gu" else "en"))
                Detail(bilingual(gu, "Secretary", "મંત્રી"),
                    record.localizedText("secretaryName", if (gu) "gu" else "en"))
                Detail(bilingual(gu, "Address", "સરનામું"),
                    record.localizedText("address", if (gu) "gu" else "en"))
                Detail(bilingual(gu, "Services", "સેવાઓ"),
                    record.localizedText("services", if (gu) "gu" else "en"))
                if (record.text("category") == "masjids") {
                    Heading(bilingual(gu, "Proposed Azan / Jamat times", "સૂચિત અઝાન / જમાત સમય"))
                    institutionPrayers.forEach { prayer ->
                        Detail(prayerLabel(prayer, gu),
                            record.text("${prayer}Azan") + " / " + record.text("${prayer}Jamat"))
                    }
                }
                if (!approve) {
                    Text(bilingual(gu, "Reason for rejection", "નામંજૂરીનું કારણ"))
                    listOf(
                        "UNVERIFIED" to bilingual(gu, "Unverified", "અચકાસાયેલ"),
                        "INVALID" to bilingual(gu, "Invalid details", "ખોટી વિગતો"),
                        "DUPLICATE" to bilingual(gu, "Duplicate", "પુનરાવર્તિત નોંધ"),
                        "INAPPROPRIATE" to bilingual(gu, "Inappropriate", "અયોગ્ય")
                    ).forEach { (value, label) ->
                        Row {
                            RadioButton(selected = reason == value, enabled = !busy,
                                onClick = { onReason(value) })
                            Text(label)
                        }
                    }
                }
                Row {
                    Checkbox(checked = acknowledged, enabled = !busy,
                        onCheckedChange = onAcknowledged)
                    Text(bilingual(gu,
                        if (approve) "I verified the submitted information before approval"
                        else "I reviewed the submission before rejection",
                        if (approve) "મેં મંજૂરી પહેલાં રજૂ કરેલી માહિતી ચકાસી છે"
                        else "મેં નામંજૂરી પહેલાં નોંધની સમીક્ષા કરી છે"))
                }
            }
        },
        confirmButton = {
            TextButton(enabled = acknowledged && !busy, onClick = onConfirm) {
                Text(bilingual(gu, "Confirm", "પુષ્ટિ કરો"))
            }
        },
        dismissButton = {
            TextButton(enabled = !busy, onClick = onDismiss) {
                Text(bilingual(gu, "Cancel", "રદ કરો"))
            }
        }
    )
}

@Preview(showBackground = true, name = "Institution review — English")
@Composable
private fun InstitutionReviewEnglishPreview() {
    InstitutionReviewUi(false, 0,
        listOf(PublicRecord("preview-only", mapOf("name" to "Noor Masjid", "taluka" to "Bhuj",
            "cityVillage" to "Madhapar", "category" to "masjids", "revision" to 1))),
        false, false, null, "", false,
        onTab = {}, onRefresh = {}, onMore = {}, onDecision = { _, _ -> },
        onBack = {}, onHome = {})
}

@Preview(showBackground = true, name = "Institution review — Gujarati")
@Composable
private fun InstitutionReviewGujaratiPreview() {
    InstitutionReviewUi(true, 0,
        listOf(PublicRecord("preview-only", mapOf("name" to "નૂર મસ્જિદ", "taluka" to "Bhuj",
            "cityVillage" to "માધાપર", "category" to "masjids", "revision" to 1))),
        false, false, null, "", false,
        onTab = {}, onRefresh = {}, onMore = {}, onDecision = { _, _ -> },
        onBack = {}, onHome = {})
}
