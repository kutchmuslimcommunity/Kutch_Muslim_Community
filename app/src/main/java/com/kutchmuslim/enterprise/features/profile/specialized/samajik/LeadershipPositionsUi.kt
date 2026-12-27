package com.kutchmuslim.enterprise.features.profile

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.google.firebase.auth.FirebaseAuth
import com.kutchmuslim.enterprise.features.members.LeadershipCallable
import com.kutchmuslim.enterprise.features.members.memberDiagnostic
import com.kutchmuslim.enterprise.features.members.leadershipLevels
import com.kutchmuslim.enterprise.features.members.leadershipDiagnosticText
import com.kutchmuslim.enterprise.features.registration.RegistrationDisplayCatalog
import com.kutchmuslim.enterprise.features.registration.RegistrationCatalog
import com.kutchmuslim.enterprise.features.registration.RegOption
import com.kutchmuslim.enterprise.features.shared.ActionButton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

private const val AKHIL_ORG="Akhil Kutch Muslim Samaj"
private data class Position(val samaj:String,val level:String,val role:String,val taluka:String,val cityVillage:String){
    fun payload()=mapOf("samaj" to samaj,"level" to level,"role" to role,"taluka" to taluka,"cityVillage" to cityVillage)
}
@Composable internal fun LeadershipPositionsUi(uid:String,ownSamaj:String,gu:Boolean){
    if(uid.isBlank())return
    key(uid){
        var rows by remember { mutableStateOf<List<Position>>(emptyList()) };var revision by remember { mutableStateOf<Long?>(null) }
        var busy by remember { mutableStateOf(false) };var message by remember { mutableStateOf("") };var failed by remember { mutableStateOf(false) };var retry by remember { mutableIntStateOf(0) }
        var org by remember { mutableStateOf(AKHIL_ORG) };var level by remember { mutableStateOf("district") };var role by remember { mutableStateOf("Member") };var taluka by remember { mutableStateOf("") };var village by remember { mutableStateOf("") }
        val scope=rememberCoroutineScope();val lang=if(gu)"gu" else "en"
        fun tr(en:String,g:String)=if(gu)g else en
        fun options(vararg x:Triple<String,String,String>)=x.map{RegOption(it.first,it.second,it.third)}
        val levels=leadershipLevels
        val roles=options(Triple("President","President","પ્રમુખ"),Triple("Vice President","Vice President","ઉપપ્રમુખ"),Triple("Treasurer","Treasurer","ખજાનચી"),Triple("Member","Member","સભ્ય"))
        val orgs=listOf(RegOption(AKHIL_ORG,AKHIL_ORG,"અખિલ કચ્છ મુસ્લિમ સમાજ"))+RegistrationCatalog.samaj.filter{it.id==ownSamaj}.ifEmpty{if(ownSamaj.isNotBlank()&&ownSamaj!=AKHIL_ORG)listOf(RegOption(ownSamaj,ownSamaj,ownSamaj))else emptyList()}
        suspend fun call(args:Map<String,Any>){
            busy=true;message="";failed=false
            try{
                check(FirebaseAuth.getInstance().currentUser?.uid==uid)
                val data=LeadershipCallable.call(uid,args)
                check(FirebaseAuth.getInstance().currentUser?.uid==uid)
                revision=(data["revision"] as? Number)?.toLong() ?: error("revision")
                rows=(data["positions"] as? List<*>).orEmpty().mapNotNull{ val p=it as? Map<*,*> ?: return@mapNotNull null;Position(p["samaj"].toString(),p["level"].toString(),p["role"].toString(),p["taluka"].toString(),p["cityVillage"].toString()) }
                if(args["operation"]=="save")message=tr("Leadership listings saved.","આગેવાનોની નોંધ સાચવાઈ.")
            }catch(e:CancellationException){throw e}catch(e:Exception){failed=true;val code=memberDiagnostic(e);message=leadershipDiagnosticText(gu,code,args["operation"]=="save")}
            finally{busy=false}
        }
        LaunchedEffect(uid,retry){call(mapOf("operation" to "own"))}
        fun save(next:List<Position>){val v=revision?:return;scope.launch{call(mapOf("operation" to "save","revision" to v,"positions" to next.map{it.payload()}))}}
        Section(tr("Member directory positions","સભ્ય સૂચિના હોદ્દા")){
            Text(tr("Saving a position publishes your name, age, position and existing supported profile photo to signed-in members of the applicable directory. Positions are self-declared, not verified appointments. Remove a position to withdraw it.","હોદ્દો સાચવવાથી તમારું નામ, ઉંમર, હોદ્દો અને ઉપલબ્ધ પ્રોફાઇલ ફોટો સંબંધિત સૂચિના લૉગિન થયેલા સભ્યોને દેખાશે. આ સ્વઘોષિત હોદ્દા છે, ચકાસાયેલ નિમણૂક નથી. નોંધ દૂર કરીને પ્રકાશન પાછું ખેંચો."),color=Ink)
            if(message.isNotBlank())Text(message,color=if(failed)ErrorRed else androidx.compose.ui.graphics.Color(0xFF15803D))
            if(busy)LinearProgressIndicator(Modifier.fillMaxWidth())
            if(revision==null||failed)ActionButton(tr("Retry","ફરી પ્રયત્ન કરો"),{retry++},!busy)
            rows.forEachIndexed{index,p->
                Text(listOf(orgs.firstOrNull{it.id==p.samaj}?.label(lang)?:p.samaj,roles.firstOrNull{it.id==p.role}?.label(lang)?:p.role,levels.firstOrNull{it.id==p.level}?.label(lang)?:p.level,RegistrationDisplayCatalog.label("taluka",p.taluka,lang),RegistrationDisplayCatalog.label("cityVillage",p.cityVillage,lang,p.taluka)).filter{it.isNotBlank()}.joinToString(" · "),color=Ink)
                TextButton(onClick={save(rows.filterIndexed{i,_->i!=index})},enabled=!busy&&revision!=null){Text(tr("Remove position","હોદ્દો દૂર કરો"),color=ErrorRed)}
            }
            SelectField(tr("Organization","સંસ્થા"),org,orgs,lang){org=it}
            SelectField(tr("Leadership level","જવાબદારીનો વિસ્તાર"),level,levels,lang){level=it;taluka="";village=""}
            SelectField(tr("Post","હોદ્દો"),role,roles,lang){role=it}
            Text(tr("District: Kutch","જિલ્લો: કચ્છ"),color=Ink)
            if(level!="district") SearchLeadershipChoice(tr("Taluka","તાલુકો"),taluka,RegistrationCatalog.taluka,lang){taluka=it;village=""}
            if(level=="city"&&taluka.isNotBlank())SearchLeadershipChoice(tr("City / Village","શહેર / ગામ"),village,RegistrationCatalog.villages(taluka),lang){village=it}
            val p=Position(org,level,role,taluka,village)
            ActionButton(tr("Save & publish position","હોદ્દો સાચવો અને પ્રકાશિત કરો"),{save(rows+p)},!busy&&revision!=null&&p !in rows&&rows.size<12&&(level=="district"||taluka.isNotBlank()&&(level!="city"||village.isNotBlank())))
        }
    }
}
@Composable private fun SearchLeadershipChoice(label:String,value:String,choices:List<RegOption>,lang:String,onPick:(String)->Unit){
    var query by remember { mutableStateOf("") }
    OutlinedTextField(query,{query=it},label={Text(if(lang=="gu")"શોધો: $label" else "Search: $label")},singleLine=true,modifier=Modifier.fillMaxWidth())
    SelectField(label,value,choices.filter{query.isBlank()||it.id.contains(query,true)||it.label(lang).contains(query,true)},lang){onPick(it);query=""}
}
