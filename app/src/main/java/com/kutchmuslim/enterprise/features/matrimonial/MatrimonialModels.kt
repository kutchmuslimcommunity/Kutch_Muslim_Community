
package com.kutchmuslim.enterprise.features.matrimonial

internal data class MatrimonialProfile(
    val uid: String,
    val memberId: String,
    val name: String,
    val surname: String,
    val gender: String,
    val age: String,
    val location: String,
    val samaj: String,
    val maritalStatus: String,
    val education: String,
    val occupation: String,
    val partnerLocation: String,
    val publicDetails: Map<String, String>,
    val cityVillage: String = "",
    val taluka: String = "",
    val phone: String = "",
    val own: Boolean = false,
    val available: Boolean = false
) {
    fun display(key: String, gu: Boolean): String {
        val language = if (gu) "gu" else "en"
        val catalog = com.kutchmuslim.enterprise.features.registration.RegistrationDisplayCatalog
        val raw = when (key) {
            "education" -> education; "occupation" -> occupation; "samaj" -> samaj
            "maritalStatus" -> maritalStatus; "gender" -> gender
            "location" -> return if (cityVillage.isNotBlank() || taluka.isNotBlank()) listOf(
                catalog.label("cityVillage", cityVillage, language, taluka), catalog.label("taluka", taluka, language)
            ).filter(String::isNotBlank).joinToString(" / ") else location
            else -> ""
        }
        return catalog.label(key, raw, language, taluka)
    }
    fun displayName(gu: Boolean): String {
        val suffix = if (gu) "Gu" else "En"
        return listOf(publicDetails["name$suffix"].orEmpty().ifBlank { name }, publicDetails["surname$suffix"].orEmpty().ifBlank { surname }).filter { it.isNotBlank() }.joinToString(" ")
    }
    val fullName: String
        get() = "$name $surname".trim()
}

internal data class MatrimonialPage(
    val profiles: List<MatrimonialProfile>,
    val nextCursor: String?
)

internal data class MatrimonialFilters(
    val query: String = "",
    val gender: String = "Male",
    val samaj: String = "",
    val ageBand: String = "",
    val marital: String = "",
    val education: String = ""
) {
    fun accepts(profile: MatrimonialProfile, selfUid: String): Boolean {
        if (gender != "All" && !profile.gender.equals(gender, true)) return false
        if (samaj.isNotBlank() && !profile.samaj.equals(samaj, true)) return false
        if (marital.isNotBlank() &&
            !profile.maritalStatus.equals(marital, true)) return false
        if (education.isNotBlank() &&
            !profile.education.equals(education, true)) return false

        if (ageBand.isNotBlank()) {
            val age = profile.age.toIntOrNull() ?: return false
            val matches = when (ageBand) {
                "18–25" -> age in 18..25
                "26–35" -> age in 26..35
                "36–45" -> age in 36..45
                "46+" -> age >= 46
                else -> true
            }
            if (!matches) return false
        }

        if (query.isNotBlank()) {
            val term = query.trim()
            if (listOf(
                    profile.fullName, profile.displayName(true), profile.displayName(false), profile.location,
                    profile.samaj, profile.education, profile.occupation,
                    profile.maritalStatus, profile.partnerLocation
                ).none { it.contains(term, true) } &&
                sequenceOf("location", "samaj", "education", "occupation", "maritalStatus")
                    .none { profile.display(it, true).contains(term, true) }) return false
        }
        return true
    }
}

internal data class MatrimonialUiState(
    val profiles: List<MatrimonialProfile>,
    val visible: List<MatrimonialProfile>,
    val loaded: Boolean,
    val loading: Boolean,
    val error: String?,
    val hasMore: Boolean,
    val filters: MatrimonialFilters,
    val sendingUid: String?,
    val contactNotice: String?
)

internal data class MatrimonialContactRequest(
    val id: String,
    val name: String,
    val status: String,
    val approvedMobile: String,
    val canViewPhotos: Boolean
)

internal data class MatrimonialContactPage(
    val requests: List<MatrimonialContactRequest>,
    val nextCursor: String?
)

internal data class MatrimonialApprovedPhoto(
    val title: String,
    val url: String
)

internal data class MatrimonialContactsState(
    val direction: String,
    val requests: List<MatrimonialContactRequest>,
    val loading: Boolean,
    val error: String?,
    val hasMore: Boolean,
    val approving: MatrimonialContactRequest?,
    val photos: List<MatrimonialApprovedPhoto>?,
    val photoLoading: Boolean
)
