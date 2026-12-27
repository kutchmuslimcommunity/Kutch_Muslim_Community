package com.kutchmuslim.enterprise.features.admin

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.tooling.preview.Preview
import com.kutchmuslim.enterprise.features.shared.*

/** Presentational layer only: all mutations require independently authorized Cloud Functions. */
@Composable
internal fun AdminRoleUi(
    gu: Boolean, me: AdminDeskRepository.Assignment,
    visible: List<AdminDeskRepository.Assignment>, memberId: String,
    role: String, level: String, samaj: String, taluka: String, village: String,
    queue: List<AdminRoleRepository.Proposal>, more: Boolean,
    busy: Boolean, loading: Boolean, failure: Boolean, notice: String,
    onMemberId: (String) -> Unit, onRole: (String) -> Unit, onLevel: (String) -> Unit,
    onSamaj: (String) -> Unit, onTaluka: (String) -> Unit, onVillage: (String) -> Unit,
    onGrant: () -> Unit, onRevoke: (AdminDeskRepository.Assignment) -> Unit,
    onRefresh: () -> Unit, onMore: () -> Unit,
    onReview: (AdminRoleRepository.Proposal) -> Unit,
    onBack: () -> Unit, onHome: () -> Unit
) {
    fun t(en: String, guText: String) = bilingual(gu, en, guText)
    val levels = listOf("community", "samaj", "taluka", "village")
        .drop(listOf("community", "samaj", "taluka", "village").indexOf(me.level).coerceAtLeast(0))
    val roles = if (me.role == "master") listOf("master", "admin", "subadmin") else listOf("subadmin")
    MemberScreen("Admin Role Management", "એડમિન ભૂમિકા સંચાલન", onBack, onHome) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Panel {
                Heading(t("Propose appointment", "નિમણૂકની દરખાસ્ત"))
                Text(t("Independent approval and a fresh verified phone OTP are required. Available in isolated staging only.",
                    "અલગ મંજૂરી અને ચકાસેલા ફોન પર નવો OTP જરૂરી છે. ફક્ત અલગ સ્ટેજિંગમાં ઉપલબ્ધ."), color = KmcMuted)
                Detail(t("My role", "મારી ભૂમિકા"), me.role)
                Detail(t("My jurisdiction", "મારું કાર્યક્ષેત્ર"),
                    listOf(me.samaj, me.taluka, me.village).filter(String::isNotBlank)
                        .joinToString(" · ").ifBlank { me.level })
                EntryField(t("Member ID", "સભ્ય નંબર"), memberId, onMemberId, 8, number = true)
                SelectEntry(t("Role", "ભૂમિકા"), role, roles, onRole)
                SelectEntry(t("Jurisdiction level", "કાર્યક્ષેત્રનું સ્તર"), level, levels, onLevel)
                if (level != "community") EntryField(t("Samaj", "સમાજ"), samaj, onSamaj, 100)
                if (level in setOf("taluka", "village")) EntryField(t("Taluka", "તાલુકો"), taluka, onTaluka, 100)
                if (level == "village") EntryField(t("City / Village", "શહેર / ગામ"), village, onVillage, 100)
                Button(onClick = onGrant, enabled = !busy && memberId.length == 8 && memberId != "10527658") {
                    Text(t("Request appointment", "નિમણૂક માંગો"))
                }
            }
            if (notice.isNotBlank()) Text(notice, color = KmcMuted)
            Panel {
                Heading(t("Pending approvals", "બાકી મંજૂરીઓ"))
                Text(t("You cannot approve your own request.", "પોતાની દરખાસ્ત જાતે મંજૂર કરી શકાતી નથી."),
                    color = KmcMuted)
                OutlinedButton(onClick = onRefresh, enabled = !loading && !busy) {
                    Text(t("Refresh", "રિફ્રેશ"))
                }
                if (loading) LinearProgressIndicator(Modifier.fillMaxWidth())
                if (failure) Text(t("Could not load approvals", "મંજૂરીઓ લાવી શક્યા નથી"),
                    color = MaterialTheme.colorScheme.error)
                if (!loading && queue.isEmpty()) Text(t("No pending requests in your scope", "વિસ્તારમાં બાકી દરખાસ્ત નથી"))
                queue.forEach { proposal ->
                    Panel {
                        Detail(t("Action", "કાર્ય"), proposal.kind)
                        Detail(t("Member ID", "સભ્ય નંબર"), proposal.memberId)
                        Detail(t("Role", "ભૂમિકા"), proposal.role)
                        Detail(t("Scope", "વિસ્તાર"), listOf(proposal.samaj, proposal.taluka, proposal.village)
                            .filter(String::isNotBlank).joinToString(" · ").ifBlank { proposal.level })
                        OutlinedButton(onClick = { onReview(proposal) }, enabled = !busy) {
                            Text(t("Review", "સમીક્ષા"))
                        }
                    }
                }
                if (more) OutlinedButton(onClick = onMore, enabled = !loading && !busy) {
                    Text(t("Load more", "વધુ લોડ કરો"))
                }
            }
            Panel {
                Heading(t("Request revocation", "ભૂમિકા રદ કરવાની દરખાસ્ત"))
                Text(t("Each revocation requires a second approver.", "ભૂમિકા રદ કરવા અલગ મંજૂરી જરૂરી છે."),
                    color = KmcMuted)
                visible.filter { !it.protectedFounder && it.memberId != me.memberId &&
                    (me.role == "master" || it.role == "subadmin") }.forEach { target ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("${target.memberId} · ${target.role}", Modifier.weight(1f))
                        TextButton(onClick = { onRevoke(target) }, enabled = !busy) {
                            Text(t("Request", "માંગ"))
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun AdminRoleDecisionUi(gu: Boolean, proposal: AdminRoleRepository.Proposal,
    busy: Boolean, onDismiss: () -> Unit, onDecide: (Boolean) -> Unit
) {
    var verified by remember(proposal.requestId) { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text(bilingual(gu, "Review administration change", "એડમિન ફેરફાર તપાસો")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("${proposal.kind} · ${proposal.memberId} · ${proposal.role}")
                Text("${proposal.level} / ${proposal.samaj} / ${proposal.taluka} / ${proposal.village}")
                Row {
                    Checkbox(checked = verified, enabled = !busy, onCheckedChange = { verified = it })
                    Text(bilingual(gu, "I independently verified this member and their jurisdiction.",
                        "મેં આ સભ્ય અને તેના કાર્યક્ષેત્રની સ્વતંત્ર ચકાસણી કરી છે."))
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onDecide(true) }, enabled = verified && !busy) {
                Text(bilingual(gu, "Approve", "મંજૂર"))
            }
        },
        dismissButton = {
            Row {
                TextButton(onClick = { onDecide(false) }, enabled = verified && !busy) {
                    Text(bilingual(gu, "Reject", "નામંજૂર"))
                }
                TextButton(onClick = onDismiss, enabled = !busy) {
                    Text(bilingual(gu, "Cancel", "રદ"))
                }
            }
        }
    )
}

@Preview(showBackground = true, name = "Admin roles English")
@Composable
private fun AdminRoleEnglishPreview() {
    val me = AdminDeskRepository.Assignment("12345678", "admin", "taluka", "A", "Bhuj", "", false)
    AdminRoleUi(false, me, emptyList(), "", "subadmin", "taluka", "A", "Bhuj", "",
        emptyList(), false, false, false, false, "", {}, {}, {}, {}, {}, {},
        {}, {}, {}, {}, {}, {}, {})
}

@Preview(showBackground = true, name = "Admin roles Gujarati")
@Composable
private fun AdminRoleGujaratiPreview() {
    val me = AdminDeskRepository.Assignment("12345678", "admin", "taluka", "A", "Bhuj", "", false)
    AdminRoleUi(true, me, emptyList(), "", "subadmin", "taluka", "A", "Bhuj", "",
        emptyList(), false, false, false, false, "", {}, {}, {}, {}, {}, {},
        {}, {}, {}, {}, {}, {}, {})
}
