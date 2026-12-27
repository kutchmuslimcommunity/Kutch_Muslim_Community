package com.kutchmuslim.enterprise.features.shared
import android.os.SystemClock
import android.provider.Settings
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.kutchmuslim.enterprise.app.startup.OfflineHomeLeaseStore
import com.kutchmuslim.enterprise.features.jobs.JobsPhotoConnectivity
fun main(){
    val grants=OfflinePortraitGrants; val user="viewerA"; val subject="census_"+"1".repeat(24); val v="a".repeat(64); val newer="b".repeat(64)
    val lease=OfflineHomeLeaseStore(FirebaseApp.getInstance().applicationContext)
    var count=0
    fun verify(value:Boolean){check(value);count++}
    fun read(f:String="jobs", u:String=user, s:String=subject, index:Int=0)=grants.read(f,u,s,index)
    lease.issue(user); grants.reconcile("jobs",user,subject,listOf(v),SystemClock.elapsed)
    verify(read()==null)
    JobsPhotoConnectivity.online=false; verify(read()?.version==v)
    verify(read("blood")==null); verify(read(u="viewerB")==null); verify(read(s="census_"+"2".repeat(24))==null); verify(read(index=1)==null)
    SystemClock.elapsed+=10; grants.reconcile("jobs",user,subject,listOf(newer),SystemClock.elapsed); verify(read()?.version==newer)
    grants.reconcile("jobs",user,subject,listOf(v),SystemClock.elapsed-10); verify(read()?.version==newer)
    SystemClock.elapsed+=10; grants.reconcile("jobs",user,subject,emptyList(),SystemClock.elapsed); verify(read()==null)
    grants.reconcile("jobs",user,subject,listOf(v),SystemClock.elapsed-10); verify(read()==null)
    SystemClock.elapsed+=10; grants.reconcile("jobs",user,subject,listOf(v),SystemClock.elapsed); verify(read()!=null)
    grants.clearFeature("jobs"); verify(read()==null)
    grants.reconcile("jobs",user,subject,listOf(v),SystemClock.elapsed); verify(read()==null)
    SystemClock.elapsed+=10
    grants.reconcile("jobs",user,subject,listOf("invalid"),SystemClock.elapsed); verify(read()==null)
    grants.reconcile("jobs",user,subject,listOf(v),SystemClock.elapsed); verify(read()!=null)
    Settings.Global.boot=2; verify(read()==null); Settings.Global.boot=1
    lease.clear(); verify(read()==null); lease.issue(user); verify(read()==null)
    SystemClock.elapsed+=10
    grants.reconcile("jobs",user,subject,listOf(v),SystemClock.elapsed); verify(read()!=null)
    FirebaseAuth.getInstance().switch("viewerB"); verify(read()==null); FirebaseAuth.getInstance().switch(user); verify(read()==null)
    SystemClock.elapsed+=10; lease.issue(user); grants.reconcile("jobs",user,subject,listOf(v),SystemClock.elapsed); verify(read()!=null)
    SystemClock.elapsed+=12L*60*60*1000; verify(read()==null)
    println("$count/$count host grant behavior assertions passed (fake Android/Firebase/clock; actual production grant and lease logic).")
}
