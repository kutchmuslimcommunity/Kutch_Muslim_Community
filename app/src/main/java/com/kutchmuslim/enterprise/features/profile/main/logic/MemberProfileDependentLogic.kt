package com.kutchmuslim.enterprise.features.profile

import com.kutchmuslim.enterprise.core.common.bilingual.BilingualText
import com.kutchmuslim.enterprise.features.registration.RegistrationCatalog
import com.kutchmuslim.enterprise.features.registration.relationAllowedForRegistrant
import com.kutchmuslim.enterprise.features.registration.expectedDependentGender
import com.kutchmuslim.enterprise.features.registration.dependentFullName
import com.kutchmuslim.enterprise.features.registration.splitDependentFullName

/** Profile-specific adapter to registration's relationship rules. */
internal object MemberProfileDependentLogic {
    private val idPattern = Regex("^[0-9]{8}$")
    private val idKeys = linkedMapOf("Father" to "fatherAadhaar", "Mother" to "motherAadhaar",
        "Wife" to "wifeAadhaar", "Husband" to "husbandAadhaar")

    fun deceased(data: Map<String, Any?>, id: String, relation: String): Boolean =
        listOf("Father", "Mother").any { role ->
            data.str("is${role}Alive") == "No" && (relation == role ||
                (id.isNotBlank() && data.str(idKeys.getValue(role)) == id))
        }

    fun options(data: Map<String, Any?>) = RegistrationCatalog.dependentRelations.filter {
        relationAllowedForRegistrant(data.str("gender"), it.id) && !deceased(data, "", it.id)
    }

    fun eligible(data: Map<String, Any?>): Boolean = (currentAge(data.str("dob")) ?: -1) >= 18 &&
        data.str("monthlyIncome").isNotBlank() && data.str("monthlyIncome") != "No Income" &&
        data.str("occupation") !in setOf("Unemployed", "Student", "Housewife")

    fun validReference(data: Map<String, Any?>, row: Dependent, rows: List<Dependent>): Boolean {
        val id = row.memberId
        if (!idPattern.matches(id) || id == data.str("memberId") || rows.count { it.memberId == id } != 1 ||
            options(data).none { it.id == row.relation } || deceased(data, id, row.relation)) return false
        val roles = idKeys.filterValues { data.str(it) == id }.keys
        if (roles.isNotEmpty() && (roles.size != 1 || row.relation !in roles)) return false
        val knownId = idKeys[row.relation]?.let { data.str(it) }.orEmpty()
        return knownId.isBlank() || knownId == id
    }

    fun compatible(relation: String, gender: String?, lifeStatus: String): Boolean =
        lifeStatus != "deceased" && (expectedDependentGender(relation)?.let { it == gender } ?: true)

    fun inheritsSurname(relation: String) = relation in setOf("Son", "Daughter", "Wife")

    fun sameRows(a: List<Dependent>, b: List<Dependent>): Boolean =
        a.map { it.copy(registered = false) } == b.map { it.copy(registered = false) }

    fun validDraft(value: BilingualText?): Boolean {
        if (value == null) return true
        if (value.originalText.length > 100 || value.counterpart.length > 100) return false
        val target = if (value.sourceLanguage == "en") "gu" else "en"
        return value.counterpart.isBlank() || (value.sourceLanguage in setOf("en", "gu") && BilingualText.detectLanguage(value.counterpart) == target)
    }

    fun displayName(row: Dependent, language: String): String {
        if (row.givenDraft == null) return row.name
        return dependentFullName(row.givenDraft.display(language), row.surnameDraft?.display(language) ?: row.surname)
            .ifBlank { row.name }
    }

    fun nameParts(row: Dependent): Pair<String, String> =
        if (row.givenName.isNotBlank()) row.givenName to row.surname else splitDependentFullName(row.name)

    fun withName(row: Dependent, given: String, surname: String): Dependent = row.copy(
        name = dependentFullName(given, surname), givenName = given, surname = surname, registered = false,
        givenDraft = row.givenDraft?.takeIf { it.originalText == given.trim() } ?: BilingualText.fromInput(given),
        surnameDraft = row.surnameDraft?.takeIf { it.originalText == surname.trim() } ?: BilingualText.fromInput(surname))

    fun local(data: Map<String, Any?>, relation: String): Dependent? {
        val key = idKeys[relation] ?: return null
        val id = data.str(key)
        if (deceased(data, id, relation)) return null
        val status = data.str("maritalStatus")
        val gender = data.str("gender")
        if (relation == "Wife" && (gender != "Male" || status != "Married")) return null
        if (relation == "Husband" && (gender != "Female" || status !in setOf("Married", "Widowed"))) return null
        val parentSurname = if (gender == "Female" && status in setOf("Married", "Widowed"))
            data.str("fatherSurname") else data.str("surname")
        val (given, last) = when (relation) {
            "Father" -> data.str("fatherName") to parentSurname
            "Mother" -> data.str("motherGivenName").ifBlank { data.str("motherName") } to parentSurname
            "Wife" -> data.str("wifeName") to data.str("surname")
            else -> data.str("husbandName") to data.str("husbandSurname")
        }
        if (given.isBlank()) return null
        val givenKey = when (relation) {
            "Mother" -> if (data.str("motherGivenName").isNotBlank()) "motherGivenName" else "motherName"
            else -> relation.lowercase() + "Name"
        }
        val surnameKey = when (relation) {
            "Husband" -> "husbandSurname"
            "Father", "Mother" -> if (gender == "Female" && status in setOf("Married", "Widowed")) "fatherSurname" else "surname"
            else -> "surname"
        }
        return withName(Dependent(memberId = id.takeIf(idPattern::matches).orEmpty(), relation = relation,
            givenDraft = BilingualText.fromDocument(data, givenKey), surnameDraft = BilingualText.fromDocument(data, surnameKey)), given, last)
    }
}
