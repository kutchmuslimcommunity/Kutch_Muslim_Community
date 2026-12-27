package com.kutchmuslim.enterprise.features.publish

/** Field metadata only. Business validation and Firebase access stay in their own layers. */
internal object PublicationBilingualFields {
    val specs: Map<String, Pair<String, Int>> = mapOf(
        "nameOfDeceased" to ("name" to 120),
        "title" to ("description" to 120),
        "company" to ("name" to 120),
        "location" to ("place" to 110),
        "qualification" to ("description" to 130),
        "description" to ("description" to 1500)
    )
    val perKind: Map<String, Set<String>> = mapOf(
        "death" to setOf("nameOfDeceased", "description"),
        "job" to setOf("title", "company", "location", "qualification", "description"),
        "event" to setOf("title", "description")
    )
    fun allows(kind: String, key: String): Boolean = key in perKind[kind].orEmpty()
    fun spec(key: String) = specs[key]
}
