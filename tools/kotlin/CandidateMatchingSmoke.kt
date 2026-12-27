package com.kutchmuslim.enterprise.features.jobs

import com.kutchmuslim.enterprise.features.directory.DirectoryProfile
import com.kutchmuslim.enterprise.features.profile.careerRoles
import com.kutchmuslim.enterprise.features.profile.careerSkills

/** Runs against actual production Kotlin sources; no Android or network dependencies. */
fun main() {
    val base = DirectoryProfile("test_candidate_a", "", "Example", "Candidate", "", "",
        "Bhuj / Kutch", "Example Samaj", "Truck Driver", "", "Primary", "career")
    val detailed = base.copy(publicDetails = mapOf(
        "occupation" to "Driver", "skills" to "Heavy Vehicle Driving, Route Planning",
        "preferredLocation" to "Gandhidham", "careerEducation" to "ITI · Automotive",
        "employmentType" to "Full-time", "workMode" to "On-site", "availability" to "Immediately",
        "careerExperience" to "10 years · 1 months", "careerITSkills" to "MS Excel",
        "careerEmail" to "private@example.test", "currentPayAmount" to "999999"
    ))
    var passed = 0
    fun verify(label: String, condition: Boolean) {
        check(condition) { label }
        passed++
        println("PASS $label")
    }
    verify("empty filter retains basic census candidate", base.matchesCandidateFilters(CandidateFilters()))
    verify("case insensitive English role", detailed.matchesCandidateFilters(CandidateFilters(role = "TRUCK driver")))
    verify("Gujarati role aliases", detailed.matchesCandidateFilters(CandidateFilters(role = "ટ્રક ડ્રાઇવર")))
    verify("Gujarati stored role searchable in English", base.copy(title = "ટ્રક ડ્રાઇવર").matchesCandidateFilters(CandidateFilters(role = "Truck Driver")))
    verify("Gujarati skill aliases", detailed.matchesCandidateFilters(CandidateFilters(skills = "ભારે વાહન ચલાવવું")))
    verify("multi-term skill filter", detailed.matchesCandidateFilters(CandidateFilters(skills = "heavy route")))
    verify("missing skill fails AND search", !detailed.matchesCandidateFilters(CandidateFilters(skills = "heavy plumbing")))
    verify("IT skill summary included", detailed.matchesCandidateFilters(CandidateFilters(skills = "એમએસ એક્સેલ")))
    verify("current location bilingual", detailed.matchesCandidateFilters(CandidateFilters(location = "ભુજ")))
    verify("preferred location bilingual", detailed.matchesCandidateFilters(CandidateFilters(preferredLocation = "ગાંધીધામ")))
    verify("preferred and current location separate", !detailed.matchesCandidateFilters(CandidateFilters(preferredLocation = "Bhuj")))
    verify("structured education summary included", detailed.matchesCandidateFilters(CandidateFilters(education = "ITI")))
    verify("basic registration education fallback", base.matchesCandidateFilters(CandidateFilters(education = "primary")))
    verify("no inferred specialized qualification", !base.matchesCandidateFilters(CandidateFilters(education = "ITI")))
    verify("all selected filters required", detailed.matchesCandidateFilters(CandidateFilters(role = "Driver", location = "Bhuj", samaj = "Example", employmentType = "પૂર્ણ સમય", workMode = "ઓફિસમાં", availability = "તરત")))
    verify("incompatible option fails", !detailed.matchesCandidateFilters(CandidateFilters(role = "Driver", workMode = "Remote")))
    verify("no private field matching", !detailed.matchesCandidateFilters(CandidateFilters(skills = "private@example.test")))
    verify("missing preference not guessed", !base.matchesCandidateFilters(CandidateFilters(workMode = "Remote")))
    verify("Gujarati duration and digits", detailed.matchesCandidateFilters(CandidateFilters(experience = "૧૦ વર્ષ")))
    verify("1 year does not match 10 years plus 1 month", !detailed.matchesCandidateFilters(CandidateFilters(experience = "1 year")))
    verify("fresher Gujarati", detailed.copy(publicDetails = mapOf("careerExperience" to "Fresher")).matchesCandidateFilters(CandidateFilters(experience = "નવો ઉમેદવાર")))
    verify("non-career record excluded", !base.copy(type = "matrimonial").matchesCandidateFilters(CandidateFilters()))
    verify("punctuation only does not match all", !base.matchesCandidateFilters(CandidateFilters(role = "---")))
    val filters = CandidateFilters(role = "Driver", experience = "10 years")
    verify("filter restoration round trip", CandidateFilters.fromValues(filters.values()) == filters && filters.activeCount == 2)
    verify("filter restoration bounded", CandidateFilters.fromValues(listOf("x".repeat(120))).role.length == 100)
    val prior = base.copy(uid = "test_previous", title = "Mason")
    val removed = base.copy(uid = "test_removed")
    val cached = mergeCandidatePage(listOf(prior), listOf(base, removed))
    val live = mergeCandidatePage(listOf(prior), listOf(detailed))
    verify("cached page initially shown", cached.size == 3)
    verify("live page replaces stale cached rows", live == listOf(prior, detailed))
    verify("latest duplicate identity wins without duplicating row", mergeCandidatePage(listOf(base), listOf(detailed)) == listOf(detailed))
    verify("empty live page removes its cached rows", mergeCandidatePage(listOf(prior), emptyList()) == listOf(prior))
    verify("catalog role IDs unique", careerRoles.map { it.id }.distinct().size == careerRoles.size)
    verify("catalog skill IDs unique", careerSkills.map { it.id }.distinct().size == careerSkills.size)
    verify("new trade searchable", base.copy(title = "Solar Technician").matchesCandidateFilters(CandidateFilters(role = "સોલર ટેક્નિશિયન")))
    println("CandidateMatchingSmoke: $passed passed")
}
