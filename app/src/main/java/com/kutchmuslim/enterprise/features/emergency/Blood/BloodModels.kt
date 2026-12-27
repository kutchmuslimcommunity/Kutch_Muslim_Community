
package com.kutchmuslim.enterprise.features.emergency.blood

internal data class BloodDonor(
    val id: String,
    val uid: String,
    val name: String,
    val nameEn: String = "",
    val nameGu: String = "",
    val bloodGroup: String,
    val gender: String,
    val age: String,
    val taluka: String,
    val village: String,
    val phone: String
) {
    val location: String
        get() = listOf(taluka, village)
            .filter(String::isNotBlank)
            .distinct()
            .joinToString(", ")
}

internal data class BloodFilters(
    val bloodGroup: String = "",
    val taluka: String = "",
    val cityVillage: String = ""
) {
    val active: Boolean
        get() = bloodGroup.isNotBlank() || taluka.isNotBlank() || cityVillage.isNotBlank()
}
