package com.kutchmuslim.enterprise.features.shared
import com.kutchmuslim.enterprise.features.matrimonial.MatrimonialFilters
import com.kutchmuslim.enterprise.features.matrimonial.MatrimonialProfile
import com.kutchmuslim.enterprise.features.religious.filterInstitutions
fun main() {
    var passed = 0
    fun verify(label: String, condition: Boolean) { check(condition) { label }; passed++; println("PASS $label") }
    val sample = MatrimonialProfile("synthetic", "", "Example", "Person", "Male", "22", "Bhuj", "", "", "Graduation", "", "", mapOf("nameGu" to "ઉદાહરણ", "surnameGu" to "વ્યક્તિ"))
    val profiles = (0 until 1000).map { i -> sample.copy(uid = "fixture-$i", age = if (i % 2 == 0) "22" else "30") }
    fun matching(query: String, band: String = "") = profiles.filter { MatrimonialFilters(query = query, ageBand = band).accepts(it, "viewer") }.map { it.uid }
    val all = profiles.map { it.uid }
    verify("matrimonial English case and spaces", matching("  EXAMPLE ") == all)
    verify("matrimonial Gujarati name", matching("ઉદાહરણ") == all)
    verify("matrimonial empty", matching("") == all)
    verify("matrimonial age+Gujarati order", matching("ઉદાહરણ", "18–25") == all.filterIndexed { i, _ -> i % 2 == 0 })
    verify("matrimonial age filter restore", matching("ઉદાહરણ") == all)
    verify("matrimonial nonmatch", !MatrimonialFilters(query = "KMCV551Probe").accepts(sample, "viewer"))
    verify("matrimonial Gujarati catalog translation", MatrimonialFilters(query = "સ્નાતક").accepts(sample, "viewer"))
    val institutions = (0 until 5000).map { i -> PublicRecord("fixture-$i", mapOf("name" to "Example Masjid", "taluka" to if (i % 2 == 0) "Bhuj" else "Mandvi", "cityVillage" to "Fixture", "bilingualFields" to mapOf("name" to mapOf("originalText" to "Example Masjid", "nameEn" to "Example Masjid", "nameGu" to "ઉદાહરણ મસ્જિદ")))) }
    val ids = institutions.map { it.id }
    fun inst(q:String,t:String="",v:String="") = filterInstitutions(institutions,t,v,q).map { it.id }
    verify("institutions English", inst("  EXAMPLE  ") == ids)
    verify("institutions Gujarati", inst("મસ્જિદ") == ids)
    verify("institutions exact taluka and Gujarati order", inst("મસ્જિદ","Bhuj","Fixture") == ids.filterIndexed { i, _ -> i % 2 == 0 })
    verify("institutions nonmatch", inst("KMCV551Probe").isEmpty())
    verify("institutions restore", inst("") == ids)
    val stale = PublicRecord("stale", mapOf("name" to "Other", "bilingualFields" to mapOf("name" to mapOf("originalText" to "Example Masjid", "nameEn" to "Example Masjid", "nameGu" to "ઉદાહરણ મસ્જિદ"))))
    verify("institutions stale translation rejected", filterInstitutions(listOf(stale),"","","મસ્જિદ").isEmpty())
    println("$passed checks passed; synthetic only, host JVM; no Android render claims")
}
