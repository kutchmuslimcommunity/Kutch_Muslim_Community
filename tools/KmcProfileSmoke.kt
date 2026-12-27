package com.kutchmuslim.enterprise.features.profile
fun main() {
    val profile = mapOf<String, Any?>("name" to "Example", "samaj" to "Memon", "gender" to "Male")
    val baseline = MainProfileEditBaseline.capture(profile, 100)
    check(baseline.matches(profile, 100))
    check(!baseline.matches(profile, 101))
    check(!baseline.matches(profile + ("samaj" to "Arab"), 100))
    check(MainProfileEditBaseline.restore(100).matches(profile, 100))
    val bilingual = mapOf("originalText" to "Example community", "nameEn" to "Example community", "nameGu" to "ઉદાહરણ સમાજ", "sourceLanguage" to "en", "counterpartStatus" to "manual")
    val pending = PendingMainProfileSave(baseline, mapOf("name" to "New", "samaj" to "Example community", "gender" to "Female", "catalogSelectionEdit" to mapOf("samaj" to mapOf("mode" to "custom", "bilingual" to bilingual))), emptyMap(), emptyList(), emptyList())
    val shown = pendingProfileDisplay(profile, pending)
    check(shown["name"] == "New" && profile["name"] == "Example")
    check(shown["gender"] == "Male")
    check(catalogBilingual(shown, "samaj").display("gu") == "ઉદાહરણ સમાજ")
    check(pendingProfileDisplay(profile, null) === profile)
    check(pendingProfileDisplay(shown, pending.copy(main=mapOf("samaj" to "Memon", "catalogSelectionEdit" to mapOf("samaj" to mapOf("mode" to "standard")))))["pendingCatalogOptions"] == emptyMap<String, Any?>())
    check(Regex("[0-9a-f-]{36}").matches(pending.token))
    println("10/10 pure Kotlin smoke assertions passed")
}
