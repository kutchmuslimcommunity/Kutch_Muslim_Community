package com.kutchmuslim.enterprise.features.members

import androidx.compose.runtime.*
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.saveable.rememberSaveable
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.functions.FirebaseFunctionsException
import com.kutchmuslim.enterprise.features.jobs.JobsPhotoConnectivity
import com.kutchmuslim.enterprise.features.jobs.JobsPhotoWorkState
import com.kutchmuslim.enterprise.features.jobs.rememberJobsPhotoWorkState
import com.kutchmuslim.enterprise.features.shared.*
import kotlinx.coroutines.CancellationException

@Composable
fun KmcLeadershipScreen(onBack: () -> Unit, onHome: () -> Unit, localOnly: Boolean = false) {
    val gu = isGujarati()
    val network by rememberJobsPhotoWorkState()
    val disconnected = network.work == JobsPhotoWorkState.OFFLINE
    var uid by remember { mutableStateOf(FirebaseAuth.getInstance().currentUser?.uid.orEmpty()) }
    DisposableEffect(Unit) {
        val auth=FirebaseAuth.getInstance(); val listener=FirebaseAuth.AuthStateListener { uid=it.currentUser?.uid.orEmpty() }
        auth.addAuthStateListener(listener); onDispose { auth.removeAuthStateListener(listener) }
    }
    key(uid) {
        var tab by rememberSaveable(uid) { mutableStateOf("akhil") }
        var level by rememberSaveable(uid) { mutableStateOf("district") }
        var taluka by rememberSaveable(uid) { mutableStateOf("") }
        var village by rememberSaveable(uid) { mutableStateOf("") }
        val selection=LeadershipScope(tab,level,if(level=="district") "" else taluka,if(level=="city") village else "")
        var reload by remember { mutableIntStateOf(0) }
        key(selection) {
            var rows by remember { mutableStateOf(emptyList<LeadershipMember>()) }
            var cursor by remember { mutableStateOf<String?>(null) }
            var requested by remember { mutableStateOf<String?>(null) }
            var loaded by remember { mutableStateOf(false) }
            var loading by remember { mutableStateOf(false) }
            var error by remember { mutableStateOf<String?>(null) }
            val listState=rememberLazyListState()
            var selectedId by remember { mutableStateOf<String?>(null) }
            val selected=rows.firstOrNull { it.id==selectedId }
            BackHandler(enabled=selected!=null) { selectedId=null }
            LaunchedEffect(uid,selection,reload,requested,localOnly,disconnected) {
                if(!selection.ready) return@LaunchedEffect
                if(uid.isBlank()) { error=leadershipDiagnosticText(gu,"MEMBER_SIGN_IN_REQUIRED"); return@LaunchedEffect }
                loading=true; error=null
                val start=requested
                val base=if(start==null) emptyList() else rows
                fun apply(page: LeadershipPage) {
                    rows=(base+page.members).distinctBy { it.id }.sortedWith(compareBy<LeadershipMember> { roleRank(it.role) }.thenBy { it.name })
                    cursor=page.cursor; loaded=true
                    if(selectedId!=null && rows.none { it.id==selectedId }) selectedId=null
                }
                try {
                    val saved=LeadershipRepository.saved(uid,selection,start)
                    if(saved!=null) apply(saved)
                    if(!localOnly && !disconnected && JobsPhotoConnectivity.hasNetwork()) {
                        LeadershipRepository.sync(uid,selection,start)
                        val fresh=LeadershipRepository.saved(uid,selection,start) ?: throw IllegalStateException("MEMBER_CACHE_COMMIT_FAILED")
                        apply(fresh)
                    } else if(saved==null) error=bilingual(gu,"Connect once to download this group. [MEMBER_CACHE_MISS]","આ જૂથ ડાઉનલોડ કરવા એકવાર ઇન્ટરનેટ જોડો. [MEMBER_CACHE_MISS]")
                } catch (e: CancellationException) { throw e }
                catch (e: Exception) {
                    val code=(e as? FirebaseFunctionsException)?.code
                    if(code in setOf(FirebaseFunctionsException.Code.PERMISSION_DENIED)) {
                        rows=emptyList(); cursor=null; selectedId=null; loaded=false
                    }
                    val diagnostic=memberDiagnostic(e)
                    error=leadershipDiagnosticText(gu,diagnostic)
                } finally { loading=false }
            }
            if(selected!=null) {
                LeadershipProfileScreen(selected,selection,onBack={selectedId=null},onHome=onHome)
            } else LeadershipPageUi(tab,{tab=it},level,{level=it},taluka,{taluka=it; village=""},village,{village=it},rows,loading,loaded,error,cursor!=null,
                onRefresh={requested=null; reload++},onMore={if(!loading) requested=cursor},onView={selectedId=it.id},onBack=onBack,onHome=onHome,listState=listState)
        }
    }
}
