package com.kutchmuslim.enterprise.features.registration

import com.kutchmuslim.enterprise.core.common.bilingual.BilingualText
import java.util.Locale

/** Capitalise each English name word while preserving the rest of the spelling and Gujarati script. */
internal fun capitaliseEnglishName(input: String): String {
    if (BilingualText.detectLanguage(input) != "en") return input
    return Regex("(?<![A-Za-z])[a-z]").replace(input) { hit ->
        hit.value.uppercase(Locale.ENGLISH)
    }
}

/** Separate surname is requested only for a married/widowed woman. */
internal fun RegForm.needsFatherSurnameInput(): Boolean =
    selected("gender") == "Female" && selected("maritalStatus") in setOf("Married", "Widowed")

/** The father's surname is inherited from Personal Details except for a married
 * or widowed woman, who enters her father's surname separately.
 */
internal fun RegForm.effectiveFatherSurname(): String =
    (if (needsFatherSurnameInput()) fatherSurname else surname).trim()

/** Use the already confirmed bilingual spelling; never transliterate a surname
 * again when it is inherited by a parent or spouse.
 */
internal fun RegForm.familySurnameDraft(): BilingualText? {
    val key = if (needsFatherSurnameInput()) "fatherSurname" else "surname"
    val actual = effectiveFatherSurname()
    return bilingualFields[key]?.takeIf { it.originalText == actual }
        ?: BilingualText.fromInput(actual)
}

private fun appendSurname(name: String, surname: String): String {
    val base = name.trim()
    val last = surname.trim()
    if (base.isEmpty()) return ""
    if (last.isEmpty() || base.equals(last, ignoreCase = true) ||
        base.endsWith(" $last", ignoreCase = true)) return base
    return "$base $last"
}

/** Mother's surname always follows her father's family surname field (read-only
 * in the UI), without duplicating an already-entered last name.
 */
internal fun RegForm.effectiveMotherName(): String =
    appendSurname(motherName, effectiveFatherSurname())

/** Combine already-entered bilingual portions without sending the name for translation
 * again. This preserves any manually corrected Gujarati spelling, word for word.
 */
private fun RegForm.combineExistingBilingual(parts: List<Pair<String, String>>): BilingualText {
    val nonempty = parts.filter { it.second.isNotBlank() }
    if (nonempty.isEmpty()) return BilingualText.fromInput("")
    val original = nonempty.map { it.second.trim() }
        .reduce(::appendSurname)
    val result = BilingualText.fromInput(original)
    if (result.sourceLanguage !in setOf("en", "gu")) return result

    val translated = nonempty.map { (field, raw) ->
        val source = bilingualFields[field]?.takeIf { it.originalText == raw.trim() }
            ?: BilingualText.fromInput(raw)
        if (result.sourceLanguage == "en") source.nameGu else source.nameEn
    }
    if (translated.any { it.isBlank() }) return result
    val exactTranslation = translated.reduce(::appendSurname)
    val target = if (result.sourceLanguage == "en") "gu" else "en"
    return if (BilingualText.detectLanguage(exactTranslation) == target)
        result.withManualCounterpart(exactTranslation)
    else result
}

/** Includes bilingual spellings as entered in Family Details; no new transliteration. */
internal fun RegForm.familyBilingualName(relation: String): BilingualText? {
    val surnameField = if (needsFatherSurnameInput()) "fatherSurname" else "surname"
    val surnameText = effectiveFatherSurname()
    val parts = when (relation) {
        "Father" -> listOf("fatherName" to fatherName, surnameField to surnameText)
        "Mother" -> listOf("motherName" to motherName, surnameField to surnameText)
        "Husband" -> if (selected("gender") == "Female" &&
            selected("maritalStatus") in setOf("Married", "Widowed"))
            listOf("husbandName" to husbandName, "husbandSurname" to husbandSurname) else return null
        "Wife" -> if (selected("gender") == "Male" &&
            selected("maritalStatus") == "Married")
            listOf("wifeName" to wifeName, "surname" to surname.trim()) else return null
        else -> return null
    }
    val result = combineExistingBilingual(parts)
    return result.takeIf { it.originalText.isNotBlank() }
}

internal data class LocallyEnteredRelative(
    val memberId: String,
    val name: String,
    val relation: String,
    val bilingual: BilingualText
)

/** Only reads unsaved form fields; never queries the server. */
internal fun RegForm.localRelativeById(id: String): LocallyEnteredRelative? {
    if (!id.matches(Regex("^[0-9]{8}$"))) return null
    return listOf("Father", "Mother", "Husband", "Wife")
        .mapNotNull { localRelativeByRelation(it) }
        .singleOrNull { it.memberId == id }
}

/** A relationship's expected gender is independent of the registrant's gender. */
internal fun expectedDependentGender(relation: String): String? = when (relation) {
    "Father", "Husband", "Son", "Brother", "Grandfather" -> "Male"
    "Mother", "Wife", "Daughter", "Sister", "Grandmother" -> "Female"
    else -> null // An unspecified relationship cannot establish gender.
}

/** Do not show an impossible spouse choice for this registration's gender. */
internal fun relationAllowedForRegistrant(gender: String, relation: String): Boolean =
    !(gender == "Male" && relation == "Husband" ||
      gender == "Female" && relation == "Wife")

/** Unsaved family details may be reused by relationship even without a Member ID.
 * Never manufacture an ID or imply that a local record is server-verified.
 */
internal fun RegForm.localRelativeByRelation(relation: String): LocallyEnteredRelative? {
    val memberId = when (relation) {
        "Father" -> fatherId
        "Mother" -> motherId
        "Husband" -> husbandId
        "Wife" -> wifeId
        else -> return null
    }
    val bilingual = familyBilingualName(relation) ?: return null
    return LocallyEnteredRelative(memberId, bilingual.originalText, relation, bilingual)
        .takeUnless { isLocallyDeceasedDependent(it.memberId, relation) }
}

/** A local Member ID already identified in Family Details cannot be assigned
 * a conflicting relation/gender by entering it again under Dependents.
 */
internal fun RegForm.localRelationConflict(memberId: String, relation: String): Boolean {
    val match = localRelativeById(memberId) ?: return false
    return relation.isNotBlank() && match.relation != relation
}

/** A deceased parent stays in Family Details but must never appear in Dependents.
 * IDs take priority, and the relationship also blocks an incorrectly entered ID.
 * An unknown life status is not treated as proof of death.
 */
internal fun RegForm.isLocallyDeceasedDependent(memberId: String, relation: String = ""): Boolean {
    val deadFather = selected("fatherAlive") == "No" &&
        ((fatherId.isNotBlank() && memberId == fatherId) || relation == "Father")
    val deadMother = selected("motherAlive") == "No" &&
        ((motherId.isNotBlank() && memberId == motherId) || relation == "Mother")
    return deadFather || deadMother
}
