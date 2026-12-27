package com.kutchmuslim.enterprise.features.members

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.runtime.produceState
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.CancellationException
import com.kutchmuslim.enterprise.features.jobs.JobsPhotoConnectivity
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.kutchmuslim.enterprise.features.registration.RegistrationCatalog
import com.kutchmuslim.enterprise.features.registration.RegistrationDisplayCatalog
import com.kutchmuslim.enterprise.features.shared.*

internal fun post(gu:Boolean, role:String) = if(!gu) role else when(role) {
    "President" -> "પ્રમુખ"; "Vice President" -> "ઉપપ્રમુખ"; "Treasurer" -> "ખજાનચી"; "Member" -> "સભ્ય"; "Secretary" -> "મંત્રી"; "Trustee" -> "ટ્રસ્ટી"; else -> role
}
internal fun label(gu:Boolean,p:LeadershipMember) = if(gu) p.nameGu.takeIf { it.isNotBlank() && it!="null" } ?: p.name else p.name
@Composable private fun Choice(label:String,selected:Boolean,tag:String,onClick:()->Unit,modifier:Modifier=Modifier) {
    Button(onClick=onClick,modifier=modifier.directoryBenchmarkTag(tag),
        colors=ButtonDefaults.buttonColors(containerColor=if(selected) KmcBlue else Color.White,contentColor=if(selected) Color.White else KmcInk),
        contentPadding=PaddingValues(horizontal=6.dp,vertical=8.dp)) { Text(label, style=MaterialTheme.typography.labelMedium, textAlign=androidx.compose.ui.text.style.TextAlign.Center) }
}
@Composable internal fun LeadershipPageUi(tab:String,onTab:(String)->Unit,level:String,onLevel:(String)->Unit,
    taluka:String,onTaluka:(String)->Unit,village:String,onVillage:(String)->Unit,
    members:List<LeadershipMember>,loading:Boolean,loaded:Boolean,error:String?,more:Boolean,
    onRefresh:()->Unit,onMore:()->Unit,onView:(LeadershipMember)->Unit,onBack:()->Unit,onHome:()->Unit,listState:LazyListState=rememberLazyListState()) {
    val gu=isGujarati(); val lang=if(gu) "gu" else "en"
    MemberScreen("Members","સભ્યો",onBack,onHome,actions={TextButton(onClick=onRefresh){Text("↻",color=Color.White)}}) {
        Column(Modifier.padding(horizontal=10.dp,vertical=4.dp),verticalArrangement=Arrangement.spacedBy(4.dp)) {
            Row(horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                Choice(bilingual(gu,"Akhil Kutch Muslim Samaj","અખિલ કચ્છ મુસ્લિમ સમાજ"),tab=="akhil","kmc_member_tab_akhil",{onTab("akhil")},Modifier.weight(1f))
                Choice(bilingual(gu,"My Samaj","મારો સમાજ"),tab=="my","kmc_member_tab_my",{onTab("my")},Modifier.weight(1f))
            }
            Row(horizontalArrangement=Arrangement.spacedBy(4.dp)) {
                leadershipLevels.forEach { option ->
                    Choice(option.label(lang),level==option.id,"kmc_member_level_${option.id}",{onLevel(option.id)},Modifier.weight(1f))
                }
            }
            if(level!="district") TaggedSelectEntry(bilingual(gu,"Taluka","તાલુકો"),taluka,listOf("")+RegistrationCatalog.taluka.map{it.id},"kmc_member_taluka",onTaluka)
            if(level=="city"&&taluka.isNotBlank()) {
                var open by remember { mutableStateOf(false) }
                Box {
                    OutlinedButton(onClick={open=true},modifier=Modifier.fillMaxWidth().directoryBenchmarkTag("kmc_member_city")) {
                        Text(if(village.isBlank()) bilingual(gu,"Select city / village","શહેર / ગામ પસંદ કરો") else RegistrationDisplayCatalog.label("cityVillage",village,lang,taluka))
                    }
                    DropdownMenu(expanded=open,onDismissRequest={open=false}) {
                        RegistrationCatalog.villages(taluka).forEachIndexed { i, option ->
                            DropdownMenuItem(text={Text(option.label(lang))},onClick={onVillage(option.id);open=false},modifier=Modifier.directoryBenchmarkTag("kmc_member_city_option_$i"))
                        }
                    }
                }
            }
            val org=members.firstOrNull()?.samaj
            Heading(if(tab=="akhil") bilingual(gu,"Akhil Kutch Muslim Samaj","અખિલ કચ્છ મુસ્લિમ સમાજ") else org?.let { RegistrationDisplayCatalog.label("samaj",it,lang) } ?: bilingual(gu,"My Samaj","મારો સમાજ"))
            Text(if(level=="district") bilingual(gu,"Kutch District","કચ્છ જિલ્લો") else if(level=="taluka") RegistrationDisplayCatalog.label("taluka",taluka,lang) else RegistrationDisplayCatalog.label("cityVillage",village,lang,taluka),color=KmcMuted)
            if(loaded) {
                Text(bilingual(gu,"Members loaded: ${members.size}","લોડ થયેલા સભ્યો: ${members.size}"),Modifier.directoryBenchmarkTag("kmc_member_count"),color=KmcInk)
                val counts=(0..3).map { r -> members.count { roleRank(it.role)==r } }
                Text(bilingual(gu,"P / VP / T / M: ${counts.joinToString(" / ")}","પ્રમુખ / ઉપપ્રમુખ / ખજાનચી / સભ્ય: ${counts.joinToString(" / ")}"),Modifier.directoryBenchmarkTag("kmc_member_role_counts"),color=KmcMuted,style=MaterialTheme.typography.labelSmall)
            }
        }
        LazyColumn(Modifier.weight(1f).fillMaxWidth(),state=listState,contentPadding=PaddingValues(10.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
            if(loading) item("loading") { LinearProgressIndicator(Modifier.fillMaxWidth(),color=KmcBlue) }
            if(error!=null) item("error") {
                Panel {
                    Text(error,color=MaterialTheme.colorScheme.error,style=MaterialTheme.typography.bodyMedium)
                    ActionButton(bilingual(gu,"Retry","ફરી પ્રયાસ કરો"),onRefresh)
                }
            }
            if(!loading&&error==null&&(!loaded||members.isEmpty())) item("empty") {
                PageNotice(if(!loaded) bilingual(gu,"Select a geographical area.","ભૌગોલિક વિસ્તાર પસંદ કરો.") else bilingual(gu,"No authorized leadership profiles found for this area.","આ વિસ્તારમાં અધિકૃત આગેવાનોની પ્રોફાઇલ મળી નથી."))
            }
            items(members,key={it.id}) { p ->
                Panel {
                    Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)) {
                        Box(Modifier.size(52.dp).background(KmcBg,CircleShape),contentAlignment=Alignment.Center) {
                            LeadershipPortrait(p,LeadershipScope(tab,level,if(level=="district") "" else taluka,if(level=="city") village else ""))
                        }
                        Column(Modifier.weight(1f)) {
                            Heading(label(gu,p),Modifier.directoryBenchmarkTag("kmc_offline_member"))
                            Text(post(gu,p.role),Modifier.directoryBenchmarkTag("kmc_member_role_${roleRank(p.role)}"),color=KmcBlue)
                            Text(bilingual(gu,"Age: ${p.age ?: "—"}","ઉંમર: ${p.age ?: "—"}"),color=KmcInk)
                            if(p.selfDeclared) Text(bilingual(gu,"Self-declared position","સ્વઘોષિત હોદ્દો"),color=KmcMuted,style=MaterialTheme.typography.labelSmall)
                        }
                    }
                    ActionButton(bilingual(gu,"View Profile","પ્રોફાઇલ જુઓ"),{onView(p)})
                }
            }
            if(more) item("more") { ActionButton(bilingual(gu,"Load more","વધુ જુઓ"),onMore,!loading) }
        }
    }
}
@Composable internal fun LeadershipPortrait(p:LeadershipMember,scope:LeadershipScope){
    if(p.photoVersion.isBlank()) { Text(p.name.take(1).uppercase(),color=KmcBlue,style=MaterialTheme.typography.headlineSmall); return }
    val uid=FirebaseAuth.getInstance().currentUser?.uid.orEmpty()
    val offline by OfflinePortraitNetwork.disconnected.collectAsState()
    val bitmap by produceState<android.graphics.Bitmap?>(null,uid,p.id,p.photoVersion,scope,offline){
        value=null
        try { value=LeadershipRepository.portrait(uid,scope,p,JobsPhotoConnectivity.hasNetwork()) }
        catch(e:CancellationException){throw e} catch(_:Exception){}
    }
    val image=bitmap
    if(image!=null&&FirebaseAuth.getInstance().currentUser?.uid==uid) Image(image.asImageBitmap(),p.name,Modifier.fillMaxSize().then(renderedPortraitTag("members")),contentScale=ContentScale.Crop)
    else Text(p.name.take(1).uppercase(),color=KmcBlue,style=MaterialTheme.typography.headlineSmall)
}
