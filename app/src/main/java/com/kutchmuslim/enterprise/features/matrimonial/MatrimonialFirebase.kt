
package com.kutchmuslim.enterprise.features.matrimonial

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.functions.FirebaseFunctions

/**
 * Matrimonial Firebase data layer.
 *
 * A census registration with Interested in Marriage = Yes
 * creates an eligible directory record immediately.
 *
 * Only the authenticated directory viewer needs a login.
 */
internal class MatrimonialFirebase(
    private val functions: FirebaseFunctions =
        FirebaseFunctions.getInstance(
            "asia-south1"
        ),
    private val localOnly: Boolean = false
) {
    fun signedInUid(): String =
        FirebaseAuth.getInstance()
            .currentUser
            ?.uid
            .orEmpty()

    fun loadProfiles(
        cursor: String?,
        force: Boolean = false,
        onSettled: () -> Unit = {},
        onAccessRevoked: () -> Unit = {},
        complete: (
            MatrimonialPage?,
            String?
        ) -> Unit
    ) {
        if (signedInUid().isBlank()) {
            complete(
                null,
                "Please sign in to view profiles."
            )
            return
        }

        val params =
            mutableMapOf<String, Any>(
                "type" to "matrimonial",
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
            onSuccess = success@{ payload ->

                val records =
                    payload?.get("members")
                            as? List<*>

                if (
                    payload == null ||
                    records == null
                ) {
                    complete(
                        null,
                        "Invalid matrimonial response."
                    )
                    return@success
                }

                val profiles =
                    records.mapNotNull { item ->
                        val data =
                            item as? Map<*, *>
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

                        val extras = listOf(
                            "nameEn", "nameGu", "surnameEn", "surnameGu", "heightCm",
                            "partnerAgeMin",
                            "partnerAgeMax",
                            "partnerLocation", "partnerEducation", "partnerLocationScope", "partnerMaritalStatus",
                            "partnerEmployment", "partnerChildrenPreference", "willingToRelocate",
                            "selfNamaz", "selfIslamicEducation", "selfIslamicKnowledge", "selfBeard", "selfSalwarKurta", "selfHijab", "selfBurqa", "partnerNamaz", "partnerIslamicEducation", "partnerIslamicKnowledge", "partnerBeard", "partnerSalwarKurta", "partnerHijab", "partnerBurqa",
                            "publicAbout", "publicAboutEn", "publicAboutGu", "publicExpectations", "publicExpectationsEn", "publicExpectationsGu"
                        )
                            .associateWith {
                                value(it)
                            }
                            .filterValues {
                                it.isNotBlank()
                            }

                        MatrimonialProfile(
                            uid = uid,
                            memberId =
                                value("memberId"),
                            name = value("name"),
                            surname =
                                value("surname"),
                            gender =
                                value("gender"),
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
                            maritalStatus =
                                value("maritalStatus"),
                            education =
                                value("education"),
                            occupation =
                                value("occupation"),
                            partnerLocation =
                                value("partnerLocation"),
                            publicDetails = extras,
                            cityVillage = value("cityVillage"),
                            taluka = value("taluka"),
                            phone = value("phone"),
                            own = data["isOwnProfile"] == true,
                            available = data["matrimonialProfileAvailable"] == true
                        )
                    }

                complete(
                    MatrimonialPage(
                        profiles = profiles,
                        nextCursor =
                            payload["cursor"] as? String
                    ),
                    null
                )
            },
            onFailure = { message -> complete(null, message) }
        )
    }
}
