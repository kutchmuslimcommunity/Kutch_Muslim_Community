package com.kutchmuslim.enterprise.features.profile

import com.kutchmuslim.enterprise.core.common.bilingual.BilingualText

/** Registration V2 and activated users store ID-indexed names/relations. Never
 * discard those details when a newer optional dependentDetails array is absent. */
internal fun getDependents(data: Map<String, Any?>): List<Dependent> {
    val names = data["dependentNamesById"] as? Map<*, *>
    val relations = data["dependentRelationsById"] as? Map<*, *>
    val given = data["dependentGivenNamesById"] as? Map<*, *>
    val surnames = data["dependentSurnamesById"] as? Map<*, *>
    fun attach(row: Dependent): Dependent {
        fun translated(mapKey: String, value: String): BilingualText? {
            val raw = (data[mapKey] as? Map<*, *>)?.get(row.memberId) as? Map<*, *> ?: return null
            if (raw["originalText"] != value.trim()) return null
            return BilingualText.fromDocument(mapOf("value" to value,
                "bilingualFields" to mapOf("value" to raw)), "value")
        }
        return row.copy(givenDraft = translated("dependentBilingualGivenNamesById", row.givenName),
            surnameDraft = translated("dependentBilingualSurnamesById", row.surname))
    }
    val records = data["dependentDetails"] as? List<*>
    if (!records.isNullOrEmpty()) {
        return records.mapNotNull { raw ->
            val map = raw as? Map<*, *> ?: return@mapNotNull null
            val id = map["memberId"] as? String ?: ""
            attach(Dependent(id, (map["name"] as? String).orEmpty().ifBlank { (names?.get(id) as? String).orEmpty() },
                (map["relation"] as? String).orEmpty().ifBlank { (relations?.get(id) as? String).orEmpty() },
                map["registered"] == true,
                (map["givenName"] as? String).orEmpty().ifBlank { (given?.get(id) as? String).orEmpty() },
                (map["surname"] as? String).orEmpty().ifBlank { (surnames?.get(id) as? String).orEmpty() }))
        }
    }
    return (data["dependentsPendingMemberIds"] as? List<*>).orEmpty().mapNotNull { raw ->
        val id = raw as? String ?: ""
        attach(Dependent(id, (names?.get(id) as? String).orEmpty(), (relations?.get(id) as? String).orEmpty(),
            givenName = (given?.get(id) as? String).orEmpty(), surname = (surnames?.get(id) as? String).orEmpty()))
    }
}
