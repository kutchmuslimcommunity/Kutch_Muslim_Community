package com.kutchmuslim.enterprise.features.publish

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.kutchmuslim.enterprise.features.shared.*
import com.kutchmuslim.enterprise.core.common.bilingual.BilingualText

/** Moderation display only; backend permission, revisions and decisions are screen-owned. */
@Composable
internal fun PublicationReviewUi(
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
    MemberScreen("Publication Review", "પ્રકાશનની સમીક્ષા", onBack, onHome) {
        Tabs(listOf(bilingual(gu, "Death", "અવસાન"), bilingual(gu, "Jobs", "નોકરી"),
            bilingual(gu, "Events", "કાર્યક્રમો")), tab, onTab)
        if (notice.isNotBlank()) Text(notice, modifier = Modifier.padding(12.dp))
        PublicList(rows, loading, more, error, onRefresh, onMore) { row ->
            Panel {
                Heading(row.localizedFirst(if (gu) "gu" else "en", "title", "nameOfDeceased"))
                Detail(bilingual(gu, "Taluka", "તાલુકો"), row.text("taluka"))
                Detail(bilingual(gu, "Location", "સ્થળ"), row.first("cityVillage", "location"))
                Detail(bilingual(gu, "Date", "તારીખ"), row.text("date"))
                Text(row.localizedText("description", if (gu) "gu" else "en"))
                // Reviewers can inspect the other-language suggestion before approval.
                val translated = BilingualText.fromDocument(row.fields, "description")
                if (translated.counterpart.isNotBlank()) {
                    Detail(bilingual(gu, "Other-language version (review wording)",
                        "બીજી ભાષાનું લખાણ (ચકાસો)"), translated.counterpart)
                }
                if (row.text("kind") == "death") {
                    Detail(bilingual(gu, "Member ID for identity verification", "ઓળખ ચકાસણી માટે સભ્ય ID"),
                        row.text("aadhaar"))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(enabled = !busy, onClick = { onDecision(row, "approve") }) {
                        Text(bilingual(gu, "Approve", "મંજૂર"))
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
internal fun PublicationReviewDecisionUi(
    gu: Boolean,
    row: PublicRecord,
    action: String,
    identityConfirmed: Boolean,
    rejectionReason: String,
    busy: Boolean,
    onIdentityConfirmed: (Boolean) -> Unit,
    onRejectionReason: (String) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val isDeath = row.text("kind") == "death" && action == "approve"
    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = {
            Text(bilingual(gu, if (action == "approve") "Approve publication?" else "Reject publication?",
                if (action == "approve") "પ્રકાશન મંજૂર કરવું?" else "પ્રકાશન નામંજૂર કરવું?"))
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(row.localizedFirst(if (gu) "gu" else "en", "title", "nameOfDeceased"))
                if (isDeath) {
                    Text(bilingual(gu,
                        "Verify the registered member's identity and death evidence outside this app before approving.",
                        "મંજૂરી પહેલાં સભ્યની ઓળખ અને મૃત્યુનો પુરાવો સ્વતંત્ર રીતે ચકાસો."))
                    Row {
                        Checkbox(checked = identityConfirmed, enabled = !busy,
                            onCheckedChange = onIdentityConfirmed)
                        Text(bilingual(gu, "I verified the identity and evidence", "મેં ઓળખ અને પુરાવો ચકાસ્યા છે"))
                    }
                }
                if (action == "reject") {
                    listOf("INCOMPLETE", "UNVERIFIED", "DUPLICATE", "INAPPROPRIATE", "EXPIRED")
                        .forEach { reason ->
                            Row {
                                RadioButton(selected = rejectionReason == reason,
                                    enabled = !busy, onClick = { onRejectionReason(reason) })
                                Text(when (reason) {
                                    "INCOMPLETE" -> bilingual(gu, "Incomplete information", "અધૂરી માહિતી")
                                    "UNVERIFIED" -> bilingual(gu, "Unable to verify", "ચકાસણી થઈ નથી")
                                    "DUPLICATE" -> bilingual(gu, "Duplicate publication", "ડુપ્લિકેટ નોંધ")
                                    "INAPPROPRIATE" -> bilingual(gu, "Inappropriate content", "અયોગ્ય સામગ્રી")
                                    else -> bilingual(gu, "Event expired", "કાર્યક્રમની તારીખ વીતી ગઈ")
                                })
                            }
                        }
                }
            }
        },
        confirmButton = {
            TextButton(enabled = !busy && (!isDeath || identityConfirmed), onClick = onConfirm) {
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
