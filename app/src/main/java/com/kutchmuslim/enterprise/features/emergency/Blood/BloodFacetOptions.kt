package com.kutchmuslim.enterprise.features.emergency.blood

internal data class BloodFacet(val group: String, val taluka: String, val city: String)

/** Each option must match the other two selected fields. Empty means All. */
internal fun List<BloodFacet>.groupOptions(filters: BloodFilters) = listOf("") +
    filter { (filters.taluka.isBlank() || it.taluka == filters.taluka) &&
        (filters.cityVillage.isBlank() || it.city == filters.cityVillage) }
        .map { it.group }.filter(String::isNotBlank).distinct().sorted()
internal fun List<BloodFacet>.talukaOptions(filters: BloodFilters) = listOf("") +
    filter { (filters.bloodGroup.isBlank() || it.group == filters.bloodGroup) &&
        (filters.cityVillage.isBlank() || it.city == filters.cityVillage) }
        .map { it.taluka }.filter(String::isNotBlank).distinct().sorted()
internal fun List<BloodFacet>.cityOptions(filters: BloodFilters) = listOf("") +
    filter { (filters.bloodGroup.isBlank() || it.group == filters.bloodGroup) &&
        (filters.taluka.isBlank() || it.taluka == filters.taluka) }
        .map { it.city }.filter(String::isNotBlank).distinct().sorted()
