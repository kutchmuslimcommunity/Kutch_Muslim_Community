package com.kutchmuslim.enterprise.features.family

import org.junit.Assert.*
import org.junit.Test

/** Synthetic eight-digit test IDs only: never writes live community members. */
class FamilyGraphTest {
    private fun dep(memberId: String, relation: String, name: String = "") =
        mapOf("memberId" to memberId, "relationship" to relation, "givenName" to name)

    private fun home() = FamilyGraph(listOf(
        mapOf<String, Any?>(
            "memberId" to "31415926", "name" to "Person A", "gender" to "Male",
            "wifeName" to "unmatched legacy display name",
            "familyDependents" to listOf(
                dep("27182818", "Wife", "Spouse old label"),
                dep("16180339", "Son", "Child C")
            )
        ),
        mapOf<String, Any?>(
            "memberId" to "27182818", "name" to "A completely different display name",
            "gender" to "Female", "husbandAadhaar" to "31415926"
        )
    ))

    @Test fun spouseIdAndSonIdConnectBothDirectionsWithDifferentNames() {
        val graph = home()
        assertEquals(listOf("27182818"),
            graph.relatives("31415926").getValue("Spouses").map { it.id })
        assertEquals(listOf("31415926"),
            graph.relatives("27182818").getValue("Spouses").map { it.id })
        assertEquals(listOf("16180339"),
            graph.relatives("31415926").getValue("Children").map { it.id })
        assertEquals(listOf("16180339"),
            graph.relatives("27182818").getValue("Children").map { it.id })
        assertEquals(setOf("31415926", "27182818"),
            graph.people.getValue("16180339").parents)
        assertTrue("16180339" in graph.people.getValue("27182818").derivedChildren)
        assertTrue("27182818" in graph.people.getValue("16180339").derivedParents)
        assertFalse(graph.people.keys.any { it.startsWith("virtual:") })
        assertEquals(3, graph.people.size)
    }

    @Test fun chartShowsBothParentsButDoesNotInventSpouseFromCoparenting() {
        val graph = home()
        val layout = buildFamilyChartLayout(graph)
        // A spouse-derived household association is not a verified parent edge.
        assertEquals(1, layout.edges.count { it.kind == "parent" })
        assertEquals(1, layout.edges.count { it.kind == "spouse" })
    }

    @Test fun spouseDependentOnlyAndChildWithoutCensusAreRecognized() {
        val graph = FamilyGraph(listOf(
            mapOf<String, Any?>("memberId" to "31415926", "gender" to "Male",
                "familyDependents" to listOf(dep("27182818", "Wife"), dep("16180339", "Son"))),
            mapOf<String, Any?>("memberId" to "27182818", "gender" to "Female",
                "familyDependents" to listOf(dep("31415926", "Husband")))
        ))
        assertEquals(listOf("16180339"), graph.relatives("27182818").getValue("Children").map { it.id })
        assertFalse(graph.people.getValue("16180339").registered)
    }

    @Test fun lateRegisteredChildWithSameIdUpgradesPlaceholderInsteadOfDuplication() {
        val graph = FamilyGraph(listOf(
            mapOf<String, Any?>("memberId" to "31415926", "gender" to "Male",
                "wifeAadhaar" to "27182818", "children" to listOf("16180339")),
            mapOf<String, Any?>("memberId" to "27182818", "gender" to "Female"),
            mapOf<String, Any?>("memberId" to "16180339", "name" to "Child", "gender" to "Male")
        ))
        assertEquals(3, graph.people.size)
        assertTrue(graph.people.getValue("16180339").registered)
        assertEquals(setOf("31415926", "27182818"), graph.people.getValue("16180339").parents)
    }

    @Test fun sameNamesDifferentIdsAreAlwaysSeparatePeople() {
        val graph = FamilyGraph(listOf(
            mapOf("memberId" to "31415926", "name" to "Same"),
            mapOf("memberId" to "27182818", "name" to "Same")
        ))
        assertEquals(2, graph.people.size)
        assertTrue(graph.relatives("31415926").getValue("Spouses").isEmpty())
    }

    @Test fun nameOnlyWifeIsScopedReferenceNotMemberIdentity() {
        val graph = FamilyGraph(listOf(mapOf("memberId" to "31415926", "wifeName" to "Someone")))
        assertEquals(2, graph.people.size)
        val wife = graph.relatives("31415926").getValue("Spouses").single()
        assertTrue(wife.referenceOnly)
        assertTrue(wife.id.startsWith("unlinked:31415926:wife"))
        assertEquals("Someone", wife.name)
        assertFalse(wife.registered)
    }

    @Test fun reverseHusbandIdLinksEvenWhenWifeFieldWasNeverSaved() {
        val graph = FamilyGraph(listOf(
            mapOf("memberId" to "31415926", "name" to "Old display"),
            mapOf("memberId" to "27182818", "name" to "Different", "gender" to "Female",
                "husbandAadhaar" to "31415926")
        ))
        assertEquals(listOf("27182818"), graph.relatives("31415926").getValue("Spouses").map { it.id })
    }

    @Test fun explicitParentsAndSiblingsUseOnlyIds() {
        val graph = FamilyGraph(listOf(
            mapOf("memberId" to "31415926", "fatherAadhaar" to "87654321", "motherAadhaar" to "76543210"),
            mapOf("memberId" to "65432109", "fatherAadhaar" to "87654321", "motherAadhaar" to "76543210")
        ))
        assertEquals(setOf("87654321", "76543210"), graph.people.getValue("31415926").parents)
        assertEquals(listOf("65432109"), graph.relatives("31415926").getValue("Siblings").map { it.id })
    }

    @Test fun doesNotInferAnotherMotherWhenChildAlreadyHasOne() {
        val graph = FamilyGraph(listOf(
            mapOf<String, Any?>("memberId" to "31415926", "gender" to "Male",
                "wifeAadhaar" to "27182818", "familyDependents" to listOf(dep("16180339", "Son"))),
            mapOf("memberId" to "27182818", "gender" to "Female"),
            mapOf("memberId" to "16180339", "motherAadhaar" to "98765432")
        ))
        assertFalse("16180339" in graph.people.getValue("27182818").children)
        assertEquals(setOf("31415926", "98765432"), graph.people.getValue("16180339").parents)
    }

    @Test fun multipleSpousesDoNotAutomaticallyBecomeParentsOfAllChildren() {
        val graph = FamilyGraph(listOf(
            mapOf<String, Any?>("memberId" to "31415926", "gender" to "Male",
                "familyDependents" to listOf(dep("27182818", "Wife"),
                    dep("47654321", "Wife"), dep("16180339", "Son"))),
            mapOf("memberId" to "27182818", "gender" to "Female"),
            mapOf("memberId" to "47654321", "gender" to "Female")
        ))
        assertEquals(2, graph.people.getValue("31415926").spouses.size)
        assertFalse("16180339" in graph.people.getValue("27182818").children)
        assertFalse("16180339" in graph.people.getValue("47654321").children)
    }

    @Test fun distinctSpouseIdsAreNeverMergedByMatchingNames() {
        val graph = FamilyGraph(listOf(
            mapOf<String, Any?>("memberId" to "31415926", "gender" to "Male",
                "familyDependents" to listOf(dep("27182818", "Wife"), dep("47654321", "Wife"))),
            mapOf("memberId" to "27182818", "name" to "Same", "gender" to "Female"),
            mapOf("memberId" to "47654321", "name" to "Same", "gender" to "Female")
        ))
        assertEquals(setOf("27182818", "47654321"), graph.people.getValue("31415926").spouses)
    }

    @Test fun contradictoryRegisteredGenderBlocksRelationship() {
        val graph = FamilyGraph(listOf(
            mapOf("memberId" to "31415926", "wifeAadhaar" to "27182818"),
            mapOf("memberId" to "27182818", "gender" to "Male")
        ))
        assertTrue(graph.people.getValue("31415926").spouses.isEmpty())
    }

    @Test fun selfLinksAndInvalidIdsAreRejected() {
        val graph = FamilyGraph(listOf(mapOf<String, Any?>(
            "memberId" to "31415926", "fatherAadhaar" to "31415926",
            "wifeAadhaar" to "12345-678", "children" to listOf("31415926", "garbage")
        )))
        assertEquals(1, graph.people.size)
        assertTrue(graph.people.getValue("31415926").parents.isEmpty())
        assertTrue(graph.people.getValue("31415926").spouses.isEmpty())
    }

    @Test fun maleSonOfWifeIsHouseholdChildOfOnlyRecordedHusband() {
        val graph = FamilyGraph(listOf(
            mapOf<String, Any?>("memberId" to "31415926", "gender" to "Male",
                "wifeAadhaar" to "27182818"),
            mapOf<String, Any?>("memberId" to "27182818", "gender" to "Female",
                "familyDependents" to listOf(dep("16180339", "Son")))
        ))
        assertTrue("16180339" in graph.people.getValue("31415926").children)
        assertTrue("16180339" in graph.people.getValue("31415926").derivedChildren)
    }

    @Test fun coParentsAreNotAutomaticallyMarried() {
        val graph = FamilyGraph(listOf(
            mapOf("memberId" to "31415926", "children" to listOf("16180339")),
            mapOf("memberId" to "27182818", "children" to listOf("16180339"))
        ))
        val layout = buildFamilyChartLayout(graph)
        assertFalse(layout.edges.any { it.kind == "spouse" })
        assertEquals(2, layout.edges.count { it.kind == "parent" })
    }

    @Test fun dependentDisplayNamesDoNotAffectIdentity() {
        val graph = FamilyGraph(listOf(mapOf<String, Any?>(
            "memberId" to "31415926", "gender" to "Male",
            "familyDependents" to listOf(mapOf("memberId" to "16180339", "relationship" to "Son",
                "givenName" to "Alias", "nameGu" to "બાળક"))
        )))
        assertEquals("બાળક", graph.people.getValue("16180339").displayName(true))
        assertEquals(listOf("16180339"), graph.relatives("31415926").getValue("Children").map { it.id })
    }
    @Test fun noIdParentsAreShownOnlyUnderTheirChildAndAsInLaws() {
        val graph = FamilyGraph(listOf(
            mapOf("memberId" to "31415926", "gender" to "Male", "wifeAadhaar" to "27182818"),
            mapOf("memberId" to "27182818", "gender" to "Female",
                "fatherName" to "Unknown Father", "motherName" to "Unknown Mother")
        ))
        val inlaws = graph.relatives("31415926").getValue("Parents-in-law")
        assertEquals(2, inlaws.size)
        assertTrue(inlaws.all { it.referenceOnly })
        assertEquals(setOf("Unknown Father", "Unknown Mother"), inlaws.map { it.name }.toSet())
        assertEquals(4, graph.people.size)
    }

    @Test fun registeredIdSupersedesNameOnlySpouseWithoutDuplicate() {
        val graph = FamilyGraph(listOf(
            mapOf("memberId" to "31415926", "wifeName" to "Some old spelling"),
            mapOf("memberId" to "27182818", "gender" to "Female", "husbandAadhaar" to "31415926")
        ))
        assertEquals(listOf("27182818"), graph.relatives("31415926").getValue("Spouses").map { it.id })
        assertEquals(2, graph.people.size)
    }

    @Test fun grandparentsAndGreatGrandparentsTraverseMemberIds() {
        val graph = FamilyGraph(listOf(
            mapOf("memberId" to "31415926", "fatherAadhaar" to "27182818"),
            mapOf("memberId" to "27182818", "fatherAadhaar" to "16180339"),
            mapOf("memberId" to "16180339", "fatherAadhaar" to "98765432")
        ))
        assertEquals(listOf("16180339"), graph.relatives("31415926").getValue("Grandparents").map { it.id })
        assertEquals(listOf("98765432"), graph.relatives("31415926").getValue("Great-grandparents").map { it.id })
        assertEquals(listOf("31415926"), graph.relatives("98765432").getValue("Great-grandchildren").map { it.id })
    }

    @Test fun explicitlyDeclaredGrandfatherDoesNotInventMissingParent() {
        val graph = FamilyGraph(listOf(mapOf<String, Any?>(
            "memberId" to "31415926",
            "familyDependents" to listOf(dep("16180339", "Grandfather"))
        )))
        assertEquals(listOf("16180339"), graph.relatives("31415926").getValue("Grandparents").map { it.id })
        assertTrue(graph.people.getValue("31415926").parents.isEmpty())
    }

    @Test fun contradictoryParentIdDoesNotOverrideChildOwnFatherId() {
        val graph = FamilyGraph(listOf(
            mapOf<String,Any?>("memberId" to "31415926", "gender" to "Male",
                "familyDependents" to listOf(dep("16180339", "Son"))),
            mapOf("memberId" to "16180339", "fatherAadhaar" to "98765432")
        ))
        assertEquals(setOf("98765432"), graph.people.getValue("16180339").parents)
        assertTrue(graph.issues.isNotEmpty())
    }

    @Test fun circularParentReferencesAreRejectedAndReported() {
        val graph = FamilyGraph(listOf(
            mapOf("memberId" to "31415926", "fatherAadhaar" to "27182818"),
            mapOf("memberId" to "27182818", "fatherAadhaar" to "31415926")
        ))
        assertTrue(graph.issues.any { it.contains("Circular") })
        assertFalse(graph.people.getValue("31415926").parents.contains("31415926"))
    }

}

