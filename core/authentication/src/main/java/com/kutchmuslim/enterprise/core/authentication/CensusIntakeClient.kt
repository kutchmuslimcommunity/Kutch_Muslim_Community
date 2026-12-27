
package com.kutchmuslim.enterprise.core.authentication

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import com.google.firebase.functions.FirebaseFunctions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

/**
 * Census registration without Firebase Auth account creation.
 *
 * Registration confirmation covers the selected basic
 * community directory fields and limited family connections.
 *
 * Account activation is separate and only needed for login.
 */
internal class CensusIntakeClient(
    private val functions: FirebaseFunctions =
        FirebaseFunctions.getInstance("asia-south1")
) {
    suspend fun submit(
        data: RegistrationData
    ): RegistrationOutcome {
        val form = mutableMapOf<String, Any>(
            "memberId" to data.memberId,
            "name" to data.name,
            "surname" to data.surname,
            "dob" to data.dob,
            "mobile" to data.mobile,
            "gender" to data.gender,
            "bloodGroup" to data.bloodGroup,
            "maritalStatus" to data.maritalStatus,
            "hasDisability" to data.hasDisability,
            "disabilityType" to data.disabilityType,
            "disabilityPercentage" to
                    data.disabilityPercentage,
            "contactForBloodDonation" to
                    data.contactForBloodDonation,
            "interestedInMarriage" to
                    data.interestedInMarriage,
            "showPhotoInMatrimonial" to
                    data.showPhotoInMatrimonial,
            "fatherName" to data.fatherName,
            "fatherSurname" to data.fatherSurname,
            "fatherAadhaar" to data.fatherAadhaar,
            "fatherMobile" to data.fatherMobile,
            "isFatherAlive" to data.isFatherAlive,
            "motherName" to data.motherName,
            "motherGivenName" to data.motherGivenName,
            "motherSurname" to data.motherSurname,
            "motherAadhaar" to data.motherAadhaar,
            "isMotherAlive" to data.isMotherAlive,
            "husbandName" to data.husbandName,
            "husbandSurname" to data.husbandSurname,
            "husbandAadhaar" to data.husbandAadhaar,
            "wifeName" to data.wifeName,
            "wifeSurname" to data.wifeSurname,
            "wifeAadhaar" to data.wifeAadhaar,
            "brotherName" to data.brotherName,
            "brotherMobile" to data.brotherMobile,
            "taluka" to data.taluka,
            "cityVillage" to data.cityVillage,
            "samaj" to data.samaj,
            "education" to data.education,
            "islamicQualification" to
                    data.islamicQualification,
            "occupation" to data.occupation,
            "lookingForJob" to data.lookingForJob,
            "monthlyIncome" to data.monthlyIncome,
            "isNri" to data.isNri,
            "dependentIds" to data.dependentIds,
            "dependentNamesById" to
                    data.dependentNamesById,
            "dependentGivenNamesById" to data.dependentGivenNamesById,
            "dependentSurnamesById" to data.dependentSurnamesById,
            "dependentRelationsById" to
                    data.dependentRelationsById,
            "dependentBilingualNamesById" to
                    data.dependentBilingualNamesById.mapValues { (_, name) -> name.toPayload() },
            "dependentBilingualGivenNamesById" to
                    data.dependentBilingualGivenNamesById.mapValues { (_, name) -> name.toPayload() },
            "dependentBilingualSurnamesById" to
                    data.dependentBilingualSurnamesById.mapValues { (_, name) -> name.toPayload() },
            "selectedCatalogIds" to
                    data.selectedCatalogIds,
            "directoryPermissionConfirmed" to true,
            "jobsPhotoDisclosureVersion" to 1,
            "matrimonialPhotoDisclosureVersion" to 1,
            "bloodPhotoDisclosureVersion" to 1,
            "bilingualFields" to
                    data.bilingualFields.mapValues {
                            (_, item) -> item.toPayload()
                    },
            "otherValues" to
                    data.otherValues.mapValues {
                            (_, option) ->
                        mapOf(
                            "originalText" to
                                    option.originalText,
                            "nameEn" to option.nameEn,
                            "nameGu" to option.nameGu,
                            "sourceLanguage" to
                                    option.sourceLanguage,
                            "scope" to option.scope
                        )
                    }
        )

        data.photoJpeg?.let { photo ->
            form["photoJpegBase64"] =
                withContext(Dispatchers.Default) {
                    Base64.encodeToString(
                        privateIntakePhoto(photo),
                        Base64.NO_WRAP
                    )
                }
        }

        val response = functions
            .getHttpsCallable("submitCensusIntakeV3")
            .call(form)
            .await()
            .data as? Map<*, *>
            ?: error(
                "The registration service returned an unexpected response."
            )

        check(
            response["submitted"] == true &&
                    response["status"] == "approved" &&
                    (response["schemaVersion"] as? Number)?.toInt() == 3 &&
                    (response["storageSchemaVersion"] as? Number)?.toInt() == 4 &&
                    response["fieldWiseSaved"] == true &&
                    (response["dependentRecordsSaved"] as? Number)?.toInt() == data.dependentIds.size &&
                    (data.photoJpeg == null || response["photoUploaded"] == true)
        ) {
            "The server did not confirm field-wise V4 storage. Upgrade the V3 Firebase function."
        }

        return RegistrationOutcome(
            memberId = data.memberId,
            photoUploaded =
                response["photoUploaded"] == true
        )
    }

    private fun privateIntakePhoto(
        jpeg: ByteArray
    ): ByteArray {
        require(
            jpeg.size in 1..(10 * 1024 * 1024)
        ) {
            "Photo must be under 10 MB."
        }

        val bounds = BitmapFactory.Options().apply {
            inJustDecodeBounds = true
        }

        BitmapFactory.decodeByteArray(
            jpeg,
            0,
            jpeg.size,
            bounds
        )

        require(
            bounds.outWidth in 1..12000 &&
                    bounds.outHeight in 1..12000
        ) {
            "Invalid photo dimensions."
        }

        var sample = 1

        while (
            bounds.outWidth / sample > 1024 ||
            bounds.outHeight / sample > 1024
        ) {
            sample *= 2
        }

        val options =
            BitmapFactory.Options().apply {
                inSampleSize = sample
            }

        val decoded =
            BitmapFactory.decodeByteArray(
                jpeg,
                0,
                jpeg.size,
                options
            ) ?: error(
                "Unable to read photo."
            )

        try {
            for (
            edge in listOf(
                1024,
                768,
                512
            )
            ) {
                val scale = minOf(
                    1f,
                    edge.toFloat() /
                            maxOf(
                                decoded.width,
                                decoded.height
                            )
                )

                val scaled =
                    if (scale < 1f) {
                        Bitmap.createScaledBitmap(
                            decoded,
                            maxOf(
                                1,
                                (
                                        decoded.width *
                                                scale
                                        ).toInt()
                            ),
                            maxOf(
                                1,
                                (
                                        decoded.height *
                                                scale
                                        ).toInt()
                            ),
                            true
                        )
                    } else {
                        decoded
                    }

                try {
                    for (
                    quality in listOf(
                        85,
                        70,
                        55,
                        40
                    )
                    ) {
                        val output =
                            ByteArrayOutputStream()

                        if (
                            !scaled.compress(
                                Bitmap.CompressFormat.JPEG,
                                quality,
                                output
                            )
                        ) continue

                        val bytes =
                            output.toByteArray()

                        if (
                            bytes.size <= 256 * 1024
                        ) {
                            return bytes
                        }
                    }
                } finally {
                    if (scaled !== decoded) {
                        scaled.recycle()
                    }
                }
            }

            error(
                "This photo cannot be reduced to the secure registration upload limit."
            )
        } finally {
            decoded.recycle()
        }
    }
}
