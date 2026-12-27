package com.kutchmuslim.enterprise.features.profile

import com.kutchmuslim.enterprise.features.registration.RegOption
import androidx.compose.runtime.Composable

/** Family UI: immutable dependents and callbacks, never touches account or Firebase state. */
@Composable
internal fun MemberProfileFamilyTabUi(
    gu: Boolean,
    gender: String,
    maritalStatus: String,
    editing: Boolean,
    dependents: List<Dependent>,
    loadingDependentId: String?,
    relationOptions: List<RegOption>,
    canAddDependent: Boolean,
    memberSurname: String,
    displayValue: (String) -> String,
    onDependentRelationChange: (Int, String) -> Unit,
    onDependentIdChange: (Int, String) -> Unit,
    onDependentChange: (Int, Dependent) -> Unit,
    onDependentFetch: (Int, String) -> Unit,
    onDependentRemove: (Int) -> Unit,
    onAddDependent: () -> Unit,
    renderField: @Composable (String, String, String, Boolean, Boolean, Int) -> Unit,
    renderSelect: @Composable (String, String, String, String, String) -> Unit,
    renderSpouseCorrection: @Composable (String, String) -> Unit = { _, _ -> },
    renderParentCorrection: @Composable (String, String) -> Unit = { _, _ -> }
) {
    fun label(en: String, guText: String) = if (gu) guText else en
    @Composable
    fun Field(key: String, en: String, guLabel: String, number: Boolean = false,
              multiline: Boolean = false, limit: Int = 160) =
        renderField(key, en, guLabel, number, multiline, limit)
    @Composable
    fun Select(key: String, en: String, guLabel: String, category: String = key,
               taluka: String = "") = renderSelect(key, en, guLabel, category, taluka)
    val spouseRole = SpouseDisplayLogic.role(gender, maritalStatus)
    fun fullName(vararg keys: String) = keys.map(displayValue)
        .filter { it.isNotBlank() }.joinToString(" ")

    FamilyDirectorySection(label("Parents", "માતા-પિતા"), MainProfileTone.Personal) {
        FamilyDirectoryMember(
            gu = gu, editing = editing,
            role = label("Father", "પિતા"),
            name = fullName("fatherName", "fatherSurname"),
            memberId = displayValue("fatherAadhaar"), tone = MainProfileTone.Personal
        ) {
            if (editing) renderParentCorrection("Father", displayValue("fatherAadhaar"))
            else {
                Field("fatherAadhaar", "Father Member ID", "પિતાનો સભ્ય ID", number = true, limit = 8)
                Field("fatherName", "Father Name", "પિતાનું નામ")
                Field("fatherSurname", "Father Surname", "પિતાની અટક")
                Select("isFatherAlive", "Father Living", "પિતા હયાત છે", category = "yesNo")
            }
            if (!editing) Field("fatherMobile", "Father Mobile", "પિતાનો મોબાઇલ", number = true, limit = 10)
        }
        FamilyDirectoryDivider()
        FamilyDirectoryMember(
            gu = gu, editing = editing,
            role = label("Mother", "માતા"), name = fullName("motherName"),
            memberId = displayValue("motherAadhaar"), tone = MainProfileTone.Personal
        ) {
            if (editing) renderParentCorrection("Mother", displayValue("motherAadhaar"))
            else {
                Field("motherAadhaar", "Mother Member ID", "માતાનો સભ્ય ID", number = true, limit = 8)
                Field("motherName", "Mother Name", "માતાનું નામ")
                Select("isMotherAlive", "Mother Living", "માતા હયાત છે", category = "yesNo")
            }
        }
    }

    if (spouseRole == SpouseDisplayLogic.Role.WIFE) {
        val wife = SpouseDisplayLogic.wife(
            savedId = displayValue("wifeAadhaar"),
            savedName = fullName("wifeName", "wifeSurname"),
            wifeDependents = dependents.filter { it.relation == "Wife" }.map {
                SpouseDisplayLogic.WifeRow(it.memberId,
                    MemberProfileDependentLogic.displayName(it, if (gu) "gu" else "en"))
            }
        )
        FamilyDirectorySection(label("Spouse", "જીવનસાથી"), MainProfileTone.Spouse) {
            FamilyDirectoryMember(
                gu = gu, editing = editing,
                role = label("Wife", "પત્ની"), name = wife.name,
                memberId = wife.memberId, tone = MainProfileTone.Spouse
            ) {
                if (editing) renderSpouseCorrection("Wife", wife.memberId)
                else {
                    MainProfileReadLine(label("Wife Member ID", "પત્નીનો સભ્ય ID"), wife.memberId)
                    MainProfileReadLine(label("Wife Name", "પત્નીનું નામ"), wife.name)
                }
            }
        }
    }
    if (spouseRole == SpouseDisplayLogic.Role.HUSBAND) {
        FamilyDirectorySection(label("Spouse", "જીવનસાથી"), MainProfileTone.Spouse) {
            FamilyDirectoryMember(
                gu = gu, editing = editing,
                role = label("Husband", "પતિ"), name = fullName("husbandName", "husbandSurname"),
                memberId = displayValue("husbandAadhaar"), tone = MainProfileTone.Spouse
            ) {
                if (editing) renderSpouseCorrection("Husband", displayValue("husbandAadhaar"))
                else {
                    MainProfileReadLine(label("Husband Member ID", "પતિનો સભ્ય ID"), displayValue("husbandAadhaar"))
                    MainProfileReadLine(label("Husband Name", "પતિનું નામ"), fullName("husbandName", "husbandSurname"))
                }
            }
        }
    }

    FamilyDependentsSectionUi(
        gu = gu, editing = editing, dependents = dependents,
        loadingDependentId = loadingDependentId, relationOptions = relationOptions,
        canAddDependent = canAddDependent, memberSurname = memberSurname,
        onRelationChange = onDependentRelationChange, onIdChange = onDependentIdChange,
        onChange = onDependentChange, onFetch = onDependentFetch,
        onRemove = onDependentRemove, onAdd = onAddDependent
    )
    FamilyDirectorySection(label("Community", "સમાજ"), MainProfileTone.Community) {
        FamilyDirectoryDetails {
            Select("samaj", "Samaj", "સમાજ")
        }
    }
}
