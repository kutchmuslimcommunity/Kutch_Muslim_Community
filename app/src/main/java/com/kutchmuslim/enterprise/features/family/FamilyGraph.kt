package com.kutchmuslim.enterprise.features.family

import com.kutchmuslim.enterprise.core.common.bilingual.BilingualText

internal data class FamilyPerson(
    val id: String,
    var name: String = "",
    var gender: String = "",
    var registered: Boolean = false,
    var nameEn: String = "",
    var nameGu: String = "",
    /** Scoped name-only reference. Not a Member ID and never identity-matched. */
    var referenceOnly: Boolean = false,
    val parents: MutableSet<String> = linkedSetOf(),
    val spouses: MutableSet<String> = linkedSetOf(),
    val children: MutableSet<String> = linkedSetOf(),
    val siblings: MutableSet<String> = linkedSetOf(),
    val declaredGrandparents: MutableSet<String> = linkedSetOf(),
    val declaredGrandchildren: MutableSet<String> = linkedSetOf(),
    /** Household visibility inferred from a single spouse, not proven parentage. */
    val derivedParents: MutableSet<String> = linkedSetOf(),
    val derivedChildren: MutableSet<String> = linkedSetOf()
) {
    fun displayName(gu: Boolean): String =
        (if (gu) nameGu else nameEn).ifBlank { name }.ifBlank { "Relative" }
}

/**
 * Family graph derived solely from privacy-filtered server records.
 * Every actual person is keyed by an exact eight-digit Member ID. Legacy
 * name-only references can be displayed locally, under the single owner and
 * role that supplied the text, but are NEVER combined by name across records.
 * All edges are view-only; this code does not write to Firestore.
 */
internal class FamilyGraph(records: List<Map<String, Any?>>) {
    val people = linkedMapOf<String, FamilyPerson>()
    val issues: MutableList<String> = mutableListOf()

    private fun memberId(raw: Any?): String = (raw as? String)
        ?.takeIf { it.matches(Regex("[0-9]{8}")) }.orEmpty()
    private fun role(raw: Any?): String = (raw as? String)
        ?.trim()?.lowercase(java.util.Locale.ROOT).orEmpty()
    private fun label(raw: Any?): String = (raw as? String)?.trim()?.take(80).orEmpty()
    private fun male(g: String) = g.equals("male", true)
    private fun female(g: String) = g.equals("female", true)
    private val explicitFather = linkedMapOf<String, String>()
    private val explicitMother = linkedMapOf<String, String>()
    private val fatherSlots = linkedMapOf<String, String>()
    private val motherSlots = linkedMapOf<String, String>()

    private fun node(id: String, name: String = "", gender: String = ""): FamilyPerson =
        people.getOrPut(id) { FamilyPerson(id, label(name), gender) }.also { person ->
            if (person.name.isBlank() && name.isNotBlank()) person.name = label(name)
            if (person.gender.isBlank() && gender.isNotBlank()) person.gender = gender
        }

    private fun compatibleGender(memberId: String, expected: String): Boolean {
        val actual = people[memberId]?.gender.orEmpty()
        return actual.isBlank() || expected.isBlank() || actual.equals(expected, true)
    }

    private fun ancestorOf(ancestorId: String, personId: String): Boolean {
        val pending = ArrayDeque<String>()
        pending.add(personId)
        val seen = hashSetOf<String>()
        while (pending.isNotEmpty()) {
            val current = pending.removeFirst()
            if (!seen.add(current)) continue
            if (current == ancestorId) return true
            for (parent in people[current]?.parents.orEmpty()) pending.add(parent)
        }
        return false
    }

    private fun parentLink(child: FamilyPerson, parentId: String, expectedGender: String = "") {
        if (parentId.isBlank() || child.id == parentId) {
            if (parentId == child.id) issues.add("Self-parent reference rejected")
            return
        }
        if (!compatibleGender(parentId, expectedGender)) {
            issues.add("Parent gender conflict")
            return
        }
        val parent = node(parentId, gender = expectedGender)
        val g = parent.gender
        val slot = when {
            male(g) -> fatherSlots
            female(g) -> motherSlots
            else -> null
        }
        val authoritative = when {
            male(g) -> explicitFather[child.id]
            female(g) -> explicitMother[child.id]
            else -> null
        }
        if (authoritative != null && authoritative != parentId) {
            issues.add("Contradictory parent Member IDs")
            return
        }
        if (slot != null && slot[child.id] != null && slot[child.id] != parentId) {
            issues.add("Multiple parents in the same role")
            return
        }
        if (ancestorOf(child.id, parentId)) {
            issues.add("Circular ancestry rejected")
            return
        }
        if (slot != null) slot[child.id] = parentId
        child.parents.add(parent.id)
        parent.children.add(child.id)
    }

    private fun spouseLink(owner: FamilyPerson, otherId: String, expectedGender: String = "") {
        if (otherId.isBlank() || owner.id == otherId) return
        if (!compatibleGender(otherId, expectedGender)) {
            issues.add("Spouse gender conflict")
            return
        }
        val spouse = node(otherId, gender = expectedGender)
        owner.spouses.add(spouse.id)
        spouse.spouses.add(owner.id)
    }

    private fun contextual(owner: FamilyPerson, field: String, name: String, gender: String) {
        val cleaned = label(name)
        if (cleaned.isBlank()) return
        // ID is a LOCAL presentation key, not a Member ID or Aadhaar value.
        val scopedKey = "unlinked:${owner.id}:$field"
        val placeholder = node(scopedKey, cleaned, gender)
        placeholder.referenceOnly = true
        when (field) {
            "father", "mother" -> parentLink(owner, scopedKey, gender)
            "wife", "husband" -> spouseLink(owner, scopedKey, gender)
        }
    }

    init {
        // Pass 1: known Member IDs and their authoritative display properties.
        for (record in records) {
            val id = memberId(record["memberId"])
            if (id.isEmpty()) continue
            val person = node(id)
            person.name = listOf("name", "surname")
                .map { label(record[it]) }.filter(String::isNotBlank).joinToString(" ")
            person.gender = label(record["gender"])
            person.registered = true // Source record returned; not proof of OTP verification.
            fun translated(language: String): String = listOf("name", "surname")
                .map { BilingualText.fromDocument(record, it).display(language) }
                .filter(String::isNotBlank).joinToString(" ")
            person.nameEn = translated("en")
            person.nameGu = translated("gu")
            memberId(record["fatherAadhaar"]).takeIf(String::isNotEmpty)?.let { explicitFather[id] = it }
            memberId(record["motherAadhaar"]).takeIf(String::isNotEmpty)?.let { explicitMother[id] = it }
        }

        // Attach names already stored WITH the referenced Member IDs on
        // an authorized record. This fills an unregistered parent's/spouse's
        // portrait without matching people by name. Registered records won
        // above and are never overwritten by someone else's reference text.
        fun namedReference(id: String, given: String, surname: String, gender: String) {
            if (id.isBlank()) return
            val display = listOf(label(given), label(surname))
                .filter(String::isNotBlank).joinToString(" ")
            if (display.isBlank()) return
            val known = node(id, gender = gender)
            if (!known.registered && known.name.isBlank()) {
                known.name = display
                if (known.nameEn.isBlank()) known.nameEn = display
            }
        }
        for (record in records) {
            namedReference(
                memberId(record["fatherAadhaar"]),
                label(record["fatherName"]), label(record["fatherSurname"]), "Male"
            )
            namedReference(
                memberId(record["motherAadhaar"]),
                label(record["motherGivenName"]).ifBlank { label(record["motherName"]) },
                label(record["motherSurname"]), "Female"
            )
            namedReference(
                memberId(record["husbandAadhaar"]),
                label(record["husbandName"]), label(record["husbandSurname"]), "Male"
            )
            namedReference(
                memberId(record["wifeAadhaar"]),
                label(record["wifeName"]), label(record["wifeSurname"]), "Female"
            )
        }

        // Pass 2: direct parental IDs take priority over dependent assertions.
        for (record in records) {
            val person = people[memberId(record["memberId"])] ?: continue
            parentLink(person, memberId(record["fatherAadhaar"]), "Male")
            parentLink(person, memberId(record["motherAadhaar"]), "Female")
        }

        // Pass 3: reverse ID links, typed dependents and explicit sibling IDs.
        for (record in records) {
            val person = people[memberId(record["memberId"])] ?: continue
            spouseLink(person, memberId(record["husbandAadhaar"]), "Male")
            spouseLink(person, memberId(record["wifeAadhaar"]), "Female")
            val dependents = record["familyDependents"] as? List<*> ?: emptyList<Any>()
            for (entry in dependents.take(40)) {
                val item = entry as? Map<*, *> ?: continue
                val otherId = memberId(item["memberId"])
                if (otherId.isBlank() || otherId == person.id) continue
                val relation = role(item["relationship"])
                val expected = when (relation) {
                    "son", "father", "husband", "brother", "grandfather" -> "Male"
                    "daughter", "mother", "wife", "sister", "grandmother" -> "Female"
                    else -> continue
                }
                if (!compatibleGender(otherId, expected)) {
                    issues.add("Dependent gender conflict")
                    continue
                }
                val display = listOf(label(item["givenName"]), label(item["surname"]))
                    .filter(String::isNotBlank).joinToString(" ")
                val other = node(otherId, display, expected)
                if (!other.registered) {
                    if (other.nameEn.isBlank()) other.nameEn = label(item["nameEn"])
                    if (other.nameGu.isBlank()) other.nameGu = label(item["nameGu"])
                }
                when (relation) {
                    "son", "daughter" -> parentLink(other, person.id)
                    "father", "mother" -> parentLink(person, otherId, expected)
                    "husband", "wife" -> spouseLink(person, otherId, expected)
                    "brother", "sister" -> {
                        person.siblings.add(otherId)
                        other.siblings.add(person.id)
                    }
                    "grandfather", "grandmother" -> {
                        person.declaredGrandparents.add(otherId)
                        other.declaredGrandchildren.add(person.id)
                    }
                }
            }
            for (rawId in (record["children"] as? List<*>).orEmpty().take(40)) {
                val childId = memberId(rawId)
                if (childId.isNotBlank() && childId != person.id) parentLink(node(childId), person.id)
            }
            for (rawId in (record["siblings"] as? List<*>).orEmpty().take(40)) {
                val siblingId = memberId(rawId)
                if (siblingId.isNotBlank() && siblingId != person.id) {
                    person.siblings.add(siblingId)
                    node(siblingId).siblings.add(person.id)
                }
            }
        }

        // Pass 4: contextual display of relatives known only by a name. Such
        // references cannot merge across registrations or establish identity.
        for (record in records) {
            val person = people[memberId(record["memberId"])] ?: continue
            fun hasParent(g: String): Boolean = person.parents.any {
                people[it]?.gender?.equals(g, true) == true
            }
            if (!hasParent("Male") && memberId(record["fatherAadhaar"]).isBlank()) {
                contextual(person, "father", label(record["fatherName"]), "Male")
            }
            if (!hasParent("Female") && memberId(record["motherAadhaar"]).isBlank()) {
                val mother = label(record["motherGivenName"]).ifBlank { label(record["motherName"]) }
                contextual(person, "mother", mother, "Female")
            }
            // A known spouse ID always takes precedence over name-only text.
            if (person.spouses.isEmpty()) {
                contextual(person, "wife", label(record["wifeName"]), "Female")
                if (person.spouses.isEmpty()) contextual(person, "husband", label(record["husbandName"]), "Male")
            }
        }

        // Pass 5: siblings from common documented parents. No sibling inference
        // from spouse-derived household associations.
        for (person in people.values.toList()) {
            for (parentId in person.parents.toList()) {
                for (siblingId in people[parentId]?.children.orEmpty()) {
                    if (siblingId != person.id) {
                        person.siblings.add(siblingId)
                        people[siblingId]?.siblings?.add(person.id)
                    }
                }
            }
        }

        // Pass 6: unambiguous view-only spouse/child household association.
        val originalChildren = people.mapValues { it.value.children.toSet() }
        for (person in people.values.toList()) {
            if (person.referenceOnly || person.spouses.size != 1) continue
            val partner = people[person.spouses.single()] ?: continue
            if (partner.referenceOnly || partner.spouses != setOf(person.id)) continue
            if (person.gender.isBlank() || partner.gender.isBlank() ||
                person.gender.equals(partner.gender, true)) continue
            for (childId in originalChildren[person.id].orEmpty()) {
                val child = people[childId] ?: continue
                if (child.referenceOnly || childId == partner.id || childId in partner.children) continue
                if (child.parents.any { it != person.id && it != partner.id }) continue
                // Never override an explicit parental ID from the child's record.
                if (male(partner.gender) && explicitFather[childId] != null &&
                    explicitFather[childId] != partner.id) continue
                if (female(partner.gender) && explicitMother[childId] != null &&
                    explicitMother[childId] != partner.id) continue
                partner.children.add(childId)
                partner.derivedChildren.add(childId)
                child.parents.add(partner.id)
                child.derivedParents.add(partner.id)
            }
        }
    }

    fun relatives(id: String): Map<String, List<FamilyPerson>> {
        val self = people[id] ?: return emptyMap()
        fun expand(ids: Set<String>, select: (FamilyPerson) -> Set<String>): Set<String> =
            ids.flatMap { people[it]?.let(select).orEmpty() }.toSet()
        fun persons(ids: Set<String>) = ids.asSequence().filter { it != id }
            .mapNotNull { people[it] }.distinctBy { it.id }.sortedBy { it.id }.toList()
        val grandparents = expand(self.parents) { it.parents } + self.declaredGrandparents
        val greatGrandparents = expand(grandparents) { it.parents }
        val uncles = expand(self.parents) { it.siblings }
        val grandchildren = expand(self.children) { it.children } + self.declaredGrandchildren
        val greatGrandchildren = expand(grandchildren) { it.children }
        val groups = linkedMapOf(
            "Self" to persons(setOf(self.id)) + self,
            "Parents" to persons(self.parents),
            "Spouses" to persons(self.spouses),
            "Children" to persons(self.children),
            "Siblings" to persons(self.siblings),
            "Grandparents" to persons(grandparents),
            "Great-grandparents" to persons(greatGrandparents),
            "Grandchildren" to persons(grandchildren),
            "Great-grandchildren" to persons(greatGrandchildren),
            "Parents-in-law" to persons(expand(self.spouses) { it.parents }),
            "Children-in-law" to persons(expand(self.children) { it.spouses }),
            "Siblings-in-law" to persons(expand(self.spouses) { it.siblings } +
                expand(self.siblings) { it.spouses }),
            "Uncles / Aunts" to persons(uncles),
            "Nephews / Nieces" to persons(expand(self.siblings) { it.children }),
            "Cousins" to persons(expand(uncles) { it.children })
        )
        // Extended relatives are connected by existing graph edges only, with
        // bounded breadth-first traversal. No global name-based matching.
        val alreadyShown = groups.values.flatten().map { it.id }.toSet()
        val visited = linkedSetOf(id)
        var frontier = setOf(id)
        repeat(7) {
            val next = frontier.flatMap { current ->
                people[current]?.let { it.parents + it.children + it.siblings + it.spouses }.orEmpty()
            }.filter { it !in visited }.toSet()
            visited.addAll(next)
            frontier = next
        }
        groups["Extended relatives"] = persons(visited - alreadyShown)
        return groups
    }
}
