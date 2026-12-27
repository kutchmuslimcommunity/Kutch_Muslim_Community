package com.kutchmuslim.enterprise.features.registration

import com.kutchmuslim.enterprise.core.common.bilingual.BilingualText

/** Dependent given name and surname are separate form values, even without an ID. */
internal data class DependentNameParts(
    val name: String,
    val surname: String,
    val nameDraft: BilingualText,
    val surnameDraft: BilingualText
)

internal fun dependentFullName(name: String, surname: String): String {
    val given = name.trim()
    val last = surname.trim()
    if (given.isEmpty()) return ""
    if (last.isEmpty() || given.equals(last, ignoreCase = true) ||
        given.endsWith(" $last", ignoreCase = true)) return given
    return "$given $last"
}

/** Existing member lookup exposes only full name; split the last word as an
 * editable suggested surname, without claiming it is authoritative.
 */
internal fun splitDependentFullName(fullName: String): Pair<String, String> {
    val normalized = fullName.trim().replace(Regex("\\s+"), " ")
    val separator = normalized.lastIndexOf(' ')
    return if (separator <= 0) normalized to ""
        else normalized.substring(0, separator) to normalized.substring(separator + 1)
}

internal fun RegForm.isChildDependent(index: Int): Boolean =
    dependentRelations.getOrNull(index) in setOf("Son", "Daughter")

/** The child's surname is always inherited from the registrant's exact spelling. */
internal fun RegForm.dependentSurname(index: Int): String =
    if (isChildDependent(index)) surname.trim()
    else dependentSurnames.getOrNull(index).orEmpty().trim()

internal fun RegForm.inheritChildSurname(index: Int) {
    if (!isChildDependent(index) || index !in dependentSurnames.indices) return
    dependentSurnames[index] = surname.trim()
    val confirmed = bilingualFields["surname"]
        ?.takeIf { it.originalText == surname.trim() }
        ?: BilingualText.fromInput(surname)
    bilingualFields["dependentSurname:$index"] = confirmed
    updateDependentPayloadName(index)
}

internal fun RegForm.dependentFullName(index: Int): String = dependentFullName(
    dependentGivenNames.getOrNull(index).orEmpty(), dependentSurname(index)
)

/** Exact inherited Gujarati text comes from Family Details' saved drafts. */
internal fun RegForm.familyDependentParts(relation: String): DependentNameParts? {
    val surnameKey = if (needsFatherSurnameInput()) "fatherSurname" else "surname"
    val (givenKey, given, lastKey, last) = when (relation) {
        "Father" -> listOf("fatherName", fatherName, surnameKey, effectiveFatherSurname())
        "Mother" -> listOf("motherName", motherName, surnameKey, effectiveFatherSurname())
        "Wife" -> if (selected("gender") == "Male" && selected("maritalStatus") == "Married")
            listOf("wifeName", wifeName, "surname", surname) else return null
        "Husband" -> if (selected("gender") == "Female" && selected("maritalStatus") in setOf("Married", "Widowed"))
            listOf("husbandName", husbandName, "husbandSurname", husbandSurname) else return null
        else -> return null
    }
    if (given.isBlank()) return null
    fun draft(key: String, raw: String) = bilingualFields[key]
        ?.takeIf { it.originalText == raw.trim() } ?: BilingualText.fromInput(raw)
    return DependentNameParts(given.trim(), last.trim(), draft(givenKey, given), draft(lastKey, last))
}

internal fun RegForm.applyDependentNameParts(index: Int, parts: DependentNameParts) {
    if (index !in dependentIds.indices) return
    dependentGivenNames[index] = parts.name
    dependentSurnames[index] = parts.surname
    bilingualFields["dependent:$index"] = parts.nameDraft
    bilingualFields["dependentSurname:$index"] = parts.surnameDraft
    updateDependentPayloadName(index)
}

internal fun RegForm.clearDependentNameParts(index: Int) {
    if (index in dependentGivenNames.indices) dependentGivenNames[index] = ""
    if (index in dependentSurnames.indices) dependentSurnames[index] = ""
    bilingualFields.remove("dependent:$index")
    bilingualFields.remove("dependentSurname:$index")
}

internal fun RegForm.updateDependentPayloadName(index: Int) {
    val id = dependentIds.getOrNull(index).orEmpty()
    if (id.matches(Regex("^[0-9]{8}$"))) {
        dependentNames[id] = dependentFullName(index)
    }
}

/** Build the legacy full-name Firebase payload from the two independent inputs.
 * Preserve exact manually adjusted English/Gujarati spellings where both are known.
 */
internal fun RegForm.dependentFullBilingual(index: Int): BilingualText? {
    val name = dependentGivenNames.getOrNull(index).orEmpty()
    val surname = dependentSurname(index)
    val full = dependentFullName(index)
    if (full.isBlank()) return null
    val result = BilingualText.fromInput(full)
    val nameDraft = bilingualFields["dependent:$index"]
        ?.takeIf { it.originalText == name.trim() } ?: BilingualText.fromInput(name)
    val surnameKey = if (isChildDependent(index)) "surname" else "dependentSurname:$index"
    val surnameDraft = bilingualFields[surnameKey]
        ?.takeIf { it.originalText == surname.trim() } ?: BilingualText.fromInput(surname)
    val translatedName = if (result.sourceLanguage == "en") nameDraft.nameGu else nameDraft.nameEn
    val translatedSurname = if (result.sourceLanguage == "en") surnameDraft.nameGu else surnameDraft.nameEn
    if (result.sourceLanguage !in setOf("en", "gu") || translatedName.isBlank() ||
        (surname.isNotBlank() && translatedSurname.isBlank())) return result
    val other = dependentFullName(translatedName, translatedSurname)
    if (BilingualText.detectLanguage(other) != if (result.sourceLanguage == "en") "gu" else "en")
        return result
    return result.withManualCounterpart(other)
}
