package com.kutchmuslim.enterprise.features.jobs

import com.kutchmuslim.enterprise.features.directory.DirectoryProfile
import com.kutchmuslim.enterprise.features.profile.SpecialChoice
import com.kutchmuslim.enterprise.features.profile.careerLocations
import com.kutchmuslim.enterprise.features.profile.careerPreferredLocations
import com.kutchmuslim.enterprise.features.profile.careerProfileSpecs
import com.kutchmuslim.enterprise.features.profile.careerRoles
import com.kutchmuslim.enterprise.features.profile.careerSkills
import java.text.Normalizer
import java.util.Locale

/** Local filters over already authorized, loaded directory rows. No private reads. */
internal data class LegacyCandidateFilters(
    val role: String = "",
    val skills: String = "",
    val location: String = "",
    val preferredLocation: String = "",
    val education: String = "",
    val samaj: String = "",
    val employmentType: String = "",
    val workMode: String = "",
    val availability: String = "",
    val experience: String = ""
) {
    fun values(): List<String> = listOf(role, skills, location, preferredLocation, education,
        samaj, employmentType, workMode, availability, experience)

    val activeCount: Int get() = values().count { it.isNotBlank() }

    companion object {
        fun fromValues(values: List<String>): LegacyCandidateFilters {
            val v = (0..9).map { values.getOrNull(it).orEmpty().take(100).trim() }
            return LegacyCandidateFilters(v[0], v[1], v[2], v[3], v[4], v[5], v[6], v[7], v[8], v[9])
        }
    }
}

private val separators = Regex("[^\\p{L}\\p{M}\\p{N}]+")
private fun normalized(value: String): String = Normalizer.normalize(value, Normalizer.Form.NFKC)
    .lowercase(Locale.ROOT).map { ch ->
        if (ch in '૦'..'૯') ('0'.code + ch.code - '૦'.code).toChar() else ch
    }.joinToString("").replace(separators, " ").trim()

private data class LegacyAlias(val forms: List<String>)
private fun aliases(choices: List<SpecialChoice>): List<LegacyAlias> = choices.map {
    LegacyAlias(listOf(it.id, it.en, it.gu).map(::normalized).filter(String::isNotBlank).distinct())
}

private val roles by lazy { aliases(careerRoles) }
private val skills by lazy { aliases(careerSkills) }
private val places by lazy { aliases((careerPreferredLocations + careerLocations).distinctBy { it.id }) }
private val specs by lazy { careerProfileSpecs().associate { it.key to aliases(it.choices) } }

private fun hasPhrase(value: String, phrase: String): Boolean =
    " $value ".contains(" $phrase ")

private fun searchable(values: List<String>, catalog: List<LegacyAlias>): String {
    val original = normalized(values.joinToString(" "))
    if (original.isBlank() || catalog.isEmpty()) return original
    val extra = catalog.asSequence().filter { alias -> alias.forms.any { hasPhrase(original, it) } }
        .flatMap { it.forms.asSequence() }.distinct().joinToString(" ")
    return "$original $extra"
}

private fun matches(query: String, values: List<String>, catalog: List<LegacyAlias> = emptyList()): Boolean {
    if (query.isBlank()) return true
    val terms = normalized(query).split(' ').filter(String::isNotBlank)
    if (terms.isEmpty()) return false
    val search = searchable(values, catalog)
    // Partial text search, with every search term required within the chosen field group.
    return terms.all { term ->
        if (term.all(Char::isDigit)) hasPhrase(search, term) else search.contains(term)
    }
}

private fun matchesExperience(query: String, value: String): Boolean {
    if (query.isBlank()) return true
    fun durationWords(text: String): String = normalized(text)
        .replace(Regex("\\byears?\\b"), "year").replace(Regex("\\bmonths?\\b"), "month")
        .replace("વર્ષ", "year").replace("મહિના", "month").replace("મહિનો", "month")
    val wanted = durationWords(query)
    val available = durationWords(searchable(listOf(value), specs["experience"].orEmpty()))
    return wanted.isNotBlank() && hasPhrase(available, wanted)
}

/** Replace a page on its live emission; preserve order and unique identities. */
internal fun legacyMergeCandidatePage(preceding: List<DirectoryProfile>, page: List<DirectoryProfile>): List<DirectoryProfile> {
    val byUid = LinkedHashMap<String, DirectoryProfile>()
    (preceding + page).forEach { byUid[it.uid] = it }
    return byUid.values.toList()
}

/** All selected criteria must match; missing data does not imply a match. */
internal fun DirectoryProfile.legacyMatchesCandidateFilters(filters: LegacyCandidateFilters): Boolean {
    if (type != "career") return false
    fun detail(key: String) = publicDetails[key].orEmpty()
    return matches(filters.role, listOf(title, detail("occupation"), detail("jobTitleEn"), detail("jobTitleGu"), detail("designation"), detail("designationEn"), detail("designationGu"), detail("currentRole"), detail("currentRoleEn"), detail("currentRoleGu")), roles) &&
        matches(filters.skills, listOf(detail("skills"), detail("careerITSkills")), skills) &&
        matches(filters.location, listOf(location), places) &&
        matches(filters.preferredLocation, listOf(detail("preferredLocation"), detail("preferredLocationEn"), detail("preferredLocationGu")), places) &&
        matches(filters.education, listOf(education, detail("educationEn"), detail("educationGu"), detail("qualifications"), detail("careerEducation"))) &&
        matches(filters.samaj, listOf(samaj)) &&
        matches(filters.employmentType, listOf(detail("employmentType")), specs["employmentType"].orEmpty()) &&
        matches(filters.workMode, listOf(detail("workMode")), specs["workMode"].orEmpty()) &&
        matches(filters.availability, listOf(detail("availability")), specs["availability"].orEmpty()) &&
        matchesExperience(filters.experience, detail("careerExperience"))
}
