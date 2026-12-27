package com.kutchmuslim.enterprise.features.jobs
import com.kutchmuslim.enterprise.features.directory.DirectoryProfile
import com.kutchmuslim.enterprise.features.emergency.blood.BloodDonor
import com.kutchmuslim.enterprise.features.emergency.blood.BloodVisibleWindow
import kotlin.system.measureNanoTime
import kotlin.random.Random
fun main() {
    val titles = listOf("Driver", "Banking Executive", "Software Developer", "", "ટ્રક ડ્રાઇવર", "12", "Teacher")
    val rows = List(5000) { i -> DirectoryProfile("uid$i", "", "Synthetic", "", "Male", "30", if(i%2==0) "Bhuj" else "અંજાર", "Samaj A", titles[i%titles.size], "", if(i%3==0) "Graduate" else "", if(i%11==0) "blood" else "career", mapOf("skills" to if(i%2==0) "Excel" else "Java", "careerExperience" to if(i%3==0) "2 years" else "12 months", "employmentType" to "Full Time", "preferredLocation" to "Bhuj")) }
    val queries = listOf(CandidateFilters(), CandidateFilters(role="ડ્રાઇવર"), CandidateFilters(role="truck driver"), CandidateFilters(role="૧૨"), CandidateFilters(role="2"), CandidateFilters(role="!!!"), CandidateFilters(location="ભુજ"), CandidateFilters(location="અંજાર",skills="Java"), CandidateFilters(education="grad"), CandidateFilters(experience="૨ વર્ષ"), CandidateFilters(experience="12 months"), CandidateFilters(experience="2 months"), CandidateFilters(samaj="samaj a"), CandidateFilters(employmentType="Full Time"), CandidateFilters(preferredLocation="ભુજ"), CandidateFilters(workMode="Remote"), CandidateFilters(availability="Immediate"), CandidateFilters(role="driver",skills="excel"), CandidateFilters(role=" "), CandidateFilters(role="Ｄｒｉｖｅｒ"))
    fun legacy(f: CandidateFilters) = LegacyCandidateFilters(f.role,f.skills,f.location,f.preferredLocation,f.education,f.samaj,f.employmentType,f.workMode,f.availability,f.experience)
    val sample = rows.take(150)
    for (q in queries) { val expected = sample.filter { it.legacyMatchesCandidateFilters(legacy(q)) }; val prepared = PreparedCandidateFilters(q); check(sample.filter(prepared::accepts)==expected) { "Filter parity failed: $q" } }
    println("PASS: ${queries.size} query variants x ${sample.size} records; identical results and ordering")
    val donors = List(10000) { i -> BloodDonor("id$i", "uid${i%9999}", "", bloodGroup="A+", gender="",age="",taluka="",village="",phone="") }
    val random = Random(55)
    fun oldWindow(rows: List<BloodDonor>, keys: List<Any>): List<String> { val set=keys.toSet(); val start=rows.indexOfFirst { it.id in set }.coerceAtLeast(0); return rows.drop((start-2).coerceAtLeast(0)).take(10).map{it.uid}.distinct() }
    for (list in listOf(emptyList(),donors.take(1),donors,donors.take(40)+donors[3])) { val window=BloodVisibleWindow(list); val keys=List(100){listOf("header",random.nextInt(100),"id${random.nextInt(10000)}","id${random.nextInt(10000)}") } + listOf(emptyList(), listOf("id0"),listOf("id9999"),listOf("id3")); for (k in keys) check(window.ids(k)==oldWindow(list,k)) }
    println("PASS: 416 window equivalence checks including empty, duplicates and mixed keys")
    val q=CandidateFilters(role="driver",location="Bhuj");val prepared=PreparedCandidateFilters(q);val ref=legacy(q)
    repeat(2){rows.filter(prepared::accepts);rows.filter { it.legacyMatchesCandidateFilters(ref) }}
    var old: List<DirectoryProfile> = emptyList();var new: List<DirectoryProfile> = emptyList()
    val oldMs=List(3){measureNanoTime{old=rows.filter { it.legacyMatchesCandidateFilters(ref) }}/1e6}.sorted()[1]
    val newMs=List(3){measureNanoTime{new=rows.filter(prepared::accepts)}/1e6}.sorted()[1]
    check(old==new);println("Synthetic JVM, 5000 candidates, median 3 runs: baseline_ms=$oldMs prepared_ms=$newMs matches=${new.size}")
    val window=BloodVisibleWindow(donors);val cases=List(500){listOf<Any>("id${random.nextInt(10000)}","id9999")};var sum=0;var sum2=0
    val oldWindowMs=measureNanoTime{for(k in cases) sum+=oldWindow(donors,k).size}/1e6
    val newWindowMs=measureNanoTime{for(k in cases) sum2+=window.ids(k).size}/1e6
    check(sum==sum2);println("Synthetic JVM, 10000 donors, 500 windows: baseline_ms=$oldWindowMs indexed_ms=$newWindowMs (index construction excluded)")
}
