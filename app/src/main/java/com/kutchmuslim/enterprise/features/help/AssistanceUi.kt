package com.kutchmuslim.enterprise.features.help

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kutchmuslim.enterprise.R
import com.kutchmuslim.enterprise.core.common.bilingual.asciiDisplayDigits
import com.kutchmuslim.enterprise.features.shared.KmcBlue
import com.kutchmuslim.enterprise.features.shared.KmcInk
import com.kutchmuslim.enterprise.features.shared.KmcMuted
import com.kutchmuslim.enterprise.features.shared.KmcBorder
import com.kutchmuslim.enterprise.features.shared.KmcBg
import com.kutchmuslim.enterprise.features.registration.ErrorRed
import com.kutchmuslim.enterprise.features.registration.Green
import com.kutchmuslim.enterprise.features.shared.directoryBenchmarkTag
import com.kutchmuslim.enterprise.features.shared.PageNotice

private fun tr(gu: Boolean, en: String, gj: String) = asciiDisplayDigits(if (gu) gj else en)

/** UI-only slice. Existing authorized DTOs, loading, pagination and callbacks are unchanged. */
@Composable
internal fun AssistanceUi(
    gu: Boolean, tab: Int, counts: List<String>, records: List<HelpDirectoryItem>,
    loading: Boolean, more: Boolean, error: String?, onTab: (Int) -> Unit,
    onRefresh: () -> Unit, onMore: () -> Unit, onBack: () -> Unit, onHome: () -> Unit
) {
    val categories = KmcHelpSection.ASSISTANCE.categories()
    var selectedId by remember(tab) { mutableStateOf<String?>(null) }
    val selectedRecord = records.firstOrNull { it.id == selectedId }
    // Keep selected IDs, not detached copies of authorized records.
    LaunchedEffect(selectedRecord, selectedId) {
        if (selectedId != null && selectedRecord == null) selectedId = null
    }
    Column(Modifier.fillMaxSize().background(KmcBg)) {
        // Match the shared MemberScreen toolbar. MainActivity already supplies system-bar padding.
        Box(Modifier.fillMaxWidth().height(55.dp).background(
            Brush.horizontalGradient(listOf(Color(0xFF273F9E), KmcBlue)))) {
            Text(tr(gu,"Assistance","સહાય"), Modifier.align(Alignment.Center).padding(horizontal = 96.dp).testTag("assistance_title"),
                color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp, textAlign = TextAlign.Center,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            IconButton(onClick = onBack, modifier = Modifier.align(Alignment.CenterStart)) {
                Icon(painterResource(R.drawable.ic_kmc_back), tr(gu,"Back","પાછા"), tint = Color.White)
            }
            Row(Modifier.align(Alignment.CenterEnd), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onRefresh, enabled = !loading) {
                    Icon(Icons.Filled.Refresh, tr(gu,"Refresh","રિફ્રેશ"), tint = if (loading) Color.White.copy(alpha = 0.55f) else Color.White)
                }
                IconButton(onClick = onHome) { Icon(painterResource(R.drawable.ic_kmc_home), tr(gu,"Home","હોમ"), tint = Color.White) }
            }
        }
        // As in Publish, keep the category selector visible while the directory scrolls.
        AssistanceCategoryStats(gu, tab, counts, categories.map { it.en to it.gu }, onTab)
        LazyColumn(Modifier.weight(1f).fillMaxWidth(), contentPadding = PaddingValues(start = 15.dp, end = 15.dp, top = 2.dp, bottom = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            item("filters") {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    // Controls deliberately disabled until the separately approved filter/data contract exists.
                    OutlinedTextField(value = "", onValueChange = {}, enabled = false, singleLine = true,
                        placeholder = { Text(when(tab) { 0 -> tr(gu,"Search doctors...","ડૉક્ટરો શોધો..."); 1 -> tr(gu,"Search lawyers...","વકીલો શોધો..."); else -> tr(gu,"Search legal aid & services...","કાનૂની સહાય અને સેવાઓ શોધો...") }) },
                        leadingIcon = { Icon(Icons.Filled.Search, null) }, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(disabledTextColor = KmcInk, disabledPlaceholderColor = KmcMuted,
                            disabledLeadingIconColor = KmcMuted, disabledBorderColor = KmcBorder, disabledContainerColor = Color.White))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(tr(gu,"Taluka","તાલુકો"), tr(gu,"City / Village","શહેર / ગામ"),
                            if (tab == 2) tr(gu,"Service Type","સેવાનો પ્રકાર") else tr(gu,"Specialization","વિશેષતા")).forEach { title ->
                            Column(Modifier.weight(1f)) {
                                Text(title, color = KmcInk, fontSize = 12.sp, lineHeight = 15.sp, minLines = 2)
                                OutlinedButton(onClick = {}, enabled = false, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                                    shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, KmcBorder),
                                    colors = ButtonDefaults.outlinedButtonColors(disabledContentColor = KmcMuted), contentPadding = PaddingValues(horizontal = 6.dp)) {
                                    Text(tr(gu,"All","બધા"), modifier = Modifier.weight(1f), fontSize = 12.sp)
                                    Icon(Icons.Filled.KeyboardArrowDown, null, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                    Text(tr(gu,"Search and filters will be enabled in the next phase.","શોધ અને ફિલ્ટર આગામી તબક્કામાં સક્રિય થશે."), color = KmcMuted, fontSize = 12.sp, lineHeight = 16.sp)
                }
            }
            item("heading") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(if (tab == 2) tr(gu,"Legal Aid & Services","કાનૂની સહાય અને સેવાઓ") else tr(gu,categories[tab].en,categories[tab].gu), Modifier.weight(1f), color = KmcInk, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Text(tr(gu,"${records.size} loaded","${records.size} લોડ થયેલ"), color = KmcMuted, fontSize = 12.sp)
                }
            }
            if (error != null) item("error") { AssistanceErrorUi(gu, error, onRefresh) }
            if (records.isEmpty() && !loading && error == null) item("empty") {
                PageNotice(tr(gu,"No approved listings available.","હાલમાં કોઈ મંજૂર માહિતી ઉપલબ્ધ નથી."))
            }
            items(records, key = { it.id }) { record ->
                AssistanceCard(gu, tab, record) { selectedId = record.id }
            }
            if (loading) item("loading") { LinearProgressIndicator(Modifier.fillMaxWidth(), color = KmcBlue) }
            if (more && !loading) item("more") {
                Button(onClick = onMore, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = KmcBlue, contentColor = Color.White)) { Text(tr(gu,"Load more","વધુ જુઓ")) }
            }
        }
    }
    selectedRecord?.let { record ->
        AlertDialog(onDismissRequest = { selectedId = null }, containerColor = Color.White,
            title = { Text(asciiDisplayDigits(record.name), color = KmcInk, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(tr(gu,"Specialization / Service","વિશેષતા / સેવા") to record.specialization,
                        tr(gu,"Organization","સંસ્થા") to record.organisation, tr(gu,"Location","સ્થળ") to record.location,
                        tr(gu,"Timings","સમય") to record.timings, tr(gu,"Contact","સંપર્ક") to record.phone).forEach { (label, value) ->
                        if (value.isNotBlank()) Text(asciiDisplayDigits("$label: $value"), color = KmcInk)
                    }
                    Text(credentialText(gu, record), color = if (record.verified) Green else KmcMuted, fontSize = 12.sp)
                    Text(tr(gu,"Verify qualifications and service details independently.","લાયકાત અને સેવાની વિગતો સ્વતંત્ર રીતે ચકાસો."), color = KmcMuted, fontSize = 12.sp)
                }
            }, confirmButton = { TextButton(onClick = { selectedId = null }) { Text(tr(gu,"Close","બંધ કરો"), color = KmcBlue) } })
    }
}

private fun credentialText(gu: Boolean, record: HelpDirectoryItem) = if (record.verified)
    tr(gu,"Verified","ચકાસાયેલ") else tr(gu,"Credentials not verified in this listing","આ નોંધમાં લાયકાત ચકાસાયેલ નથી")

@Composable
private fun AssistanceCard(gu: Boolean, tab: Int, record: HelpDirectoryItem, onView: () -> Unit) {
    val context = LocalContext.current
    val clean = record.phone.filter { it.isDigit() || it == '+' }
    val canDial = clean.count(Char::isDigit) in 3..15
    Surface(color = Color.White, shape = RoundedCornerShape(16.dp), border = BorderStroke(1.dp, KmcBorder)) {
        Column {
            Box(Modifier.fillMaxWidth().height(24.dp).background(KmcBlue))
            Column(Modifier.padding(13.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Surface(shape = CircleShape, color = KmcBg, modifier = Modifier.size(64.dp)) {
                        Box(contentAlignment = Alignment.Center) { Icon(if (tab == 2) Icons.Filled.AccountBalance else Icons.Filled.Person, null, tint = KmcBlue, modifier = Modifier.size(36.dp)) }
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(asciiDisplayDigits(record.name), Modifier.directoryBenchmarkTag("kmc_offline_assistance".takeIf { record.name.isNotBlank() }), color = KmcInk, fontSize = 16.sp, lineHeight = 20.sp, fontWeight = FontWeight.Bold)
                        if (record.specialization.isNotBlank()) Text(asciiDisplayDigits(record.specialization), color = KmcBlue, fontSize = 14.sp, lineHeight = 18.sp, fontWeight = FontWeight.SemiBold)
                        if (record.organisation.isNotBlank()) Text(asciiDisplayDigits(record.organisation), color = KmcInk, fontSize = 13.sp)
                        if (tab != 2) Text(tr(gu,"Qualification: —","લાયકાત: —"), color = KmcMuted, fontSize = 12.sp)
                    }
                }
                HorizontalDivider(color = KmcBorder)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(Icons.Filled.Work, null, tint = KmcBlue, modifier = Modifier.size(20.dp))
                        Text(if (tab == 2) tr(gu,"Service Type","સેવાનો પ્રકાર") else tr(gu,"Experience","અનુભવ"), color = KmcMuted, fontSize = 12.sp)
                        Text(asciiDisplayDigits(if (tab == 2) record.specialization.ifBlank { "—" } else "—"), color = KmcInk, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
                    }
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(Icons.Filled.LocationOn, null, tint = KmcBlue, modifier = Modifier.size(20.dp))
                        Text(tr(gu,"Location","સ્થળ"), color = KmcMuted, fontSize = 12.sp)
                        Text(asciiDisplayDigits(record.location.ifBlank { "—" }), color = KmcInk, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
                    }
                }
                if (record.timings.isNotBlank()) Text(tr(gu,"Timings: ","સમય: ") + asciiDisplayDigits(record.timings), color = KmcInk, fontSize = 12.sp)
                Text(credentialText(gu, record), color = if (record.verified) Green else KmcMuted, fontSize = 11.sp)
                if (canDial) Text(asciiDisplayDigits(record.phone), color = KmcInk, fontSize = 13.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = onView, modifier = Modifier.weight(1f).heightIn(min = 48.dp), shape = RoundedCornerShape(12.dp), colors = ButtonDefaults.buttonColors(containerColor = KmcBlue, contentColor = Color.White)) {
                        Text(if (tab == 2) tr(gu,"View Details","વિગતો જુઓ") else tr(gu,"View Profile","પ્રોફાઇલ જુઓ"))
                    }
                    Button(onClick = { runCatching { context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$clean"))) } },
                        enabled = canDial, modifier = Modifier.size(54.dp, 48.dp), contentPadding = PaddingValues(0.dp), shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = KmcBlue, contentColor = Color.White)) { Icon(Icons.Filled.Phone, tr(gu,"Call","કૉલ કરો")) }
                }
            }
        }
    }
}

/** Presentation only: the upstream loader still supplies strings, not typed diagnostics. */
@Composable
private fun AssistanceErrorUi(gu: Boolean, error: String, onRetry: () -> Unit) {
    val message = when (error.trim()) {
        "Please sign in to view this directory" -> tr(gu,"Sign in to view this directory. [ASSISTANCE_SIGN_IN_REQUIRED]","આ યાદી જોવા માટે લૉગિન કરો. [ASSISTANCE_SIGN_IN_REQUIRED]")
        "No saved directory. Connect once to load this page.", "Connect to the internet once to load this directory" -> tr(gu,"No saved directory is available. Connect to the internet to load it. [ASSISTANCE_CACHE_MISSING]","સાચવેલી યાદી ઉપલબ્ધ નથી. યાદી મેળવવા ઇન્ટરનેટ સાથે જોડાઓ. [ASSISTANCE_CACHE_MISSING]")
        "Invalid directory response" -> tr(gu,"The directory response was invalid. Retry loading. [ASSISTANCE_INVALID_RESPONSE]","યાદીનો પ્રતિસાદ અમાન્ય હતો. ફરી પ્રયાસ કરો. [ASSISTANCE_INVALID_RESPONSE]")
        "Directory access is no longer permitted" -> tr(gu,"Access to this directory is no longer permitted. [ASSISTANCE_ACCESS_REVOKED]","આ યાદી જોવાની પરવાનગી હવે ઉપલબ્ધ નથી. [ASSISTANCE_ACCESS_REVOKED]")
        else -> tr(gu,"The directory could not be loaded. No specific diagnostic was supplied. [ASSISTANCE_CODE_UNAVAILABLE]","યાદી મેળવી શકાઈ નથી. ચોક્કસ ભૂલ કોડ ઉપલબ્ધ નથી. [ASSISTANCE_CODE_UNAVAILABLE]")
    }
    Surface(color = Color.White, shape = RoundedCornerShape(15.dp), border = BorderStroke(1.dp, KmcBorder)) {
        Column(Modifier.fillMaxWidth().padding(13.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.ErrorOutline, null, tint = ErrorRed)
                Text(message, color = ErrorRed, fontSize = 13.sp, modifier = Modifier.weight(1f))
            }
            Button(onClick = onRetry, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp), shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = KmcBlue, contentColor = Color.White)) { Text(tr(gu,"Retry","ફરી પ્રયાસ કરો")) }
        }
    }
}
