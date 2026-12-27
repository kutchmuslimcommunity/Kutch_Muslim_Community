package com.kutchmuslim.enterprise.features.registration

import com.kutchmuslim.enterprise.core.authentication.RegistrationData
import com.kutchmuslim.enterprise.core.authentication.NewRegistrationOption
import com.kutchmuslim.enterprise.core.common.bilingual.BilingualText

/** Pure form-to-Firebase-contract mapper. Never performs networking or renders UI. */
internal fun buildRegistrationData(
    form: RegForm,
    age: Int?,
    newlyEntered: Map<String, NewRegistrationOption>,
    selectedCatalogIds: Map<String, String>,
    submitValue: (String, String) -> String
): RegistrationData {
    fun value(key: String, taluka: String = "") = submitValue(key, taluka)
    return RegistrationData(
            memberId = form.memberId,
            name = form.name,
            surname = form.surname,
            dob = form.dob,
            mobile = form.mobile,
            gender = form.selected("gender"),
            bloodGroup = form.selected("bloodGroup"),
            maritalStatus = if ((age ?: 0) < 18)
                "Single" else form.selected("maritalStatus"),
            hasDisability = form.selected("hasDisability"),
            disabilityType =
                if (form.selected("hasDisability") == "Yes")
                    value("disabilityType") else "",
            disabilityPercentage =
                if (form.selected("hasDisability") == "Yes")
                    form.selected("disabilityPercentage") else "",
            contactForBloodDonation =
                if ((age ?: 0) >= 18 &&
                    form.selected("gender") == "Male" &&
                    form.selected("bloodGroup") != "Don't Know"
                ) form.selected("contactForBloodDonation") else "No",
            interestedInMarriage =
                if ((age ?: 0) >= 18 &&
                    (form.selected("gender") == "Male" ||
                            form.selected("maritalStatus") != "Married")
                ) form.selected("interestedInMarriage") else "No",
            showPhotoInMatrimonial =
                if ((age ?: 0) >= 18 && form.selected("interestedInMarriage") == "Yes" &&
                    (form.selected("gender") == "Male" || form.selected("maritalStatus") != "Married")) "Yes" else "No",
            fatherName = form.fatherName,
            fatherSurname = form.effectiveFatherSurname(),
            fatherAadhaar = form.fatherId,
            fatherMobile =
                if (form.selected("gender") == "Female" &&
                    form.selected("interestedInMarriage") == "Yes" &&
                    form.selected("fatherAlive") == "Yes"
                ) form.fatherMobile else "",
            isFatherAlive = form.selected("fatherAlive"),
            motherName = form.effectiveMotherName(),
            motherGivenName = form.motherName.trim(),
            motherSurname = form.effectiveFatherSurname(),
            motherAadhaar = form.motherId,
            isMotherAlive = form.selected("motherAlive"),
            husbandName =
                if (form.selected("gender") == "Female" &&
                    form.selected("maritalStatus") in
                    setOf("Married", "Widowed")
                ) form.husbandName else "",
            husbandSurname = if (form.selected("gender") == "Female" &&
                form.selected("maritalStatus") in setOf("Married", "Widowed"))
                form.husbandSurname else "",
            husbandAadhaar =
                if (form.selected("gender") == "Female" &&
                    form.selected("maritalStatus") in
                    setOf("Married", "Widowed")
                ) form.husbandId else "",
            wifeName = if (form.selected("gender") == "Male" &&
                form.selected("maritalStatus") == "Married") form.wifeName else "",
            wifeSurname = if (form.selected("gender") == "Male" &&
                form.selected("maritalStatus") == "Married") form.surname.trim() else "",
            wifeAadhaar = if (form.selected("gender") == "Male" &&
                form.selected("maritalStatus") == "Married") form.wifeId else "",
            brotherName =
                if (form.selected("gender") == "Female" &&
                    form.selected("interestedInMarriage") == "Yes" &&
                    form.selected("fatherAlive") == "No"
                ) form.brotherName else "",
            brotherMobile =
                if (form.selected("gender") == "Female" &&
                    form.selected("interestedInMarriage") == "Yes" &&
                    form.selected("fatherAlive") == "No"
                ) form.brotherMobile else "",
            taluka = form.selected("taluka"),
            cityVillage = value(
                "cityVillage", form.selected("taluka")
            ),
            samaj = value("samaj"),
            education =
                if ((age ?: -1) < 3) "Not Applicable (Under 3)"
                else value("education"),
            islamicQualification =
                if ((age ?: -1) < 3) "Not Applicable (Under 3)"
                else value("islamicQualification"),
            occupation = when {
                (age ?: -1) < 3 -> "Infant"
                (age ?: -1) < 18 -> "Student"
                else -> value("occupation")
            },
            lookingForJob =
                if ((age ?: 0) >= 18 &&
                    form.selected("occupation") == "Unemployed"
                ) form.selected("job") else "No",
            monthlyIncome =
                if ((age ?: -1) < 18) "No Income"
                else form.selected("monthlyIncome"),
            // Legacy backend contract requires a value; the NRI question is removed from the UI.
            isNri = "No",
            dependentIds =
                if (eligibleForDependents(form, age))
                    form.dependentIds.toList()
                else emptyList(),
            dependentNamesById =
                if (eligibleForDependents(form, age))
                    form.dependentIds.mapIndexed { index, id ->
                        id to form.dependentFullName(index)
                    }.toMap()
                else emptyMap(),
            dependentGivenNamesById =
                if (eligibleForDependents(form, age))
                    form.dependentIds.mapIndexed { index, id ->
                        id to form.dependentGivenNames.getOrElse(index) { "" }.trim()
                    }.toMap()
                else emptyMap(),
            dependentSurnamesById =
                if (eligibleForDependents(form, age))
                    form.dependentIds.mapIndexed { index, id ->
                        id to form.dependentSurname(index)
                    }.toMap()
                else emptyMap(),
            dependentRelationsById =
                if (eligibleForDependents(form, age))
                    form.dependentIds.mapIndexed { index, id ->
                        id to form.dependentRelations.getOrElse(index) { "" }
                    }.toMap()
                else emptyMap(),
            dependentBilingualNamesById =
                if (eligibleForDependents(form, age))
                    form.dependentIds.mapIndexedNotNull { index, id ->
                        form.dependentFullBilingual(index)?.let { id to it }
                    }.toMap()
                else emptyMap(),
            dependentBilingualGivenNamesById =
                if (eligibleForDependents(form, age))
                    form.dependentIds.mapIndexedNotNull { index, id ->
                        val actual = form.dependentGivenNames.getOrElse(index) { "" }.trim()
                        if (actual.isBlank()) null else id to (
                            form.bilingualFields["dependent:$index"]
                                ?.takeIf { it.originalText == actual }
                                ?: BilingualText.fromInput(actual))
                    }.toMap()
                else emptyMap(),
            dependentBilingualSurnamesById =
                if (eligibleForDependents(form, age))
                    form.dependentIds.mapIndexedNotNull { index, id ->
                        val actual = form.dependentSurname(index)
                        if (actual.isBlank()) null else id to (
                            form.bilingualFields[if (form.isChildDependent(index)) "surname" else "dependentSurname:$index"]
                                ?.takeIf { it.originalText == actual }
                                ?: BilingualText.fromInput(actual))
                    }.toMap()
                else emptyMap(),
            otherValues = newlyEntered,
            selectedCatalogIds = selectedCatalogIds,
            photoJpeg = form.photoJpeg,
            bilingualFields = listOf("name", "surname", "fatherName", "fatherSurname",
                "motherName", "motherGivenName", "motherSurname", "husbandName", "husbandSurname", "wifeName", "wifeSurname", "brotherName")
                .associateWith { key ->
                    val actual = when (key) {
                        "name" -> form.name
                        "surname" -> form.surname
                        "fatherName" -> form.fatherName
                        "fatherSurname" -> form.effectiveFatherSurname()
                        "motherName" -> form.effectiveMotherName()
                        "motherGivenName" -> form.motherName.trim()
                        "motherSurname" -> form.effectiveFatherSurname()
                        "wifeName" -> if (form.selected("gender") == "Male" &&
                            form.selected("maritalStatus") == "Married") form.wifeName else ""
                        "wifeSurname" -> if (form.selected("gender") == "Male" &&
                            form.selected("maritalStatus") == "Married") form.surname.trim() else ""
                        "husbandName" -> if (form.selected("gender") == "Female" &&
                            form.selected("maritalStatus") in setOf("Married", "Widowed")) form.husbandName else ""
                        "husbandSurname" -> if (form.selected("gender") == "Female" &&
                            form.selected("maritalStatus") in setOf("Married", "Widowed")) form.husbandSurname else ""
                        else -> if (form.selected("gender") == "Female" &&
                            form.selected("interestedInMarriage") == "Yes" &&
                            form.selected("fatherAlive") == "No") form.brotherName else ""
                    }.trim()
                    when (key) {
                        "fatherSurname" -> form.familySurnameDraft()
                            ?: BilingualText.fromInput(actual)
                        "motherName" -> form.familyBilingualName("Mother")
                            ?: BilingualText.fromInput(actual)
                        "motherGivenName" -> form.bilingualFields["motherName"]
                            ?.takeIf { it.originalText == actual } ?: BilingualText.fromInput(actual)
                        "motherSurname" -> form.familySurnameDraft()
                            ?: BilingualText.fromInput(actual)
                        "wifeSurname" -> form.bilingualFields["surname"]
                            ?.takeIf { it.originalText == actual }
                            ?: BilingualText.fromInput(actual)
                        else -> form.bilingualFields[key]?.takeIf { it.originalText == actual }
                            ?: BilingualText.fromInput(actual)
                    }
                }.filterValues { it.originalText.isNotEmpty() }
        )

}
