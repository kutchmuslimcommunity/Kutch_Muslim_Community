package com.kutchmuslim.enterprise.features.registration

import com.kutchmuslim.enterprise.core.common.bilingual.*
import com.kutchmuslim.enterprise.features.profile.*
import com.kutchmuslim.enterprise.features.matrimonial.*
import java.text.NumberFormat
import java.util.Locale

fun main() {
    fun eq(a: Any?, b: Any?) { check(a == b) { "$a != $b" } }
    eq(asciiDisplayDigits("વજન ૬૫ kg, ૧૮–૮૫, ١٢٣"), "વજન 65 kg, 18–85, 123")
    eq(BilingualText.fromInput("ધોરણ ૧૨").display("gu"), "ધોરણ 12")
    eq(BilingualText.fromInput("ધોરણ ૧૨").originalText, "ધોરણ ૧૨")
    val c = RegistrationDisplayCatalog
    val member = mapOf("education" to "Graduation", "samaj" to "Saiyad", "taluka" to "Bhuj", "cityVillage" to "Bhuj", "occupation" to "Service")
    eq(c.display(member,"education","gu"),"સ્નાતક")
    eq(c.display(member,"samaj","gu"),"સૈયદ")
    eq(c.display(member,"taluka","gu"),"ભુજ")
    eq(c.display(member,"cityVillage","gu"),"ભુજ")
    eq(c.display(member,"occupation","gu"),"નોકરી")
    eq(c.display(member,"education","en"),"Graduation")
    eq(c.label("education","Higher Secondary","gu"),"ઉચ્ચતર માધ્યમિક (ધોરણ 11–12)")
    eq(c.label("taluka","ભુજ","en"),"Bhuj")
    eq(c.display(mapOf("education" to "Custom", "pendingCatalogOptions" to mapOf("education" to mapOf("originalText" to "Custom", "nameGu" to "વિશેષ શિક્ષણ"))),"education","gu"),"વિશેષ શિક્ષણ")
    eq(c.display(mapOf("education" to "Custom", "pendingCatalogOptions" to mapOf("education" to mapOf("originalText" to "Other", "nameGu" to "વિશેષ શિક્ષણ"))),"education","gu"),"Custom")
    eq(c.display(mapOf("cityVillage" to "New Village", "custom_cityVillage_originalText" to "New Village", "custom_cityVillage_nameGu" to "નવું ગામ"),"cityVillage","gu"),"નવું ગામ")
    eq(matrimonialNumberChoices(18..85).all { it.id == it.en && it.en == it.gu },true)
    val faith = matrimonialProfileSpecs().first { it.key == "selfNamaz" }
    eq(faith.choices.first().id,"Five daily prayers")
    eq(faith.choices.first().en,"All 5 daily prayers")
    eq(faith.choices.first().gu,"5 વક્તની નમાઝ")
    val profile = MatrimonialProfile("uid", "", "Name", "", "Male", "30", "Bhuj / Bhuj", "Saiyad", "Single", "Graduation", "Service", "", emptyMap(), "Bhuj", "Bhuj")
    eq(profile.display("location",true),"ભુજ / ભુજ")
    eq(profile.display("education",true),"સ્નાતક")
    eq(MatrimonialFilters(samaj="Saiyad",query="સ્નાતક").accepts(profile,"other"),true)
    eq(NumberFormat.getIntegerInstance(Locale.forLanguageTag("gu-IN-u-nu-latn")).format(123),"123")
    println("V34.5 display and stored-ID checks: 21 assertions passed")
}
