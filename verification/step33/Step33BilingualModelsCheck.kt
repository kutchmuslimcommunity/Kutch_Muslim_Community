import com.kutchmuslim.enterprise.core.common.bilingual.BilingualText
import com.kutchmuslim.enterprise.features.family.FamilyGraph
import com.kutchmuslim.enterprise.features.publish.PublicationBilingualFields

fun main() {
    check(PublicationBilingualFields.allows("death", "nameOfDeceased"))
    check(!PublicationBilingualFields.allows("death", "mobile"))
    check(!PublicationBilingualFields.allows("job", "contact"))
    check(PublicationBilingualFields.spec("description")?.second == 1500)
    val english = mapOf("originalText" to "Javed", "nameEn" to "Javed", "nameGu" to "જાવેદ",
        "sourceLanguage" to "en", "counterpartStatus" to "manual")
    val father = mapOf("originalText" to "Saiyad", "nameEn" to "Saiyad", "nameGu" to "સૈયદ",
        "sourceLanguage" to "en", "counterpartStatus" to "manual")
    val family = FamilyGraph(listOf(mapOf(
        "memberId" to "12345678", "name" to "Javed", "surname" to "Saiyad",
        "bilingualFields" to mapOf("name" to english, "surname" to father),
        "fatherAadhaar" to "87654321", "fatherName" to "Mohammed"
    )))
    check(family.people["12345678"]?.displayName(true) == "જાવેદ સૈયદ")
    check(family.people["12345678"]?.displayName(false) == "Javed Saiyad")
    check(family.people["87654321"]?.displayName(true) == "Mohammed")
    val mixed = BilingualText.fromInput("Javed જાવેદ")
    check(mixed.sourceLanguage == "mixed")
    val noTranslation = BilingualText.fromInput("Javed")
    check(noTranslation.display("gu") == "Javed")
    println("STEP33_KOTLIN_MODELS_OK: 9 assertions")
}
