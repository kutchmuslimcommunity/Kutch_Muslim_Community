
package com.kutchmuslim.enterprise.features.directory

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.functions.FirebaseFunctions
import android.util.Log

internal class SpecializedDirectoryRepository(private val localOnly: Boolean = false) {
    companion object {
        fun signedInUid(): String =
            FirebaseAuth.getInstance()
                .currentUser
                ?.uid
                .orEmpty()
    }

    private val functions =
        FirebaseFunctions.getInstance(
            "asia-south1"
        )

    fun load(
        type: String,
        cursor: String?,
        force: Boolean = false,
        onSettled: () -> Unit = {},
        onAccessRevoked: () -> Unit = {},
        onReadState: (com.kutchmuslim.enterprise.features.shared.DirectoryReadState) -> Unit = {},
        onComplete: (
            DirectoryPage?,
            String?
        ) -> Unit
    ) {
        if (
            type !in setOf(
                "career",
                "matrimonial"
            )
        ) {
            onComplete(
                null,
                "Unsupported directory"
            )
            onSettled()
            return
        }

        if (signedInUid().isBlank()) {
            onComplete(
                null,
                "Please sign in"
            )
            onSettled()
            return
        }

        val params =
            mutableMapOf<String, Any>(
                "type" to type,
                "limit" to 15
            )

        if (!cursor.isNullOrBlank()) {
            params["cursor"] = cursor
        }

        com.kutchmuslim.enterprise.features.shared.OfflineDirectoryLoader.request(
            callable = "listCommunityCensusDiscoveriesV3",
            args = params,
            recordsField = "members",
            force = force,
            localOnly = localOnly,
            onSettled = onSettled,
            onAccessRevoked = onAccessRevoked,
            onReadState = onReadState,
            onSuccess = success@{ raw ->

                val records =
                    raw.get("members") as? List<*>

                if (
                    records == null
                ) {
                    onComplete(
                        null,
                        "Unexpected directory response"
                    )
                    return@success
                }

                val members =
                    records.mapNotNull { element ->
                        val data =
                            element as? Map<*, *>
                                ?: return@mapNotNull null

                        fun value(
                            key: String
                        ): String =
                            data[key]
                                ?.toString()
                                .orEmpty()

                        val uid = value("uid")

                        if (uid.isBlank()) {
                            return@mapNotNull null
                        }

                        // Use only the directory's explicitly published contact
                        // fields. Never retrieve private member records from Android.
                        val publishedPhone = if (type == "career") {
                            listOf("phone", "contactNumber", "contactMobile", "publicPhone")
                                .firstNotNullOfOrNull { key ->
                                    value(key).takeIf(String::isNotBlank)
                                }.orEmpty()
                        } else ""

                        val details = listOf(
                            "phone",
                            "occupation",
                            "heightCm",
                            "partnerAgeMin",
                            "partnerAgeMax",
                            "partnerLocation",
                            "maritalStatus",
                            "education",
                            "employmentType",
                            "workMode",
                            "industry",
                            "locationScope",
                            "employerIndustry", "employerIndustryEn", "employerIndustryGu", "educationEn", "educationGu", "employerIndustryOther", "employerLocation", "employerStartDate", "employerEndDate", "employerDurationMonths", "jobTitleEn", "jobTitleGu", "preferredLocationEn", "preferredLocationGu", "currentEmployerEn", "currentEmployerGu", "departmentEn", "departmentGu", "designationEn", "designationGu", "currentRoleEn", "currentRoleGu", "employerLocationEn", "employerLocationGu", "employerIndustryOtherEn", "employerIndustryOtherGu", "professionalIntroductionEn", "professionalIntroductionGu", "careerProfileAvailable", "isOwnProfile", "careerTrack", "preferredLocation", "preferredContract", "preferredShift", "currentEmployer", "department", "designation", "currentRole", "professionalIntroduction", "skills", "availability", "qualifications", "certifications", "languagesKnown", "expectedPay", "careerExperience", "careerEmployment", "careerProjects", "careerITSkills", "careerEducation", "careerLanguages", "employmentStatus", "isFresher", "experienceYears", "experienceMonths", "careerObjective", "careerObjectiveEn", "careerObjectiveGu", "industryOther", "careerTrackOther", "portfolio", "expectedAnnualCtc", "expectedPayUnit", "expectedPayAmount", "expectedSalary", "experience"
                        )
                            .associateWith { value(it) }
                            .filterValues {
                                it.isNotBlank()
                            }

                        DirectoryProfile(
                            uid = uid,
                            memberId = value("memberId"),
                            name = value("name"),
                            surname = value("surname"),
                            gender = value("gender"),
                            age = value("age"),
                            location = listOf(
                                value("cityVillage"),
                                value("taluka")
                            )
                                .filter {
                                    it.isNotBlank()
                                }
                                .joinToString(" / "),
                            samaj = value("samaj"),
                            title = if (
                                type == "career"
                            ) {
                                value("jobTitle")
                            } else {
                                value("maritalStatus")
                            },
                            detail = if (
                                type == "career"
                            ) {
                                listOf(
                                    value("industry"),
                                    value("employmentType"),
                                    value("workMode")
                                )
                                    .filter {
                                        it.isNotBlank()
                                    }
                                    .joinToString(" · ")
                            } else {
                                listOf(
                                    value("occupation"),
                                    value("partnerLocation")
                                )
                                    .filter {
                                        it.isNotBlank()
                                    }
                                    .joinToString(" · ")
                            },
                            education = value("education"),
                            type = type,
                            publicDetails = if (type == "career") details + listOfNotNull(
                                publishedPhone.takeIf(String::isNotBlank)?.let { "phone" to it },
                                value("careerEmail").takeIf(String::isNotBlank)?.let { "careerEmail" to it },
                                value("careerCvAvailable").takeIf { it == "true" }?.let { "careerCvAvailable" to it }
                            ).toMap() else details,
                            careerRecords = if (type == "career") parseCareerRecords(data["careerRecords"]) else emptyMap()
                        )
                    }

                if (type == "career") {
                    val supplied = members.count { it.publicDetails["phone"].orEmpty().isNotBlank() }
                    Log.i("KMCJobsPhone", "Directory returned ${members.size} candidate rows, $supplied with published contact fields")
                }
                onComplete(
                    DirectoryPage(
                        members = members,
                        cursor =
                            raw["cursor"] as? String
                    ),
                    null
                )
            },
            onFailure = { message -> onComplete(null, message) }
        )
    }
}

/** Only the server's reviewed career projection; nested records are not persisted by OfflineDirectoryLoader. */
private fun parseCareerRecords(raw: Any?): Map<String, List<Map<String, String>>> {
    val sections = raw as? Map<*, *> ?: return emptyMap()
    return sections.entries.mapNotNull { (key, value) ->
        val name = key as? String ?: return@mapNotNull null
        if (name !in setOf("educationRecords", "employmentRecords", "projectRecords", "itSkillRecords", "languageRecords")) return@mapNotNull null
        val rows = value as? List<*> ?: return@mapNotNull null
        name to rows.take(30).mapNotNull { row ->
            (row as? Map<*, *>)?.entries?.mapNotNull { (k, v) ->
                if (k is String && v is String && v.isNotBlank()) k to v.take(500) else null
            }?.toMap()
        }
    }.toMap()
}
