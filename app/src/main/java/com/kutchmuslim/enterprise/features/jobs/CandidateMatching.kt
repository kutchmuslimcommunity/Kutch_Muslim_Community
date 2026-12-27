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
internal data class CandidateFilters(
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
        fun fromValues(values: List<String>): CandidateFilters {
            val v = (0..9).map { values.getOrNull(it).orEmpty().take(100).trim() }
            return CandidateFilters(v[0], v[1], v[2], v[3], v[4], v[5], v[6], v[7], v[8], v[9])
        }
    }
}

private val separators = Regex("[^\\p{L}\\p{M}\\p{N}]+")
private fun normalized(value: String): String {
    val lower = Normalizer.normalize(value, Normalizer.Form.NFKC).lowercase(Locale.ROOT)
    val digits = if (lower.any { it in '૦'..'૯' }) buildString(lower.length) {
        for (ch in lower) append(if (ch in '૦'..'૯') ('0'.code + ch.code - '૦'.code).toChar() else ch)
    } else lower
    return digits.replace(separators, " ").trim()
}

private data class Alias(val forms: List<String>) { val padded = forms.map { " $it " } }
private fun aliases(choices: List<SpecialChoice>): List<Alias> = choices.map {
    Alias(listOf(it.id, it.en, it.gu).map(::normalized).filter(String::isNotBlank).distinct())
}

private val roles by lazy { aliases(careerRoles) }
private val skills by lazy { aliases(careerSkills) }
private val places by lazy { aliases((careerPreferredLocations + careerLocations).distinctBy { it.id }) }
private val specs by lazy { careerProfileSpecs().associate { it.key to aliases(it.choices) } }

private fun hasPhrase(value: String, phrase: String): Boolean =
    " $value ".contains(" $phrase ")

private fun searchable(values: List<String>, catalog: List<Alias>): String {
    val original = normalized(values.joinToString(" "))
    if (original.isBlank() || catalog.isEmpty()) return original
    val paddedOriginal = " $original "
    val extra = catalog.asSequence().filter { alias -> alias.padded.any { paddedOriginal.contains(it) } }
        .flatMap { it.forms.asSequence() }.distinct().joinToString(" ")
    return "$original $extra"
}

private class PreparedTextQuery(query: String) {
    private val inactive = query.isBlank()
    private val terms by lazy {
        normalized(query).split(' ').filter(String::isNotBlank).map { it to it.all(Char::isDigit) }
    }
    inline fun matches(values: () -> List<String>, catalog: () -> List<Alias> = { emptyList() }): Boolean {
        if (inactive) return true
        if (terms.isEmpty()) return false
        val search = searchable(values(), catalog())
        return terms.all { (term, numeric) ->
            if (numeric) hasPhrase(search, term) else search.contains(term)
        }
    }
}

private val yearsPattern = Regex("\\byears?\\b")
private val monthsPattern = Regex("\\bmonths?\\b")
private fun durationWords(text: String): String = normalized(text)
    .replace(yearsPattern, "year").replace(monthsPattern, "month")
    .replace("વર્ષ", "year").replace("મહિના", "month").replace("મહિનો", "month")

/** Replace a page on its live emission; preserve order and unique identities. */
internal fun mergeCandidatePage(preceding: List<DirectoryProfile>, page: List<DirectoryProfile>): List<DirectoryProfile> {
    val byUid = LinkedHashMap<String, DirectoryProfile>()
    (preceding + page).forEach { byUid[it.uid] = it }
    return byUid.values.toList()
}

/** Compiles only the selected query, not private/member data. One instance per filter pass. */
internal class PreparedCandidateFilters(private val filters: CandidateFilters) {
    private val role = PreparedTextQuery(filters.role)
    private val skillsQuery = PreparedTextQuery(filters.skills)
    private val location = PreparedTextQuery(filters.location)
    private val preferredLocation = PreparedTextQuery(filters.preferredLocation)
    private val education = PreparedTextQuery(filters.education)
    private val samaj = PreparedTextQuery(filters.samaj)
    private val employmentType = PreparedTextQuery(filters.employmentType)
    private val workMode = PreparedTextQuery(filters.workMode)
    private val availability = PreparedTextQuery(filters.availability)
    private val experience by lazy { durationWords(filters.experience) }

    fun accepts(person: DirectoryProfile): Boolean = with(person) {
        if (type != "career") return@with false
        fun detail(key: String) = publicDetails[key].orEmpty()
        this@PreparedCandidateFilters.role.matches({ listOf(title, detail("occupation"), detail("jobTitleEn"), detail("jobTitleGu"), detail("designation"), detail("designationEn"), detail("designationGu"), detail("currentRole"), detail("currentRoleEn"), detail("currentRoleGu")) }, { roles }) &&
            this@PreparedCandidateFilters.skillsQuery.matches({ listOf(detail("skills"), detail("careerITSkills")) }, { skills }) &&
            this@PreparedCandidateFilters.location.matches({ listOf(person.location) }, { places }) &&
            this@PreparedCandidateFilters.preferredLocation.matches({ listOf(detail("preferredLocation"), detail("preferredLocationEn"), detail("preferredLocationGu")) }, { places }) &&
            this@PreparedCandidateFilters.education.matches({ listOf(person.education, detail("educationEn"), detail("educationGu"), detail("qualifications"), detail("careerEducation")) }) &&
            this@PreparedCandidateFilters.samaj.matches({ listOf(person.samaj) }) &&
            this@PreparedCandidateFilters.employmentType.matches({ listOf(detail("employmentType")) }, { specs["employmentType"].orEmpty() }) &&
            this@PreparedCandidateFilters.workMode.matches({ listOf(detail("workMode")) }, { specs["workMode"].orEmpty() }) &&
            this@PreparedCandidateFilters.availability.matches({ listOf(detail("availability")) }, { specs["availability"].orEmpty() }) &&
            (filters.experience.isBlank() || (experience.isNotBlank() && hasPhrase(
                durationWords(searchable(listOf(detail("careerExperience")), specs["experience"].orEmpty())), experience)))
    }
}

internal fun DirectoryProfile.matchesCandidateFilters(filters: CandidateFilters): Boolean =
    PreparedCandidateFilters(filters).accepts(this)
