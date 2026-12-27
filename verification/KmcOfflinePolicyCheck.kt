import com.kutchmuslim.enterprise.app.navigation.OfflineFeaturePolicy
import com.kutchmuslim.enterprise.app.startup.OfflineHomeLease
fun main() {
    var n=0
    fun verify(condition: Boolean) { check(condition); n++ }
    for (route in listOf("home","profile","masjid","jobs","careerDirectory","matrimonialDirectory","emergency","assistance","members","settings","careerProfile","matrimonialProfile","updates")) verify(OfflineFeaturePolicy.permits(route))
    for (route in listOf("family","safety","admin","publish","polls","feedback","activation","unknown")) verify(!OfflineFeaturePolicy.permits(route))
    val lease=OfflineHomeLease("A",1000000,1000,1)
    verify(lease.remainingMs("A",1001000,2000,1)>0)
    verify(lease.remainingMs("B",1001000,2000,1)==0L)
    verify(lease.remainingMs("A",1001000,2000,2)==0L)
    verify(lease.remainingMs("A",1000000+OfflineHomeLease.MAX_AGE_MS,1000+OfflineHomeLease.MAX_AGE_MS,1)==0L)
    verify(lease.remainingMs("A",999999,2000,1)==0L)
    println("$n policy/lease assertions passed")
}
