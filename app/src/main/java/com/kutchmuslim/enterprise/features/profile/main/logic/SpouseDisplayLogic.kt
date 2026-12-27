package com.kutchmuslim.enterprise.features.profile

/** Read-only presentation: never creates, edits or merges family identities. */
internal object SpouseDisplayLogic {
    enum class Role { WIFE, HUSBAND }
    data class WifeRow(val memberId: String, val name: String)

    fun role(gender: String, maritalStatus: String): Role? = when {
        gender == "Male" && maritalStatus == "Married" -> Role.WIFE
        gender == "Female" && maritalStatus in setOf("Married", "Widowed") -> Role.HUSBAND
        else -> null
    }

    fun wife(savedId: String, savedName: String, wifeDependents: List<WifeRow>): WifeRow {
        val id = savedId.trim()
        val name = savedName.trim()
        val valid = Regex("^[0-9]{8}$")
        if (id.isNotEmpty()) {
            // Only an exact ID match may supplement an existing spouse record.
            val match = wifeDependents.singleOrNull { valid.matches(id) && it.memberId == id }
            return WifeRow(id, name.ifBlank { match?.name.orEmpty() })
        }
        // Do not associate a name-only spouse with a different person's ID.
        if (name.isNotEmpty()) return WifeRow("", name)
        // Legacy records may record the wife solely as an explicit Wife dependent.
        // Ambiguous records are not guessed or combined.
        val only = wifeDependents.singleOrNull()
        return only?.takeIf { valid.matches(it.memberId) } ?: WifeRow("", "")
    }
}
