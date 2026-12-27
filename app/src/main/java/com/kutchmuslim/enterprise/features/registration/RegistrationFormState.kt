package com.kutchmuslim.enterprise.features.registration

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import com.kutchmuslim.enterprise.core.common.bilingual.BilingualText

/** Mutable registration draft; no Firebase or visual widgets in this file. */
internal class RegForm {
    var memberId by mutableStateOf("")
    var name by mutableStateOf("")
    var surname by mutableStateOf("")
    var dob by mutableStateOf("")
    var mobile by mutableStateOf("")
    var fatherId by mutableStateOf("")
    var fatherName by mutableStateOf("")
    var fatherSurname by mutableStateOf("")
    var fatherMobile by mutableStateOf("")
    var motherId by mutableStateOf("")
    var motherName by mutableStateOf("")
    var husbandId by mutableStateOf("")
    var wifeId by mutableStateOf("")
    var wifeName by mutableStateOf("")
    var wifeSurname by mutableStateOf("")
    var husbandName by mutableStateOf("")
    var husbandSurname by mutableStateOf("")
    /** True only while the husband's surname is our initial suggestion. */
    var husbandSurnameSuggested by mutableStateOf(false)
    var brotherName by mutableStateOf("")
    var brotherMobile by mutableStateOf("")
    var countExtra by mutableStateOf("7")
    var photoJpeg by mutableStateOf<ByteArray?>(null)

    val bilingualFields = mutableStateMapOf<String, BilingualText>()
    val choices = mutableStateMapOf<String, String>()
    val custom = mutableStateMapOf<String, String>()
    val alternate = mutableStateMapOf<String, String>()
    val customLanguage = mutableStateMapOf<String, String>()
    val dependentIds = mutableStateListOf<String>()
    /** UI stores given name and surname separately, keyed by row (not Member ID). */
    val dependentGivenNames = mutableStateListOf<String>()
    val dependentSurnames = mutableStateListOf<String>()
    /** Backward-compatible complete names for existing Firebase intake contract. */
    val dependentNames = mutableStateMapOf<String, String>()
    val dependentStatus = mutableStateMapOf<String, String>()
    val dependentRelations = mutableStateListOf<String>()

    fun selected(key: String) = choices[key].orEmpty()

    fun choose(key: String, value: String) {
        choices[key] = value
        if (key == "taluka") {
            choices.remove("cityVillage")
            custom.remove("cityVillage")
            alternate.remove("cityVillage")
        }
        if (value != "Other") {
            custom.remove(key)
            alternate.remove(key)
            customLanguage.remove(key)
        }
        if (key == "gender") {
            choices.remove("maritalStatus")
            choices.remove("interestedInMarriage")
            choices.remove("showPhotoInMatrimonial")
            husbandId = ""
            husbandName = ""
            husbandSurname = ""
            husbandSurnameSuggested = false
            bilingualFields.remove("husbandSurname")
            wifeId = ""
            wifeName = ""
            wifeSurname = ""
            dependentRelations.forEachIndexed { index, relation ->
                if (!relationAllowedForRegistrant(value, relation)) {
                    val previous = dependentIds.getOrNull(index).orEmpty()
                    dependentRelations[index] = ""
                    dependentStatus.remove(previous)
                    dependentNames.remove(previous)
                    clearDependentNameParts(index)
                }
            }
        }
        if (key == "maritalStatus") {
            // A married/widowed woman's current surname is a helpful initial
            // suggestion for her husband, never a locked or forced value.
            if (selected("gender") == "Female" &&
                value in setOf("Married", "Widowed") &&
                husbandSurname.isBlank() && surname.isNotBlank()) {
                husbandSurname = surname.trim()
                husbandSurnameSuggested = true
                bilingualFields["husbandSurname"] = bilingualFields["surname"]
                    ?.takeIf { it.originalText == husbandSurname }
                    ?: BilingualText.fromInput(husbandSurname)
            }
            if (value !in setOf("Married", "Widowed")) {
                husbandId = ""
                husbandName = ""
                husbandSurname = ""
                husbandSurnameSuggested = false
                bilingualFields.remove("husbandSurname")
            }
            if (value != "Married") {
                wifeId = ""
                wifeName = ""
                wifeSurname = ""
            }
        }
    }

    fun resizeDependents(target: Int) {
        val count = target.coerceIn(0, 20)
        while (dependentIds.size < count) {
            dependentIds.add("")
            dependentRelations.add("")
            dependentGivenNames.add("")
            dependentSurnames.add("")
        }
        while (dependentIds.size > count) {
            val index = dependentIds.lastIndex
            val old = dependentIds.removeAt(index)
            dependentRelations.removeAt(index)
            dependentNames.remove(old)
            dependentStatus.remove(old)
            clearDependentNameParts(index)
            dependentGivenNames.removeAt(index)
            dependentSurnames.removeAt(index)
        }
    }
}

