package com.kutchmuslim.enterprise.features.matrimonial

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import com.kutchmuslim.enterprise.features.shared.ObserveDirectoryScroll
import com.kutchmuslim.enterprise.features.shared.ObserveDirectorySearch
import com.kutchmuslim.enterprise.features.shared.directoryBenchmarkTag
import com.kutchmuslim.enterprise.features.shared.TaggedSelectEntry
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kutchmuslim.enterprise.core.common.bilingual.asciiDisplayDigits
import com.kutchmuslim.enterprise.features.jobs.verifiedDirectoryMobile
import com.kutchmuslim.enterprise.features.profile.matrimonialProfileSpecs
import com.kutchmuslim.enterprise.features.profile.specialChoiceLabel
import android.content.Intent
import android.net.Uri
import androidx.compose.ui.platform.LocalContext
import com.kutchmuslim.enterprise.features.shared.SelectEntry

private val Navy = Color(0xFF142844)
private val Blue = Color(0xFF315CC4)
private val Pink = Color(0xFFB33D79)
private val Pale = Color(0xFFF0F5FC)
private val Muted = Color(0xFF526176)
private val Edge = Color(0xFFDCE5EF)
private val Teal = Color(0xFF087F75)
private val Red = Color(0xFFB42338)
private fun tr(gu: Boolean, en: String, gj: String) = if (gu) gj else en

@Composable
private fun MatrimonialTopBar(gu: Boolean, title: String, back: () -> Unit, home: () -> Unit) {
    Surface(color = Blue) {
        Row(Modifier.fillMaxWidth().height(60.dp).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = back) { Icon(Icons.AutoMirrored.Filled.ArrowBack, tr(gu,"Back","પાછળ"), tint = Color.White) }
            Text(title, Modifier.weight(1f), color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            IconButton(onClick = home) { Icon(Icons.Filled.Home, tr(gu,"Home","મુખ્ય પૃષ્ઠ"), tint = Color.White) }
        }
    }
}

@Composable
private fun Panel(title: String, content: @Composable ColumnScope.() -> Unit) {
    Surface(Modifier.fillMaxWidth(), color = Color.White, shape = RoundedCornerShape(16.dp), border = BorderStroke(1.dp, Edge), shadowElevation = 2.dp) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            if (title.isNotBlank()) Text(title, color = Blue, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            content()
        }
    }
}

@Composable
private fun Line(label: String, value: String, modifier: Modifier = Modifier) {
    if (value.isBlank()) return
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(label, color = Muted, fontSize = 12.sp)
        Text(asciiDisplayDigits(value), modifier = modifier, color = Navy, fontSize = 14.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun MatrimonialCall(number: String, gu: Boolean) {
    val context = LocalContext.current
    Button(onClick = { runCatching { context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$number"))) } },
        modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = Blue, contentColor = Color.White)) {
        Text(tr(gu,"Call","ફોન કરો"), color = Color.White)
    }
}

@Composable
private fun Portrait(person: MatrimonialProfile, url: String, gu: Boolean, size: Int = 76) {
    Box(Modifier.size(size.dp).clip(CircleShape).background(Pale), contentAlignment = Alignment.Center) {
        if (!MatrimonialPhotoImage(person.uid,url,tr(gu,"Profile photo","પ્રોફાઇલ ફોટો")))
            Icon(Icons.Filled.Person, tr(gu,"No photo","ફોટો ઉપલબ્ધ નથી"), tint = if (person.gender == "Female") Pink else Blue, modifier = Modifier.size((size/2).dp))
    }
}

@Composable
internal fun MatrimonialPageUi(
    gu: Boolean, profiles: List<MatrimonialProfile>, visible: List<MatrimonialProfile>, filters: MatrimonialFilters,
    filtersOpen: Boolean, photos: Map<String,List<String>>, photoError: String?, loading: Boolean, loaded: Boolean, error: String?, hasMore: Boolean,
    onFiltersChange: (MatrimonialFilters) -> Unit, onFiltersOpen: (Boolean) -> Unit,
    onSelected: (MatrimonialProfile?) -> Unit, onClear: () -> Unit, onRefresh: () -> Unit, onMore: () -> Unit,
    onBack: () -> Unit, onHome: () -> Unit
) {
    val listState = rememberLazyListState()
    ObserveDirectoryScroll("matrimonial", listState)
    ObserveDirectorySearch("matrimonial", filtersOpen, filters.query, profiles.size, visible.size, gu,
        filters.ageBand, filters.samaj.isNotBlank() || filters.marital.isNotBlank() || filters.education.isNotBlank())
    val displayed = remember(profiles, visible) { (profiles.filter { it.own } + visible).distinctBy { it.uid } }
    val counts = remember(profiles) { profiles.groupingBy { it.gender }.eachCount() }
    Column(Modifier.fillMaxSize().background(Pale)) {
        MatrimonialTopBar(gu,tr(gu,"Matrimonial","લગ્નસંબંધ"),onBack,onHome)
        LazyColumn(Modifier.fillMaxSize().directoryBenchmarkTag("kmc_mat_list"), state = listState, contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item("statistics") {
                Surface(Modifier.fillMaxWidth(), color = Color.White, shape = RoundedCornerShape(16.dp), shadowElevation = 5.dp) {
                    Column(Modifier.padding(horizontal = 17.dp, vertical = 19.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.BarChart, null, tint = Color(0xFF4358B8), modifier = Modifier.size(27.dp))
                            Spacer(Modifier.width(11.dp))
                            Text(tr(gu,"Matrimonial Statistics","લગ્નસંબંધના આંકડા"), color = Color(0xFF2D3D98), fontSize = 19.sp, fontWeight = FontWeight.Bold)
                        }
                        for ((gender,label) in listOf("Male" to tr(gu,"Grooms loaded","લોડ થયેલા વર"),"Female" to tr(gu,"Brides loaded","લોડ થયેલી વધૂ"))) {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Text(label, Modifier.weight(1f), color = Color(0xFF505662), fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                                Text(if (!loaded) "—" else (counts[gender] ?: 0).toString() + if (hasMore) "+" else "", color = Color(0xFF505662), fontSize = 15.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
            item("tabs") {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for ((gender,label) in listOf("Male" to tr(gu,"Looking for Groom","વરની શોધમાં"),"Female" to tr(gu,"Looking for Bride","વધૂની શોધમાં"))) {
                        val active = filters.gender == gender
                        Button(onClick = { onFiltersChange(filters.copy(gender = gender)) }, modifier = Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = if (active) Blue else Color.White, contentColor = if (active) Color.White else Navy)) {
                            Text(label, color = if (active) Color.White else Navy, fontSize = 12.sp, textAlign = TextAlign.Center)
                        }
                    }
                }
            }
            item("filter") {
                Row(Modifier.fillMaxWidth(),horizontalArrangement = Arrangement.SpaceBetween) {
                    TextButton(onClick = { onFiltersOpen(!filtersOpen) }, modifier = Modifier.directoryBenchmarkTag("kmc_mat_filters")) { Text(tr(gu,"Filters","ફિલ્ટર")) }
                    TextButton(onClick = onRefresh) { Text(tr(gu,"Refresh","રિફ્રેશ")) }
                }
                if (filtersOpen) Panel(tr(gu,"Search & Filters","શોધ અને ફિલ્ટર")) {
                    OutlinedTextField(filters.query,{ onFiltersChange(filters.copy(query=it.take(70))) },Modifier.fillMaxWidth().directoryBenchmarkTag("kmc_mat_query"),label={Text(tr(gu,"Search profiles","પ્રોફાઇલ શોધો"))},singleLine=true)
                    SelectEntry(tr(gu,"Samaj","સમાજ"),filters.samaj,remember(profiles) { listOf("")+profiles.map{it.samaj}.filter{it.isNotBlank()}.distinct().sorted() }){onFiltersChange(filters.copy(samaj=it))}
                    TaggedSelectEntry(tr(gu,"Age Range","ઉંમર"),filters.ageBand,listOf("","18–25","26–35","36–45","46+"),"kmc_mat_age"){onFiltersChange(filters.copy(ageBand=it))}
                    SelectEntry(tr(gu,"Marital Status","વૈવાહિક સ્થિતિ"),filters.marital,remember(profiles) { listOf("")+profiles.map{it.maritalStatus}.filter{it.isNotBlank()}.distinct().sorted() }){onFiltersChange(filters.copy(marital=it))}
                    SelectEntry(tr(gu,"Education","શિક્ષણ"),filters.education,remember(profiles) { listOf("")+profiles.map{it.education}.filter{it.isNotBlank()}.distinct().sorted() }){onFiltersChange(filters.copy(education=it))}
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = onClear) { Text(tr(gu,"Reset","રીસેટ")) }
                        Button(onClick = {onFiltersOpen(false)}, colors = ButtonDefaults.buttonColors(containerColor = Blue, contentColor = Color.White)) {Text(tr(gu,"Apply","લાગુ કરો"), color = Color.White)}
                    }
                }
            }
            if (loading && !loaded) item("loading") { LinearProgressIndicator(Modifier.fillMaxWidth()) }
            if (error != null) item("error") { Panel("") { Text(tr(gu,"Unable to load Matrimonial profiles. Check your connection and retry.","લગ્ન પ્રોફાઇલ લોડ થઈ શકી નથી. જોડાણ તપાસીને ફરી પ્રયાસ કરો.")+" [MATRIMONIAL_DIRECTORY_READ]", color=Red); TextButton(onClick=onRefresh){Text(tr(gu,"Retry","ફરી પ્રયાસ કરો"))} } }
            if (loaded && visible.isEmpty() && profiles.none { it.own && (filters.gender == "All" || it.gender.equals(filters.gender, true)) } && !loading && error == null) item("empty") { Panel("") {Text(tr(gu,"No matching profiles in the loaded results.","લોડ થયેલ પરિણામોમાં મેળ ખાતી પ્રોફાઇલ નથી."),modifier=Modifier.directoryBenchmarkTag("kmc_offline_matrimonial_empty"),color=Muted)} }
            if (photoError != null) item("photoError") { Panel("") { Text(tr(gu,"Photos could not be loaded. Refresh to retry.","ફોટા લોડ થઈ શક્યા નથી. ફરી પ્રયાસ કરો.") + " [MATRIMONIAL_PHOTO_$photoError]", color = Red); TextButton(onClick = onRefresh) { Text(tr(gu,"Retry","ફરી પ્રયાસ કરો")) } } }
            items(displayed,key={it.uid}, contentType = { "matrimonial_profile" }) { person ->
                Panel("") {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Portrait(person,photos[person.uid]?.firstOrNull().orEmpty(),gu)
                        Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(3.dp)) {
                            Text(person.displayName(gu),modifier=Modifier.directoryBenchmarkTag("kmc_offline_matrimonial".takeIf { person.displayName(gu).isNotBlank() && (filters.gender == "All" || person.gender.equals(filters.gender, true)) }),color=Navy,fontSize=18.sp,fontWeight=FontWeight.Bold)
                            if (person.own) Text(tr(gu,"Your profile","તમારી પ્રોફાઇલ"),color=Teal,fontSize=12.sp,fontWeight=FontWeight.SemiBold)
                            Text(listOf(person.age+" "+tr(gu,"years","વર્ષ"),person.display("gender",gu),person.display("maritalStatus",gu)).filter{it.isNotBlank()}.joinToString(" • "),color=Muted,fontSize=13.sp)
                            Text(person.display("location",gu),color=Muted,fontSize=13.sp)
                        }
                    }
                    HorizontalDivider(color=Edge)
                    Line(tr(gu,"Education","શિક્ષણ"),person.display("education",gu)); Line(tr(gu,"Occupation","વ્યવસાય"),person.display("occupation",gu)); Line(tr(gu,"Samaj","સમાજ"),person.display("samaj",gu))
                    val mobile = com.kutchmuslim.enterprise.features.shared.directoryContact("matrimonial", person.uid, verifiedDirectoryMobile(person.phone))
                    Line(tr(gu,"Mobile Number","મોબાઇલ નંબર"), mobile ?: tr(gu,"Not available","ઉપલબ્ધ નથી"), com.kutchmuslim.enterprise.features.shared.contactTag("matrimonial", mobile))
                    if (mobile != null) MatrimonialCall(mobile,gu)
                    Button(onClick={onSelected(person)},modifier=Modifier.fillMaxWidth(),colors=ButtonDefaults.buttonColors(containerColor=Blue, contentColor=Color.White)) { Text(tr(gu,"View Profile","પ્રોફાઇલ જુઓ"), color=Color.White) }
                }
            }
            if (hasMore && !loading) item("more") { OutlinedButton(onClick=onMore,modifier=Modifier.fillMaxWidth()){Text(tr(gu,"Load More Profiles","વધુ પ્રોફાઇલ જુઓ"))} }
        }
    }
}

@Composable
internal fun MatrimonialFullProfile(person: MatrimonialProfile, gu: Boolean, onBack: () -> Unit, onHome: () -> Unit, onEditOwn: () -> Unit,
                                    photos: List<String>, loading: Boolean, photoError: String?, onRetryPhotos: () -> Unit) {
    val specs=remember { matrimonialProfileSpecs() }
    val d=person.publicDetails
    fun display(key: String): String {
        val raw=d[key].orEmpty(); val translated=d[key + (if(gu) "Gu" else "En")].orEmpty()
        val spec=specs.firstOrNull{it.key==key}
        return translated.ifBlank { if(spec!=null) specialChoiceLabel(spec,raw,gu) else raw }
    }
    Column(Modifier.fillMaxSize().background(Pale)) {
        MatrimonialTopBar(gu,tr(gu,"Matrimonial Profile","લગ્ન પ્રોફાઇલ"),onBack,onHome)
        LazyColumn(Modifier.fillMaxSize(),contentPadding=PaddingValues(14.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
            item("hero") { Panel("") {
                Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                    Portrait(person,photos.firstOrNull().orEmpty(),gu,96)
                    Column(Modifier.weight(1f)) {
                        Text(person.displayName(gu),color=Navy,fontSize=22.sp,fontWeight=FontWeight.Bold)
                        Text(person.age+" • "+person.display("maritalStatus",gu),color=Muted)
                        Text(person.display("location",gu),color=Muted)
                        if(person.own) Text(tr(gu,"Your profile","તમારી પ્રોફાઇલ"),color=Teal,fontWeight=FontWeight.Bold)
                    }
                }
                if(person.own) OutlinedButton(onClick=onEditOwn,modifier=Modifier.fillMaxWidth()){Text(tr(gu,"Edit My Matrimonial Profile","મારી લગ્ન પ્રોફાઇલ સંપાદિત કરો"))}
            } }
            item("contact") { Panel(tr(gu,"Contact Details","સંપર્ક વિગતો")) {
                val phone=com.kutchmuslim.enterprise.features.shared.directoryContact("matrimonial", person.uid, verifiedDirectoryMobile(person.phone))
                Line(tr(gu,"Mobile Number","મોબાઇલ નંબર"),phone ?: tr(gu,"Not available","ઉપલબ્ધ નથી"), com.kutchmuslim.enterprise.features.shared.contactTag("matrimonial", phone))
                if(phone!=null) MatrimonialCall(phone,gu)
            } }
            item("gallery") { Panel(tr(gu,"Photo Gallery","ફોટો ગેલેરી")) {
                if(loading) LinearProgressIndicator(Modifier.fillMaxWidth())
                if(photoError!=null) { Text(tr(gu,"Unable to load photos. Retry.","ફોટા લોડ થઈ શક્યા નથી. ફરી પ્રયાસ કરો.")+" [MATRIMONIAL_PHOTO_${photoError}]",color=Red); TextButton(onClick=onRetryPhotos){Text(tr(gu,"Retry","ફરી પ્રયાસ કરો"))} }
                if(!loading && photoError==null && photos.isEmpty()) Text(tr(gu,"No shared photos available.","શેર કરેલા ફોટા ઉપલબ્ધ નથી."),color=Muted)
                photos.chunked(2).forEachIndexed{rowIndex,row -> Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                    row.forEachIndexed{columnIndex,url -> Box(Modifier.weight(1f).aspectRatio(1f).clip(RoundedCornerShape(12.dp)).background(Pale),contentAlignment=Alignment.Center){if(!MatrimonialPhotoImage(person.uid,url,tr(gu,"Matrimonial photo","લગ્ન ફોટો"),rowIndex*2+columnIndex)) Icon(Icons.Filled.Person,null,tint=Muted)} }; if(row.size==1) Spacer(Modifier.weight(1f))
                } }
            } }
            item("personal") { Panel(tr(gu,"Personal Details","વ્યક્તિગત વિગતો")) {
                Line(tr(gu,"Age","ઉંમર"),person.age); Line(tr(gu,"Gender","લિંગ"),person.display("gender",gu)); Line(tr(gu,"Marital Status","વૈવાહિક સ્થિતિ"),person.display("maritalStatus",gu)); Line(tr(gu,"Education","શિક્ષણ"),person.display("education",gu)); Line(tr(gu,"Occupation","વ્યવસાય"),person.display("occupation",gu)); Line(tr(gu,"Height (cm)","ઊંચાઈ (સેમી)"),d["heightCm"].orEmpty())
            } }
            item("residence") { Panel(tr(gu,"Residence & Samaj","રહેઠાણ અને સમાજ")) { Line(tr(gu,"Location","સ્થળ"),person.display("location",gu)); Line(tr(gu,"Samaj","સમાજ"),person.display("samaj",gu)) } }
            for((group,title) in listOf("intro" to tr(gu,"About Me","મારો પરિચય"),"faithSelf" to tr(gu,"Islamic Lifestyle & Education","ઇસ્લામિક જીવનશૈલી અને શિક્ષણ"),"match" to tr(gu,"Partner Preferences","જીવનસાથીની પસંદગી"),"faithMatch" to tr(gu,"Partner Islamic Preferences","જીવનસાથીની દીની પસંદગી"))) {
                val rows=specs.filter{it.group==group && display(it.key).isNotBlank()}
                if(rows.isNotEmpty()) item(group){Panel(title){rows.forEach{Line(if(gu) it.gu else it.en,display(it.key))}}}
            }
            if(!person.available) item("basic") {Text(tr(gu,"Basic registration listing. Additional details appear after the member saves the Matrimonial Profile.","મૂળ નોંધણીની માહિતી. સભ્ય લગ્ન પ્રોફાઇલ સાચવે પછી વધુ વિગતો દેખાશે."),color=Muted,fontSize=13.sp)}
        }
    }
}
