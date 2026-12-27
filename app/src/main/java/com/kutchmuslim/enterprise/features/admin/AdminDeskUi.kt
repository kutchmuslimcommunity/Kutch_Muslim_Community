package com.kutchmuslim.enterprise.features.admin

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.kutchmuslim.enterprise.features.shared.*

/** Scoped administrator directory; filtering affects only already fetched assignments. */
@Composable
internal fun AdminDeskUi(
    gu: Boolean,
    scope: AdminDeskRepository.Assignment?,
    rows: List<AdminDeskRepository.Assignment>,
    loading: Boolean,
    error: Boolean,
    hasLoaded: Boolean,
    hasMore: Boolean,
    onReload: () -> Unit,
    onMore: () -> Unit,
    onManage: () -> Unit,
    onBack: () -> Unit,
    onHome: () -> Unit
) {
    var query by rememberSaveable { mutableStateOf("") }
    var roleFilter by rememberSaveable { mutableStateOf("all") }
    fun role(value: String): String = when (value) {
        "master" -> bilingual(gu, "Master Admin", "માસ્ટર એડમિન")
        "admin" -> bilingual(gu, "Admin", "એડમિન")
        else -> bilingual(gu, "Sub-admin", "સબ-એડમિન")
    }
    fun location(value: AdminDeskRepository.Assignment): String {
        val places = listOf(value.samaj, value.taluka, value.village).filter(String::isNotBlank)
        return if (places.isEmpty()) bilingual(gu, "Whole community", "સમગ્ર સમાજ")
        else places.joinToString(" · ")
    }
    val shown = rows.filter {
        (roleFilter == "all" || it.role == roleFilter) &&
            (query.isBlank() || it.memberId.contains(query) ||
                location(it).contains(query.trim(), ignoreCase = true))
    }
    MemberScreen("Admin Desk", "એડમિન ડેસ્ક", onBack, onHome) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item("authority") {
                Panel {
                    Heading(bilingual(gu, "My administrative authority", "મારો વહીવટી અધિકાર"))
                    if (scope == null && !loading && !error) Text(bilingual(gu,
                        "Your role is not yet available. Refresh to verify your authorization.",
                        "તમારી ભૂમિકા હજી ઉપલબ્ધ નથી. અધિકાર તપાસવા ફરી લોડ કરો."), color = KmcMuted)
                    if (scope != null) {
                        Detail(bilingual(gu, "Role", "ભૂમિકા"), role(scope.role))
                        Detail(bilingual(gu, "Jurisdiction", "કાર્યક્ષેત્ર"), location(scope))
                        if (scope.protectedFounder) Text(bilingual(gu,
                            "Founder & Owner · permanently protected",
                            "સ્થાપક અને માલિક · કાયમી સુરક્ષિત"), color = KmcBlue)
                        if (scope.role != "subadmin") {
                            ActionButton(bilingual(gu, "Appointments and approvals", "નિમણૂક અને મંજૂરીઓ"),
                                onManage, enabled = !loading)
                        }
                    }
                    Text(bilingual(gu,
                        "Appointments and revocations require server authorization, OTP and an independent approver.",
                        "નિમણૂક અને ભૂમિકા રદ કરવા સર્વરની મંજૂરી, OTP તથા અલગ મંજૂરીકર્તા જરૂરી છે."), color = KmcMuted)
                    OutlinedButton(onClick = onReload, enabled = !loading,
                        modifier = Modifier.fillMaxWidth()) {
                        Text(bilingual(gu, "Refresh permissions", "અધિકાર ફરી તપાસો"))
                    }
                }
            }
            item("search") {
                Panel {
                    Heading(bilingual(gu, "Assignments within my scope", "મારા કાર્યક્ષેત્રની નિમણૂકો"))
                    EntryField(bilingual(gu, "Find loaded Member ID or place", "લોડ થયેલ સભ્ય નંબર અથવા સ્થળ શોધો"),
                        query, { query = it }, max = 100)
                    SelectEntry(bilingual(gu, "Role filter", "ભૂમિકા ફિલ્ટર"), roleFilter,
                        listOf("all", "master", "admin", "subadmin")) { roleFilter = it }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(bilingual(gu, "Visible: ${shown.size} / ${rows.size} fetched",
                            "દેખાય છે: ${shown.size} / ${rows.size} લોડ થયેલ"),
                            color = KmcMuted, modifier = Modifier.weight(1f))
                        TextButton(onClick = { query = ""; roleFilter = "all" }) {
                            Text(bilingual(gu, "Clear", "દૂર કરો"))
                        }
                    }
                }
            }
            if (loading) item("loading") { LinearProgressIndicator(Modifier.fillMaxWidth()) }
            if (error) item("error") {
                PageNotice(bilingual(gu,
                    "Admin records unavailable. Check your authorization and staging setup.",
                    "એડમિન માહિતી ઉપલબ્ધ નથી. અધિકાર અને સ્ટેજિંગ વ્યવસ્થા તપાસો."), onReload)
            }
            if (hasLoaded && !error && !loading && shown.isEmpty()) item("empty") {
                PageNotice(bilingual(gu,
                    "No assignments match these filters on the loaded pages.",
                    "લોડ થયેલ પાનાંમાં આ ફિલ્ટરને મળતી નિમણૂકો નથી."))
            }
            items(shown, key = {
                "${it.memberId}:${it.role}:${it.level}:${it.samaj}:${it.taluka}:${it.village}"
            }) { assignment ->
                Panel {
                    Heading(role(assignment.role))
                    Detail(bilingual(gu, "Member ID", "સભ્ય નંબર"), assignment.memberId)
                    Detail(bilingual(gu, "Scope", "કાર્યક્ષેત્ર"), location(assignment))
                    if (assignment.protectedFounder) Text(bilingual(gu,
                        "Founder & Owner — cannot be removed or demoted",
                        "સ્થાપક અને માલિક — દૂર અથવા પદઘટાડો કરી શકાતા નથી"), color = KmcBlue)
                }
            }
            if (hasMore && !error) item("more") {
                OutlinedButton(onClick = onMore, enabled = !loading,
                    modifier = Modifier.fillMaxWidth()) {
                    Text(bilingual(gu, "Load more assignments", "વધુ નિમણૂકો જુઓ"))
                }
            }
        }
    }
}

@Preview(showBackground = true, name = "Admin Desk English")
@Composable
private fun AdminDeskEnglishPreview() = AdminDeskUi(false, null, emptyList(), false, false,
    true, false, {}, {}, {}, {}, {})

@Preview(showBackground = true, name = "Admin Desk Gujarati")
@Composable
private fun AdminDeskGujaratiPreview() = AdminDeskUi(true, null, emptyList(), false, false,
    true, false, {}, {}, {}, {}, {})
