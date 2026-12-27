package com.kutchmuslim.enterprise.features.profile

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/** Shared form shell; each independent specialized screen supplies a fixed type. */
@Composable
internal fun MemberProfileController.SpecializedProfilePageUi(
    type: String,
    extraContent: @Composable (Map<String, Any?>) -> Unit = {}
) {
    val category = categories.firstOrNull {
        it.id == type
    }
    if (category != null) {
        val record = specialDocuments[category.id]
        val issue = if (type == "career") careerReadIssue else null
        if (issue != null) {
            val detail = when (issue) {
                CareerReadIssue.TIMEOUT -> label("Career details could not be confirmed in time. Check your connection and retry.", "કારકિર્દીની વિગતો સમયસર મળી નથી. ઇન્ટરનેટ તપાસીને ફરી પ્રયત્ન કરો.")
                CareerReadIssue.ACCESS_DENIED -> label("The server denied access to Career details. Check account permissions.", "સર્વરે કારકિર્દીની વિગતોની પરવાનગી નકારી છે. એકાઉન્ટની પરવાનગી તપાસો.")
                CareerReadIssue.SIGN_IN -> label("Sign in again to load Career details.", "કારકિર્દીની વિગતો માટે ફરી લૉગિન કરો.")
                CareerReadIssue.UNAVAILABLE -> label("Career service is temporarily unavailable. Retry when connected.", "કારકિર્દીની સેવા અત્યારે ઉપલબ્ધ નથી. જોડાણ થયા પછી ફરી પ્રયત્ન કરો.")
                CareerReadIssue.READ_FAILED -> label("Career details could not be read. Retry or report the code.", "કારકિર્દીની વિગતો વાંચી શકાઈ નથી. ફરી પ્રયત્ન કરો અથવા કોડ જણાવો.")
            }
            Section(label("Career loading issue", "કારકિર્દીની વિગતો લોડ કરવાની સમસ્યા")) {
                Text("$detail [${issue.diagnosticCode}]", color = ErrorRed)
                if (record != null) Text(label("Showing previously loaded details.", "પહેલાં લોડ કરેલી વિગતો દેખાય છે."), color = Muted)
                OutlinedButton(onClick = { specialReloadNonce++ }) {
                    Text(label("Retry", "ફરી પ્રયત્ન કરો"), color = Blue)
                }
            }
        }
        if (record == null && issue == null) {
            Section(label("Loading details", "વિગતો લોડ થઈ રહી છે")) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                OutlinedButton(onClick = {
                    specialReloadNonce++
                }) {
                    Text(label("Retry", "ફરી પ્રયત્ન કરો"), color = Blue)
                }
            }
        } else if (record != null) {
            SpecializedProfileContent(
                type = category.id,
                title = if (gu) category.gu else category.en,
                gu = gu,
                editing = editing,
                member = profile.toMutableMap().apply {
                    if (editing) {
                        draft.forEach { (key, value) -> this[key] = value }
                    }
                },
                saved = if (type == "career" && !editing) pendingCareerDisplay(record, pendingMainSave) else record,
                draft = if (type == "career" && !editing) emptyMap() else specialDraft,
                uid = verifiedUid,
                memberId = profile.str("memberId"),
                primaryPhoto = avatar,
                recordsDraft = structuredDraft,
                bilingualDraft = bilingualDraft,
                onBilingualCounterpartChange = { key, value -> changeSpecialCounterpart(type, record, key, value) },
                onRecordsChange = { key, records -> changeSpecialRecords(type, key, records) },
                onAttachmentSaved = { refreshed -> refreshSpecialAttachment(type, refreshed) },
                onChange = { key, value -> changeSpecialField(type, record, key, value) }
            )
            extraContent(record)
        }
    }
}
