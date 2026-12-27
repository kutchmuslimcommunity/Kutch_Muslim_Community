package com.kutchmuslim.enterprise.features.family

import org.junit.Assert.*
import org.junit.Test
import kotlin.math.abs

/** Layout-only synthetic identities. No live member data or Firebase writes. */
class FamilyChartConnectionsTest {
    private val parentOne = "31000001"
    private val parentTwo = "31000002"
    private val childOne = "31000003"
    private val childTwo = "31000004"
    private val otherSpouse = "31000005"

    private fun point(x: Float, y: Float) = FamilyChartPoint(x, y)
    private fun approx(actual: Float, expected: Float) {
        assertTrue("Expected $expected but was $actual", abs(actual - expected) < .001f)
    }
    private fun edges(vararg edges: FamilyChartEdge) = edges.toList()
    private fun spouse(a: String, b: String) = FamilyChartEdge(a, b, "spouse")
    private fun parent(a: String, b: String) = FamilyChartEdge(a, b, "parent")

    @Test fun recordedCoupleStemTouchesMarriageLineAndTwoChildrenShareBus() {
        val positions = mapOf(
            parentOne to point(0f, 0f), parentTwo to point(195f, 0f),
            childOne to point(0f, 235f), childTwo to point(195f, 235f)
        )
        val routes = buildFamilyBranchRoutes(
            edges(spouse(parentOne, parentTwo), parent(parentOne, childOne),
                parent(parentTwo, childOne), parent(parentOne, childTwo),
                parent(parentTwo, childTwo)), positions
        )
        val route = routes.single()
        assertTrue(route.fromCouple)
        assertEquals(setOf(parentOne, parentTwo), route.parentIds)
        assertEquals(setOf(childOne, childTwo), route.childIds)
        // Horizontal spouse line joins parent portrait centers at y=44.
        val stemStart = route.paths.first().first()
        approx(stemStart.x, (72f + 267f) / 2f)
        approx(stemStart.y, 44f)
        val laneY = route.paths.first().last().y
        assertTrue(laneY > 44f && laneY < 233f)
        assertTrue("Each child must reach the shared bus",
            listOf(72f, 267f).all { x -> route.paths.any { path ->
                path.first().x == x && path.first().y == laneY &&
                    path.last().y == 233f
            } })
    }

    @Test fun singleRecordedParentDoesNotAttachChildToUnrecordedSpouse() {
        val positions = mapOf(
            parentOne to point(0f, 0f), parentTwo to point(195f, 0f),
            childOne to point(0f, 235f)
        )
        val route = buildFamilyBranchRoutes(
            edges(spouse(parentOne, parentTwo), parent(parentOne, childOne)),
            positions
        ).single()
        assertFalse(route.fromCouple)
        assertEquals(setOf(parentOne), route.parentIds)
        approx(route.paths.first().first().x, 72f)
        approx(route.paths.first().first().y, 90f)
    }

    @Test fun twoDocumentedParentsGetVisualPairBusWithoutInventingMarriageRecord() {
        val positions = mapOf(
            parentOne to point(0f, 0f), parentTwo to point(195f, 0f),
            childOne to point(90f, 235f)
        )
        val route = buildFamilyBranchRoutes(
            edges(parent(parentOne, childOne), parent(parentTwo, childOne)),
            positions
        ).single()
        // This is a PINK visual parent pair, not a saved marital relation.
        assertTrue(route.fromCouple)
        assertEquals(setOf(parentOne, parentTwo), route.parentIds)
        assertTrue(route.paths.first().first().y == 44f)
        assertTrue(route.paths.any { it.last().y == 233f })
    }

    @Test fun spouseOnlyAssociationDoesNotCreateFalseSecondParentConnector() {
        val graph = FamilyGraph(listOf(
            mapOf<String, Any?>("memberId" to parentOne, "gender" to "Male",
                "wifeAadhaar" to parentTwo, "children" to listOf(childOne)),
            mapOf<String, Any?>("memberId" to parentTwo, "gender" to "Female")
        ))
        val layout = buildFamilyChartLayout(graph)
        assertEquals(1, layout.edges.count { it.kind == "parent" && it.to == childOne })
        val route = buildFamilyBranchRoutes(layout.edges, layout.positions).single()
        assertFalse(route.fromCouple)
        assertEquals(setOf(parentOne), route.parentIds)
    }

    @Test fun draggingParentRecomputesMarriageLineAnchorWithoutLosingConnection() {
        val positions = mapOf(
            parentOne to point(0f, 0f), parentTwo to point(195f, 40f),
            childOne to point(90f, 235f)
        )
        val route = buildFamilyBranchRoutes(
            edges(spouse(parentOne, parentTwo), parent(parentOne, childOne),
                parent(parentTwo, childOne)), positions
        ).single()
        assertTrue(route.fromCouple)
        // The marriage elbow travels through x=(72+267)/2 and y between 44 and 84.
        approx(route.paths.first().first().x, 169.5f)
        approx(route.paths.first().first().y, 64f)
    }

    @Test fun explicitSiblingsDoNotCollapseUnrelatedSpouseGroupsIntoOneHugeRow() {
        val graph = FamilyGraph(listOf(
            mapOf<String, Any?>("memberId" to parentOne, "gender" to "Male",
                "wifeAadhaar" to parentTwo, "children" to listOf(childOne, childTwo)),
            mapOf<String, Any?>("memberId" to parentTwo, "gender" to "Female"),
            mapOf<String, Any?>("memberId" to childOne, "gender" to "Male",
                "wifeAadhaar" to otherSpouse),
            mapOf<String, Any?>("memberId" to childTwo, "gender" to "Male"),
            mapOf<String, Any?>("memberId" to otherSpouse, "gender" to "Female")
        ))
        val layout = buildFamilyChartLayout(graph)
        assertEquals(layout.positions.getValue(parentOne).y,
            layout.positions.getValue(parentTwo).y)
        assertEquals(layout.positions.getValue(childOne).y,
            layout.positions.getValue(childTwo).y)
        assertEquals(layout.positions.getValue(childOne).y,
            layout.positions.getValue(otherSpouse).y)
        assertTrue(layout.positions.getValue(parentOne).y <
            layout.positions.getValue(childOne).y)
        val parentCouple = listOf(parentOne, parentTwo)
            .map { layout.positions.getValue(it).x }.sorted()
        assertEquals(195f, parentCouple[1] - parentCouple[0], 0.001f)
    }
}
