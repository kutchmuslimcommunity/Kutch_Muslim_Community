package com.kutchmuslim.enterprise.core.authentication

import com.google.firebase.firestore.FirebaseFirestore
import com.kutchmuslim.enterprise.core.common.bilingual.BilingualText
import com.google.firebase.functions.FirebaseFunctions
import kotlinx.coroutines.tasks.await
import java.text.Normalizer
import java.util.Locale

/** The registration form never sends the complete 12-digit Aadhaar number. */
data class RegistrationData(
    val memberId: String,
    val name: String,
    val surname: String,
    val dob: String,
    val mobile: String,
    val gender: String,
    val bloodGroup: String,
    val maritalStatus: String,
    val hasDisability: String,
    val disabilityType: String,
    val disabilityPercentage: String,
    val contactForBloodDonation: String,
    val interestedInMarriage: String,
    val showPhotoInMatrimonial: String,
    val fatherName: String,
    val fatherSurname: String,
    val fatherAadhaar: String,
    val fatherMobile: String,
    val isFatherAlive: String,
    val motherName: String,
    val motherGivenName: String,
    val motherSurname: String,
    val motherAadhaar: String,
    val isMotherAlive: String,
    val husbandName: String,
    val husbandSurname: String,
    val husbandAadhaar: String,
    val wifeName: String,
    val wifeSurname: String,
    val wifeAadhaar: String,
    val brotherName: String,
    val brotherMobile: String,
    val taluka: String,
    val cityVillage: String,
    val samaj: String,
    val education: String,
    val islamicQualification: String,
    val occupation: String,
    val lookingForJob: String,
    val monthlyIncome: String,
    val isNri: String,
    val dependentIds: List<String>,
    val otherValues: Map<String, NewRegistrationOption>,
    val selectedCatalogIds: Map<String, String>,
    val photoJpeg: ByteArray?,
    val dependentNamesById: Map<String, String> = emptyMap(),
    val dependentGivenNamesById: Map<String, String> = emptyMap(),
    val dependentSurnamesById: Map<String, String> = emptyMap(),
    val dependentRelationsById: Map<String, String> = emptyMap(),
    val dependentBilingualNamesById: Map<String, BilingualText> = emptyMap(),
    val dependentBilingualGivenNamesById: Map<String, BilingualText> = emptyMap(),
    val dependentBilingualSurnamesById: Map<String, BilingualText> = emptyMap(),
    val bilingualFields: Map<String, BilingualText> = emptyMap()
)

data class NewRegistrationOption(
    val originalText: String,
    val nameEn: String,
    val nameGu: String,
    val sourceLanguage: String,
    val scope: String = ""
)

data class SharedRegistrationOption(
    val id: String,
    val category: String,
    val en: String,
    val gu: String,
    val scope: String,
    val verified: Boolean
)

data class RegistrationMemberLookup(
    val memberId: String,
    val fullName: String,
    val gender: String?,
    val age: Int?,
    val givenName: String,
    val surname: String,
    val source: String,
    val lifeStatus: String,
    val verifiedIdentity: Boolean,
    val givenDraft: BilingualText,
    val surnameDraft: BilingualText
)

class ConflictingFamilyReferenceException : IllegalStateException(
    "Multiple family records disagree. Please verify the details manually."
)

/** An editable suggestion from another census record, never independent identity proof. */
data class RegistrationReverseRelative(
    val relation: String,
    val memberId: String,
    val givenName: String,
    val surname: String,
    val givenDraft: BilingualText,
    val surnameDraft: BilingualText
)

data class RegistrationReversePrefill(
    val gender: String,
    val maritalStatus: String?,
    val relatives: List<RegistrationReverseRelative>,
    val givenDraft: BilingualText?,
    val surnameDraft: BilingualText?
)

data class RegistrationOutcome(
    val memberId: String,
    val photoUploaded: Boolean
)

class RegistrationRepository(
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance(),
    private val functions: FirebaseFunctions = FirebaseFunctions.getInstance("asia-south1")
) {
    companion object {
        private val idPattern = Regex("^[0-9]{8}$")
        private val mobilePattern = Regex("^[0-9]{10}$")
        private val dobPattern = Regex("^[0-9]{2}/[0-9]{2}/[0-9]{4}$")
        private const val FOUNDER_ID = "10527658"
    }

    private fun normal(value: String): String = Normalizer
        .normalize(value.trim(), Normalizer.Form.NFKC)
        .lowercase(Locale.ROOT)
        .replace(Regex("[\\s._-]+"), "")

    /** Public, allowlisted catalogs for unauthenticated census registration.
     * The server publishes only moderated options, never private Firestore documents.
     * Bundled defaults remain available if the staging endpoint is disabled.
     */
    suspend fun listSharedOptions(): List<SharedRegistrationOption> {
        val payload = try {
            functions.getHttpsCallable("listCommunityRegistrationCatalogV2")
                .call(emptyMap<String, Any>()).await().data as? Map<*, *>
        } catch (_: Exception) {
            return emptyList()
        }
        val raw = payload?.get("options") as? List<*> ?: return emptyList()
        val options = raw.mapNotNull { value ->
            val item = value as? Map<*, *> ?: return@mapNotNull null
            val category = (item["category"] as? String).orEmpty()
            val english = (item["en"] as? String).orEmpty()
            val id = (item["id"] as? String).orEmpty()
            if (category.isBlank() || english.isBlank() || id.isBlank()) return@mapNotNull null
            SharedRegistrationOption(id, category, english,
                (item["gu"] as? String).orEmpty().ifBlank { english },
                (item["scope"] as? String).orEmpty(), item["verified"] == true)
        }
        return options.distinctBy { "${it.category}|${it.scope}|${normal(it.en)}" }
    }

    /**
     * Family references are NOT directory searches. Works for activated,
     * census-only and unregistered-but-mentioned relatives. The Firebase
     * callable returns only names, gender and life status, with provenance.
     * A reference-only result must never be treated as verified identity.
     */
    suspend fun lookupMember(
        id: String,
        registrantMemberId: String,
        relation: String
    ): RegistrationMemberLookup? {
        require(idPattern.matches(id) && idPattern.matches(registrantMemberId) &&
            id != registrantMemberId) { "Enter two different 8-digit Member IDs." }
        val reply = functions.getHttpsCallable("lookupRegistrationFamilyMemberV1")
            .call(mapOf(
                "memberId" to id,
                "registrantMemberId" to registrantMemberId,
                "relation" to relation
            )).await()
        val payload = reply.data as? Map<*, *>
            ?: throw IllegalStateException("Invalid family lookup response")
        val member = payload["member"] as? Map<*, *> ?: run {
            if (payload["reason"] == "conflicting-references") {
                throw ConflictingFamilyReferenceException()
            }
            return null
        }
        require(member["memberId"] == id) { "Member lookup ID mismatch." }
        val given = (member["givenName"] as? String).orEmpty().trim()
        val surname = (member["surname"] as? String).orEmpty().trim()
        val name = (member["fullName"] as? String).orEmpty().trim()
        require(given.isNotBlank() && name.isNotBlank()) {
            "Incomplete family lookup response"
        }
        fun draft(key: String, original: String): BilingualText {
            val raw = member[key] as? Map<*, *> ?: return BilingualText.fromInput(original)
            val fallback = BilingualText.fromInput(original)
            if (raw["originalText"] != original) return fallback
            val en = (raw["nameEn"] as? String).orEmpty().trim()
            val gu = (raw["nameGu"] as? String).orEmpty().trim()
            val counterpart = if (fallback.sourceLanguage == "en") gu else en
            return if (counterpart.isBlank()) fallback else fallback.withManualCounterpart(counterpart)
        }
        val source = (member["source"] as? String).orEmpty()
        require(source in setOf("census", "activated", "familyReference")) {
            "Unknown family lookup source"
        }
        return RegistrationMemberLookup(
            memberId = id,
            fullName = name,
            gender = member["gender"] as? String,
            age = (member["age"] as? Number)?.toInt(),
            givenName = given,
            surname = surname,
            source = source,
            lifeStatus = (member["lifeStatus"] as? String).orEmpty(),
            verifiedIdentity = member["verifiedIdentity"] == true,
            givenDraft = draft("nameDraft", given),
            surnameDraft = draft("surnameDraft", surname)
        )
    }

    /** Find corroborating links entered previously by another member.
     * Only submit after the person has entered their own ID and name.
     * Nothing returned by this lookup establishes verified identity.
     */
    suspend fun lookupReversePrefill(
        memberId: String,
        givenName: String,
        surname: String
    ): RegistrationReversePrefill? {
        require(idPattern.matches(memberId) && givenName.isNotBlank())
        val response = functions.getHttpsCallable("lookupRegistrationReversePrefillV1")
            .call(mapOf("memberId" to memberId, "givenName" to givenName,
                "surname" to surname)).await()
        val data = response.data as? Map<*, *> ?: return null
        if (data["found"] != true || data["verified"] != false) return null
        val gender = data["gender"] as? String ?: return null
        if (gender !in setOf("Male", "Female")) return null
        fun readDraft(raw: Any?, original: String): BilingualText {
            val initial = BilingualText.fromInput(original)
            val item = raw as? Map<*, *> ?: return initial
            val sameOriginal = item["originalText"] == original
            val sameTranslation = (initial.sourceLanguage == "gu" && item["nameGu"] == original) ||
                (initial.sourceLanguage == "en" && item["nameEn"] == original)
            if (!sameOriginal && !sameTranslation) return initial
            val translated = if (initial.sourceLanguage == "en") item["nameGu"] as? String
                else item["nameEn"] as? String
            return if (translated.isNullOrBlank()) initial else initial.withManualCounterpart(translated)
        }
        val relatives = (data["suggestions"] as? List<*>).orEmpty().mapNotNull { row ->
            val item = row as? Map<*, *> ?: return@mapNotNull null
            val id = item["memberId"] as? String ?: return@mapNotNull null
            val relation = item["relation"] as? String ?: return@mapNotNull null
            if (!idPattern.matches(id) || id == memberId ||
                relation !in setOf("Father", "Mother", "Husband", "Wife")) return@mapNotNull null
            val given = (item["givenName"] as? String).orEmpty().trim()
            val family = (item["surname"] as? String).orEmpty().trim()
            RegistrationReverseRelative(relation, id, given, family,
                readDraft(item["givenDraft"], given), readDraft(item["surnameDraft"], family))
        }
        return RegistrationReversePrefill(gender, data["maritalStatus"] as? String, relatives,
            readDraft(data["givenDraft"], givenName), readDraft(data["surnameDraft"], surname))
    }

    /**
     * Census-first registration: submit a private, moderated intake record.
     * Never create Firebase Auth credentials or write authoritative users/{uid}
     * for people who may never activate the application.
     */
    private fun buildDependentName(given: String, surname: String): String {
        val g = given.trim()
        val s = surname.trim()
        return when {
            s.isBlank() || g.equals(s, ignoreCase = true) ||
                g.endsWith(" $s", ignoreCase = true) -> g
            else -> "$g $s"
        }
    }

    suspend fun register(data: RegistrationData): RegistrationOutcome {
        require(idPattern.matches(data.memberId) && data.memberId != FOUNDER_ID) {
            "Enter a valid 8-digit Member ID."
        }
        require(mobilePattern.matches(data.mobile) && data.mobile.firstOrNull()?.let { it in '6'..'9' } == true) {
            "Enter a valid Indian mobile number."
        }
        require(dobPattern.matches(data.dob)) { "Enter a valid date of birth." }
        require(data.name.isNotBlank() && data.gender.isNotBlank()) { "Required fields are missing." }
        require(data.dependentIds.distinct().size == data.dependentIds.size) { "Duplicate dependents." }
        require(data.dependentIds.none { it == data.memberId || !idPattern.matches(it) }) {
            "Invalid dependent Member ID."
        }
        require(data.dependentGivenNamesById.keys == data.dependentIds.toSet() &&
            data.dependentSurnamesById.keys == data.dependentIds.toSet() &&
            data.dependentIds.all { id ->
                val given = data.dependentGivenNamesById.getValue(id).trim()
                val surname = data.dependentSurnamesById.getValue(id).trim()
                given.isNotBlank() &&
                    data.dependentNamesById[id] == buildDependentName(given, surname)
            }) { "Dependent name and surname do not match the submitted details." }
        require(data.dependentRelationsById.keys == data.dependentIds.toSet() &&
            data.dependentRelationsById.values.all { it.isNotBlank() }) {
            "Each dependent needs a relationship."
        }
        require(data.photoJpeg == null || data.photoJpeg.size < 10 * 1024 * 1024) {
            "Photo must be smaller than 10 MB."
        }
        // The server validates every field, retains intake privately and
        // reserves the Member ID only after independent approval.
        return CensusIntakeClient().submit(data)
    }
}
