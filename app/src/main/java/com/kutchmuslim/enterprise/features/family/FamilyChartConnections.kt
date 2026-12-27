package com.kutchmuslim.enterprise.features.family

import kotlin.math.abs

/**
 * Screen-independent connector geometry. All points are in the chart's logical
 * coordinates; Canvas converts them to pixels using LocalDensity.
 *
 * The source of a two-parent stem is a visual PARENT PAIR when both parents
 * have separately documented parent-child edges. This is independent of
 * marriage: the visual pink connector never creates a spouse relationship.
 * Spouse-derived, unconfirmed parent edges are excluded by FamilyChartLayout.
 */
internal data class FamilyBranchRoute(
    val parentIds: Set<String>,
    val childIds: Set<String>,
    val fromCouple: Boolean,
    val paths: List<List<FamilyChartPoint>>
)

internal fun buildFamilyBranchRoutes(
    edges: List<FamilyChartEdge>,
    positions: Map<String, FamilyChartPoint>
): List<FamilyBranchRoute> {
    fun center(id: String): FamilyChartPoint? = positions[id]?.let {
        FamilyChartPoint(it.x + 72f, it.y + 44f)
    }
    fun bottom(id: String): FamilyChartPoint? = positions[id]?.let {
        FamilyChartPoint(it.x + 72f, it.y + 90f)
    }
    fun top(id: String): FamilyChartPoint? = positions[id]?.let {
        FamilyChartPoint(it.x + 72f, it.y - 2f)
    }
    val parentEdges = edges.filter {
        it.kind == "parent" && it.from in positions && it.to in positions
    }
    // Children sharing the exact same recorded parents share one connector bus.
    // In particular, one recorded parent + their spouse is NOT a two-parent bus.
    val byParents = parentEdges.groupBy { it.to }
        .entries.groupBy { (_, links) ->
            links.map { it.from }.distinct().sorted().joinToString("|")
        }

    return byParents.values.mapNotNull { group ->
        val parentIds = group.first().value.map { it.from }.distinct()
        val childIds = group.map { it.key }.distinct()
        val childTops = childIds.mapNotNull(::top)
        if (parentIds.isEmpty() || childTops.isEmpty()) return@mapNotNull null

        val hasCouple = parentIds.size == 2
        val anchor = when {
            hasCouple -> {
                val first = center(parentIds[0]) ?: return@mapNotNull null
                val second = center(parentIds[1]) ?: return@mapNotNull null
                // Lies on the visible parent-pair connector (pink) even
                // when marriage has not been independently documented.
                FamilyChartPoint(
                    (first.x + second.x) / 2f,
                    (first.y + second.y) / 2f
                )
            }
            parentIds.size == 1 -> bottom(parentIds.single())
            else -> null
        }

        if (anchor != null) {
            val nearestChildY = if (childTops.any { it.y >= anchor.y }) {
                childTops.filter { it.y >= anchor.y }.minOf { it.y }
            } else {
                childTops.maxOf { it.y }
            }
            // Put the sibling bus strictly between the parent/couple anchor
            // and the child row, even when family nodes have been dragged.
            val laneY = anchor.y + (nearestChildY - anchor.y) * .68f
            val xs = childTops.map { it.x } + anchor.x
            val busStart = FamilyChartPoint(xs.minOrNull() ?: anchor.x, laneY)
            val busEnd = FamilyChartPoint(xs.maxOrNull() ?: anchor.x, laneY)
            val paths = buildList {
                if (abs(laneY - anchor.y) > .01f) {
                    add(listOf(anchor, FamilyChartPoint(anchor.x, laneY)))
                }
                if (busEnd.x - busStart.x > .01f) {
                    add(listOf(busStart, busEnd))
                }
                for (child in childTops) {
                    add(listOf(FamilyChartPoint(child.x, laneY), child))
                }
            }
            FamilyBranchRoute(parentIds.toSet(), childIds.toSet(), hasCouple, paths)
        } else {
            // Fallback for one parent or invalid/ambiguous multi-parent data:
            // draw individual charcoal links without inventing new relatives.
            val paths = group.flatMap { (_, links) ->
                links.mapNotNull edgeLoop@{ edge ->
                    val a = bottom(edge.from) ?: return@edgeLoop null
                    val b = top(edge.to) ?: return@edgeLoop null
                    val middle = (a.y + b.y) / 2f
                    listOf(a, FamilyChartPoint(a.x, middle),
                        FamilyChartPoint(b.x, middle), b)
                }
            }
            FamilyBranchRoute(parentIds.toSet(), childIds.toSet(), false, paths)
        }
    }
}
