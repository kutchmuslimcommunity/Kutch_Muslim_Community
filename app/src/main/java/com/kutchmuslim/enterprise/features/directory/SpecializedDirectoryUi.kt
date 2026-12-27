package com.kutchmuslim.enterprise.features.directory

import com.kutchmuslim.enterprise.features.shared.directoryBenchmarkTag

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kutchmuslim.enterprise.R
import com.kutchmuslim.enterprise.features.shared.SelectEntry
import com.kutchmuslim.enterprise.features.shared.Detail

/** Career and matrimonial directory presentation; no Firebase or business transactions. */
private val Blue = Color(0xFF3F51B5)
private val DeepBlue = Color(0xFF273F9E)
private val Ink = Color(0xFF17223B)
private val Muted = Color(0xFF44516B)
private val Bg = Color(0xFFF2F6FF)
private val Border = Color(0xFFDDE3F2)
private val White = Color.White

@Composable
internal fun SpecializedDirectoryUi(
    type: String, gu: Boolean, currentUid: String,
    members: List<DirectoryProfile>, displayed: List<DirectoryProfile>,
    loaded: Boolean, busy: Boolean, error: String?, nextCursor: String?,
    sendingTo: String?, contactNotice: String?, query: String,
    gender: String, samaj: String, ageBand: String, marital: String,
    education: String, filtersOpen: Boolean, selected: DirectoryProfile?,
    onBack: () -> Unit, onHome: () -> Unit,
    onQuery: (String) -> Unit, onGender: (String) -> Unit,
    onSamaj: (String) -> Unit, onAgeBand: (String) -> Unit,
    onMarital: (String) -> Unit, onEducation: (String) -> Unit,
    onFiltersOpen: (Boolean) -> Unit, onSelected: (DirectoryProfile?) -> Unit,
    onContactsOpen: () -> Unit, onClear: () -> Unit, onRetry: () -> Unit,
    onMore: () -> Unit, onRequestContact: (DirectoryProfile) -> Unit
) {
    fun tr(en: String, guText: String) = if (gu) guText else en
    val career = type == "career"
    Column(Modifier.fillMaxSize().background(Bg)) {
        Surface(color = Blue, shadowElevation = 3.dp) {
            Row(
                modifier = Modifier.fillMaxWidth().height(55.dp)
                    .background(Brush.horizontalGradient(listOf(DeepBlue, Blue))),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(painterResource(R.drawable.ic_kmc_back), null, tint = White)
                }
                Text(
                    tr(if (career) "Career Profiles" else "Matrimonial Profiles",
                        if (career) "કારકિર્દી પ્રોફાઇલ" else "લગ્ન પ્રોફાઇલ"),
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center,
                    fontWeight = FontWeight.Bold,
                    color = White,
                    fontSize = 16.sp
                )
                IconButton(onClick = onHome) {
                    Icon(painterResource(R.drawable.ic_kmc_home), null, tint = White)
                }
            }
        }

        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = { onQuery(it.take(70)) },
                singleLine = true,
                placeholder = { Text(tr("Search loaded profiles", "લોડ થયેલી પ્રોફાઇલ શોધો"), color = Muted) },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Ink,
                    unfocusedTextColor = Ink,
                    focusedBorderColor = Blue,
                    unfocusedBorderColor = Border,
                    focusedContainerColor = White,
                    unfocusedContainerColor = White
                )
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                OutlinedButton(onClick = { onContactsOpen() }) {
                    Text(tr("Contact requests", "સંપર્ક વિનંતીઓ"), color = Blue)
                }
                if (sendingTo != null) CircularProgressIndicator(
                    modifier = Modifier.size(22.dp), strokeWidth = 2.dp, color = Blue
                )
            }
            if (contactNotice != null) Text(
                contactNotice.orEmpty(), color = Muted, fontSize = 12.sp
            )
            Row(modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween) {
                TextButton(onClick={ onFiltersOpen(true) }) {
                    Text(tr("Filters · ${displayed.size} matches", "ફિલ્ટર · ${displayed.size} મેળ"), color=Blue)
                }
                if (samaj.isNotBlank() || ageBand.isNotBlank() || marital.isNotBlank() ||
                    education.isNotBlank() || query.isNotBlank() || gender != "All") {
                    TextButton(onClick = {
                        onClear()
                    }) { Text(tr("Clear", "દૂર કરો"), color=Blue) }
                }
            }
            Text(tr(
                "Showing ${displayed.size} approved profiles from ${members.size} loaded. Contact details require a separate member-approved request.",
                "${members.size} લોડ થયેલી નોંધોમાંથી ${displayed.size} મંજૂર પ્રોફાઇલ દર્શાવાય છે. સંપર્ક માહિતી માટે સભ્યની અલગ મંજૂરી જરૂરી છે."),
                color = Muted, fontSize = 12.sp)
            if (!career) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        "All" to tr("All", "બધા"),
                        "Male" to tr("Groom", "વર"),
                        "Female" to tr("Bride", "વધૂ")
                    ).forEach { (id, label) ->
                        FilterChip(
                            selected = gender == id,
                            onClick = { onGender(id) },
                            label = { Text(label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = Color(0xFFE6ECFF),
                                selectedLabelColor = Blue,
                                containerColor = White,
                                labelColor = Ink
                            )
                        )
                    }
                }
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            items(displayed, key = { it.uid }) { person ->
                Surface(
                    color = White,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, Border)
                ) {
                    Row(
                        Modifier.fillMaxWidth().padding(13.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Surface(
                            color = Color(0xFFEAF0FF),
                            shape = RoundedCornerShape(13.dp)
                        ) {
                            Box(
                                modifier = Modifier.size(54.dp),
                                contentAlignment = Alignment.Center
                            ) { Text(if (career) "💼" else "💍", fontSize = 28.sp) }
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Text(
                                "${person.name} ${person.surname}".trim(),
                                modifier = Modifier.directoryBenchmarkTag("kmc_offline_specialized".takeIf { person.name.isNotBlank() || person.surname.isNotBlank() }),
                                color = Ink,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold
                            )
                            if (person.memberId.isNotBlank()) Text(
                                "${tr("Member ID", "સભ્ય ID")}: ${person.memberId}",
                                color = Blue, fontSize = 12.sp
                            )
                            if (person.title.isNotBlank()) Text(
                                person.title, color = Ink, fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            if (person.age.isNotBlank() && !career) Text(
                                "${person.age} ${tr("years", "વર્ષ")}",
                                color = Muted, fontSize = 12.sp
                            )
                            if (person.detail.isNotBlank()) Text(
                                person.detail, color = Muted, fontSize = 12.sp
                            )
                            if (person.education.isNotBlank()) Text(
                                person.education, color = Muted, fontSize = 12.sp
                            )
                            if (person.location.isNotBlank()) Text(
                                "📍 ${person.location}", color = Muted, fontSize = 12.sp
                            )
                            if (person.samaj.isNotBlank()) Text(
                                person.samaj, color = Muted, fontSize = 12.sp
                            )
                            OutlinedButton(onClick={ onSelected(person) }) {Text(tr("View profile","પ્રોફાઇલ જુઓ"),color=Blue)}
                            if (currentUid.isNotBlank() && currentUid != person.uid) {
                                OutlinedButton(
                                    onClick = {
                                        onRequestContact(person)
                                    },
                                    enabled = sendingTo == null
                                ) {
                                    Text(tr("Request contact", "સંપર્કની વિનંતી"), color = Blue)
                                }
                            }
                        }
                    }
                }
            }
            if (busy) item {
                Box(Modifier.fillMaxWidth().padding(14.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = Blue)
                }
            }
            if (error != null) item {
                Column(
                    Modifier.fillMaxWidth().padding(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(error.orEmpty(), color = Color(0xFFAE2535), fontSize = 12.sp)
                    OutlinedButton(onClick = { onRetry() }) {
                        Text(tr("Retry", "ફરી પ્રયત્ન કરો"), color = Blue)
                    }
                }
            }
            if (loaded && displayed.isEmpty() && !busy && error == null) item {
                Text(
                    tr("No matching profiles in loaded results", "લોડ થયેલા પરિણામોમાં પ્રોફાઇલ મળી નથી"),
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    color = Muted,
                    textAlign = TextAlign.Center
                )
            }
            if (nextCursor != null && !busy) item {
                OutlinedButton(
                    onClick = { onMore() },
                    modifier = Modifier.fillMaxWidth()
                ) { Text(tr("Load more", "વધુ બતાવો"), color = Blue) }
            }
        }
    }
    if(filtersOpen) AlertDialog(onDismissRequest={ onFiltersOpen(false) },containerColor=White,
        title={Text(tr("Directory filters","ડિરેક્ટરી ફિલ્ટર"),color=Ink)},text={
            Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)) {
                SelectEntry(tr("Samaj","સમાજ"),samaj,listOf("")+members.map {it.samaj}.filter(String::isNotBlank).distinct().sorted()){onSamaj(it)}
                SelectEntry(tr("Education","શિક્ષણ"),education,listOf("")+members.map {it.education}.filter(String::isNotBlank).distinct().sorted()){onEducation(it)}
                if(!career){
                    SelectEntry(tr("Age","ઉંમર"),ageBand,listOf("","18–25","26–35","36–45","46+")){onAgeBand(it)}
                    SelectEntry(tr("Marital status","વૈવાહિક સ્થિતિ"),marital,listOf("")+members.map {it.title}.filter(String::isNotBlank).distinct().sorted()){onMarital(it)}
                }
                Text(tr("Filters apply to loaded profiles. Load more to include the next page.","ફિલ્ટર લોડ થયેલી પ્રોફાઇલ પર લાગુ પડે છે. વધુ પ્રોફાઇલ માટે વધુ લોડ કરો."),color=Muted)
            }
        },confirmButton={TextButton(onClick={ onFiltersOpen(false) }){Text(tr("Apply","લાગુ કરો"))}},
        dismissButton={TextButton(onClick={ onClear(); onFiltersOpen(false) }){Text(tr("Reset","રીસેટ"))}})
    selected?.let {person->AlertDialog(onDismissRequest={ onSelected(null) },containerColor=White,
        title={Text("${person.name} ${person.surname}",color=Ink)},text={
            Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)) {
                Detail(tr("Age","ઉંમર"),person.age);Detail(tr("Location","સ્થળ"),person.location)
                Detail(tr("Samaj","સમાજ"),person.samaj);Detail(tr("Education","શિક્ષણ"),person.education)
                val labels=mapOf("heightCm" to tr("Height (cm)","ઊંચાઈ (સેમી)"),"partnerAgeMin" to tr("Partner minimum age","જીવનસાથીની ન્યૂનતમ ઉંમર"),"partnerAgeMax" to tr("Partner maximum age","જીવનસાથીની મહત્તમ ઉંમર"),"partnerLocation" to tr("Preferred location","પસંદગીનું સ્થળ"),"occupation" to tr("Occupation","વ્યવસાય"),"maritalStatus" to tr("Marital status","વૈવાહિક સ્થિતિ"),"employmentType" to tr("Work type","કામનો પ્રકાર"),"workMode" to tr("Work mode","કામની રીત"),"industry" to tr("Industry","ઉદ્યોગ"),"locationScope" to tr("Work location preference","કામના સ્થળની પસંદગી"))
                person.publicDetails.filterKeys {it!="education"}.forEach {(key,value)->Detail(labels[key] ?: key,value)}
            }
        },confirmButton={TextButton(onClick={ onSelected(null) }){Text(tr("Close","બંધ કરો"))}})}
}
