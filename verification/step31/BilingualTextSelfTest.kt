import com.kutchmuslim.enterprise.core.common.bilingual.BilingualText

fun main() {
    check(BilingualText.detectLanguage("Javed Saiyad") == "en")
    check(BilingualText.detectLanguage("જાવેદ સૈયદ") == "gu")
    check(BilingualText.detectLanguage("જાવેદ Javed") == "mixed")
    check(BilingualText.detectLanguage("9876543210") == "undetermined")
    val en = BilingualText.fromInput(" Javed ")
    check(en.originalText == "Javed" && en.nameEn == "Javed")
    val converted = en.withSuggestion("જાવેદ")
    check(converted.display("gu") == "જાવેદ")
    check(converted.display("en") == "Javed")
    check(converted.withSuggestion("Javed").counterpartStatus == "unavailable")
    val manual = converted.withManualCounterpart("જાવેદ સૈયદ")
    check(manual.counterpartStatus == "manual")
    check(manual.withSuggestion("જાવેદ").nameGu == "જાવેદ સૈયદ")
    val gu = BilingualText.fromInput("ભુજ").withSuggestion("Bhuj")
    check(gu.display("en") == "Bhuj")
    check(gu.display("gu") == "ભુજ")
    check(gu.toPayload()["originalText"] == "ભુજ")
    check(en.display("gu") == "Javed") // honest fallback rather than invented text
    val doc = mapOf<String, Any>("name" to "Javed",
        "bilingualFields" to mapOf("name" to converted.toPayload()))
    check(BilingualText.fromDocument(doc, "name").display("gu") == "જાવેદ")
    check(BilingualText.fromDocument(doc + ("name" to "Changed"), "name")
        .display("gu") == "Changed")
    check(BilingualText.fromDocument(mapOf("name" to "Legacy"), "name")
        .display("gu") == "Legacy")
    println("PASS: 18 bilingual Kotlin model assertions")
}
