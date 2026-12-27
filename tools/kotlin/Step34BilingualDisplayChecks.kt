package com.kutchmuslim.enterprise.features.shared

import com.kutchmuslim.enterprise.core.common.bilingual.BilingualText
import com.kutchmuslim.enterprise.features.home.HomeUpdate
import com.kutchmuslim.enterprise.features.home.localizedHomeUpdateType

private var checks = 0
private fun checkCase(title: String, passed: Boolean) {
    check(passed) { "FAILED: $title" }
    checks++
    println("PASS: $title")
}

private fun pair(raw: String, en: String, gu: String): Map<String, String> = mapOf(
    "originalText" to raw,
    "nameEn" to en,
    "nameGu" to gu,
    "sourceLanguage" to BilingualText.detectLanguage(raw),
    "counterpartStatus" to "manual"
)

fun main() {
    val title = pair("Job Vacancy", "Job Vacancy", "નોકરીની જગ્યા")
    val record = PublicRecord("job1", mapOf(
        "title" to "Job Vacancy",
        "description" to "Opening",
        "memberId" to "12345678",
        "phone" to "9876543210",
        "bilingualFields" to mapOf("title" to title)
    ))
    checkCase("English from stored pair", record.localizedText("title", "en") == "Job Vacancy")
    checkCase("Gujarati from stored pair", record.localizedText("title", "gu") == "નોકરીની જગ્યા")
    checkCase("Untranslated field falls back", record.localizedText("description", "gu") == "Opening")
    checkCase("First key prioritizes canonical populated field", record.localizedFirst("gu", "title", "description") == "નોકરીની જગ્યા")
    checkCase("Search English text", record.matchesAnyLanguage("vacancy", "title"))
    checkCase("Search Gujarati text", record.matchesAnyLanguage("નોકરી", "title"))
    checkCase("Search does not match unknown text", !record.matchesAnyLanguage("volunteer", "title"))
    checkCase("Identifiers are unchanged", record.text("memberId") == "12345678")
    checkCase("Phone text remains unchanged", record.text("phone") == "9876543210")
    val stale = PublicRecord("stale", mapOf("title" to "Different Title", "bilingualFields" to mapOf("title" to title)))
    checkCase("Stale translated metadata rejected", stale.localizedText("title", "gu") == "Different Title")
    val numeric = PublicRecord("num", mapOf("totalStudents" to 100))
    checkCase("Numeric fields retained", numeric.localizedText("totalStudents", "gu") == "100")
    val guPair = pair("ભુજ", "Bhuj", "ભુજ")
    val city = PublicRecord("city", mapOf("cityVillage" to "ભુજ", "bilingualFields" to mapOf("cityVillage" to guPair)))
    checkCase("Gujarati-original record shows English", city.localizedText("cityVillage", "en") == "Bhuj")
    val home = HomeUpdate("id", "Old Feed", "job", 0L,
        BilingualText.fromDocument(record.fields, "title"),
        BilingualText.fromInput("Opening"))
    checkCase("Home English feed", home.displayText("en") == "Job Vacancy — Opening")
    checkCase("Home Gujarati feed", home.displayText("gu") == "નોકરીની જગ્યા — Opening")
    checkCase("Home original legacy text preserved", HomeUpdate("old", "Legacy", "news", 0).displayText("gu") == "Legacy")
    checkCase("Home category Gujarati", localizedHomeUpdateType("death", "gu") == "અવસાન")
    checkCase("Home category English", localizedHomeUpdateType("job", "en") == "Job")
    println("TOTAL: $checks Kotlin bilingual display checks passed")
}
