package com.kutchmuslim.enterprise.features.religious

/** Translation policy only; immutable identifiers, numeric values and prayer times are not translated. */
internal object InstitutionBilingualFields {
    val specs: Map<String, Pair<String, Int>> = mapOf(
        "name" to ("name" to 120),
        "cityVillage" to ("place" to 120),
        "area" to ("place" to 160),
        "imamName" to ("name" to 120),
        "mutawalliName" to ("name" to 120),
        "maulanaName" to ("name" to 120),
        "courses" to ("description" to 500),
        "madresaType" to ("description" to 120),
        "facilities" to ("description" to 500),
        "trustType" to ("description" to 120),
        "chairpersonName" to ("name" to 120),
        "secretaryName" to ("name" to 120),
        "address" to ("place" to 500),
        "services" to ("description" to 500)
    )
    fun allows(collection: String, key: String): Boolean = key in when (collection) {
        "masjids" -> setOf("name", "cityVillage", "area", "imamName", "mutawalliName")
        "madresas" -> setOf("name", "cityVillage", "maulanaName", "courses", "madresaType", "facilities")
        "trusts" -> setOf("name", "cityVillage", "trustType", "chairpersonName",
            "secretaryName", "address", "services")
        else -> emptySet()
    }
    fun spec(key: String) = specs[key]
}
