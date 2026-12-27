import com.kutchmuslim.enterprise.core.common.bilingual.BilingualText
import com.kutchmuslim.enterprise.features.profile.ProfileBilingualFields

fun main() {
    val name = BilingualText.fromInput("Javed")
    check(name.sourceLanguage == "en")
    check(name.withSuggestion("જાવેદ").display("gu") == "જાવેદ")
    check(name.withSuggestion("Wrong").counterpartStatus == "unavailable")
    val gu = BilingualText.fromInput("ભુજ")
    check(gu.withManualCounterpart("Bhuj").display("en") == "Bhuj")
    check(gu.withManualCounterpart("Bhuj").withSuggestion("Incorrect").nameEn == "Bhuj")
    val saved = mapOf("bio" to "Hello!", "bilingualFields" to mapOf("bio" to mapOf(
        "originalText" to "Hello!", "nameEn" to "Hello!", "nameGu" to "નમસ્તે!",
        "sourceLanguage" to "en", "counterpartStatus" to "manual")))
    check(BilingualText.fromDocument(saved,"bio").display("gu") == "નમસ્તે!")
    check(BilingualText.fromDocument(saved + ("bio" to "Changed"),"bio").display("gu") == "Changed")
    check(BilingualText.detectLanguage("English ગુજરાતી") == "mixed")
    check(ProfileBilingualFields.mainSpec("mobile") == null)
    check(ProfileBilingualFields.mainSpec("name")?.first == "name")
    check(ProfileBilingualFields.mainSpec("bio")?.first == "description")
    check(ProfileBilingualFields.specializedSpec("career", "careerObjective") != null)
    check(ProfileBilingualFields.specializedSpec("lawyer", "registrationNumber") == null)
    println("Step 32 Kotlin data-contract checks passed: 13")
}
