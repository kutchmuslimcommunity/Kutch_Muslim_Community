
package com.kutchmuslim.enterprise.features.family

import kotlin.math.max

internal data class FamilyChartEdge(
    val from: String,
    val to: String,
    val kind: String
) {
    val key: String
        get() = "$kind:$from:$to"
}

internal data class FamilyChartPoint(
    val x: Float,
    val y: Float
)

internal data class FamilyChartLayout(
    val positions: Map<String, FamilyChartPoint>,
    val edges: List<FamilyChartEdge>,
    val width: Float,
    val height: Float
) {
    fun focus(id: String): Set<String> {
        val parents = edges.filter {
            it.kind == "parent" && it.to == id
        }.map { it.from }.toSet()

        return buildSet<String> {
            add(id)
            addAll(parents)

            addAll(
                edges.filter {
                    it.kind == "parent" &&
                            it.from == id
                }.map { it.to }
            )

            addAll(
                edges.filter {
                    it.kind == "spouse" &&
                            (
                                    it.from == id ||
                                            it.to == id
                                    )
                }.map {
                    if (it.from == id) {
                        it.to
                    } else {
                        it.from
                    }
                }
            )

            addAll(
                edges.filter {
                    it.kind == "sibling" &&
                            (
                                    it.from == id ||
                                            it.to == id
                                    )
                }.map {
                    if (it.from == id) {
                        it.to
                    } else {
                        it.from
                    }
                }
            )

            addAll(
                edges.filter {
                    it.kind == "parent" &&
                            it.from in parents
                }.map { it.to }
            )

            addAll(
                edges.filter {
                    it.kind == "parent" &&
                            it.to in parents
                }.map { it.from }
            )
        }
    }
}

internal fun buildFamilyChartLayout(
    graph: FamilyGraph
): FamilyChartLayout {
    val ids = graph.people.keys.toList()

    if (ids.isEmpty()) {
        return FamilyChartLayout(
            emptyMap(),
            emptyList(),
            1100f,
            650f
        )
    }

    val known = ids.toSet()
    val edges =
        linkedMapOf<String, FamilyChartEdge>()

    fun put(
        from: String,
        to: String,
        type: String
    ) {
        if (
            from == to ||
            from !in known ||
            to !in known
        ) return

        val pair = if (type == "parent") {
            listOf(from, to)
        } else {
            listOf(from, to).sorted()
        }

        val edge = FamilyChartEdge(
            pair[0],
            pair[1],
            type
        )

        edges.putIfAbsent(
            edge.key,
            edge
        )
    }

    for (person in graph.people.values) {
        // Household association inherited from a spouse is not documented
        // parentage. Keep it in graph context, but never draw it as an edge.
        person.parents.filterNot { it in person.derivedParents }.forEach {
            put(it, person.id, "parent")
        }

        person.children.filterNot { it in person.derivedChildren }.forEach {
            put(person.id, it, "parent")
        }

        person.spouses.forEach {
            put(person.id, it, "spouse")
        }

        person.siblings.forEach {
            put(person.id, it, "sibling")
        }
    }

    val allEdges = edges.values.toList()

    // Only explicitly connected spouses share a positioning group.
    // Collapsing sibling links into this group can combine entire branches,
    // which separates children from their own parental couple.
    val root = ids.associateWith {
        it
    }.toMutableMap()

    fun find(value: String): String {
        var id = value

        while (root[id] != id) {
            id = root[id]!!
        }

        return id
    }

    for (
    edge in allEdges.filter {
        it.kind == "spouse"
    }
    ) {
        val a = find(edge.from)
        val b = find(edge.to)

        if (a != b) {
            root[b] = a
        }
    }

    // When a child directly names both parents, keep those portraits next
    // to one another for drawing a pink PARENT-PAIR visual connector. This
    // never adds a spouse edge or changes the actual marital relationships.
    // A parent involved in multiple different co-parent pairs stays independent
    // to avoid collapsing blended families into one enormous layout group.
    val parentsByChild = allEdges.filter { it.kind == "parent" }
        .groupBy({ it.to }, { it.from })
    val pairs = parentsByChild.values.map { it.distinct().sorted() }
        .filter { it.size == 2 }.distinct()
    val pairCount = pairs.flatten().groupingBy { it }.eachCount()
    val actualSpouses = allEdges.filter { it.kind == "spouse" }
        .flatMap { listOf(it.from to it.to, it.to to it.from) }
        .groupBy({ it.first }, { it.second })
    for (pair in pairs) {
        val a = pair[0]
        val b = pair[1]
        if (pairCount[a] != 1 || pairCount[b] != 1) continue
        if (actualSpouses[a].orEmpty().any { it != b } ||
            actualSpouses[b].orEmpty().any { it != a }) continue
        val ga = find(a)
        val gb = find(b)
        if (ga != gb) root[gb] = ga
    }

    val groups =
        linkedMapOf<String, MutableList<String>>()

    for (id in ids) {
        groups.getOrPut(find(id)) {
            mutableListOf()
        }.add(id)
    }

    val children = groups.keys.associateWith {
        linkedSetOf<String>()
    }.toMutableMap()

    val parents = groups.keys.associateWith {
        linkedSetOf<String>()
    }.toMutableMap()

    val levels = groups.keys.associateWith {
        0
    }.toMutableMap()

    for (
    edge in allEdges.filter {
        it.kind == "parent"
    }
    ) {
        val a = find(edge.from)
        val b = find(edge.to)

        if (a != b) {
            children[a]!!.add(b)
            parents[b]!!.add(a)
        }
    }

    // Parent -> child determines generations.
    val indegrees = groups.keys.associateWith {
        parents[it]!!.size
    }.toMutableMap()

    val queue = groups.keys.filter {
        indegrees[it] == 0
    }.toMutableList()

    var i = 0

    while (i < queue.size) {
        val group = queue[i++]

        for (child in children[group].orEmpty()) {
            levels[child] = max(
                levels[child]!!,
                levels[group]!! + 1
            )

            indegrees[child] =
                indegrees[child]!! - 1

            if (indegrees[child] == 0) {
                queue.add(child)
            }
        }
    }

    repeat(groups.size) {
        var changed = false

        for (
        siblings in children.values.filter {
            it.isNotEmpty()
        }
        ) {
            val largest = siblings.maxOf {
                levels[it]!!
            }

            for (child in siblings) {
                if (
                    levels[child]!! <
                    largest
                ) {
                    levels[child] = largest
                    changed = true
                }
            }
        }

        if (!changed) return@repeat
    }

    // Keep a spouse immediately beside
    // their partner within each generation.
    for ((group, members) in groups) {
        val arranged = mutableListOf<String>()

        for (id in members) {
            if (id !in arranged) {
                arranged.add(id)
            }

            for (
            spouse in
            graph.people[id]?.spouses.orEmpty()
            ) {
                if (
                    spouse in members &&
                    spouse !in arranged
                ) {
                    arranged.add(spouse)
                }
            }
        }

        groups[group] = arranged
    }

    val rows =
        linkedMapOf<Int, MutableList<String>>()

    for (group in groups.keys) {
        rows.getOrPut(levels[group]!!) {
            mutableListOf()
        }.add(group)
    }

    val order = ids.withIndex().associate {
        it.value to it.index
    }

    val centers = mutableMapOf<String, Float>()
    val generations = rows.keys.sorted()

    for (generation in generations) {
        fun rank(group: String): Float {
            val pp = parents[group]
                .orEmpty()
                .mapNotNull {
                    centers[it]
                }

            return if (pp.isEmpty()) {
                100000f +
                        groups[group]!!.minOf {
                            order[it] ?: 0
                        }
            } else {
                pp.average().toFloat()
            }
        }

        rows[generation]!!.sortWith(
            compareBy { rank(it) }
        )

        var x = 0f

        for (group in rows[generation]!!) {
            centers[group] =
                x +
                        groups[group]!!.size *
                        195f / 2f

            x += groups[group]!!.size *
                    195f + 70f
        }
    }

    fun rowWidth(
        row: List<String>
    ): Float =
        row.sumOf {
            groups[it]!!.size * 195.0
        }.toFloat() +
                max(0, row.size - 1) * 70f

    val width = max(
        1100f,
        rows.values.maxOf {
            rowWidth(it)
        } + 200f
    )

    val positions =
        linkedMapOf<String, FamilyChartPoint>()

    for (generation in generations) {
        var x = (
                width -
                        rowWidth(rows[generation]!!)
                ) / 2f

        for (group in rows[generation]!!) {
            for (id in groups[group]!!) {
                positions[id] = FamilyChartPoint(
                    max(12f, x),
                    max(
                        12f,
                        65f +
                                generation * 235f
                    )
                )

                x += 195f
            }

            x += 70f
        }
    }

    return FamilyChartLayout(
        positions,
        allEdges,

        max(
            width,
            positions.values.maxOf {
                it.x + 170f
            }
        ),

        max(
            650f,
            positions.values.maxOf {
                it.y + 180f
            }
        )
    )
}
