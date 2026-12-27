package com.kutchmuslim.enterprise.features.family

import android.graphics.Paint as AndroidPaint
import android.graphics.Typeface
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kutchmuslim.enterprise.features.shared.MemberScreen
import com.kutchmuslim.enterprise.features.shared.bilingual
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt
import kotlin.math.hypot

private val spousePink = Color(0xFFEF91B8)
private val siblingBlack = Color(0xFF343A46)

private class TreePalette(val dark: Boolean) {
    val pink = if (dark) Color(0xFFF4A0CB) else spousePink
    val black = if (dark) Color(0xFFB0B8CC) else siblingBlack
    val text = if (dark) Color(0xFFE2E6F0) else Color(0xFF202638)
    val muted = if (dark) Color(0xFF8A94A8) else Color(0xFF737E90)
    val canvas = if (dark) Color(0xFF0C0E13) else Color(0xFFFFFDFA)
    val dots = if (dark) Color(0xFF2A3040) else Color(0xFFD9DCE5)
    val ring = if (dark) Color(0xFF4A5570) else Color(0xFFAAB3C2)

    fun avatar(female: Boolean): Color = if (female) {
        if (dark) Color(0xFF3A2432) else Color(0xFFFFE3EE)
    } else {
        if (dark) Color(0xFF2A3350) else Color(0xFFE5EAFA)
    }

    fun initial(female: Boolean): Color = if (female) {
        if (dark) Color(0xFFF4A0C8) else Color(0xFFC54580)
    } else {
        if (dark) Color(0xFF9AACE8) else Color(0xFF3E57AA)
    }
}

private fun relationLabel(key: String, gu: Boolean): String {
    if (!gu) return key

    return mapOf(
        "Self" to "પોતે",
        "Parents" to "માતા-પિતા",
        "Spouses" to "જીવનસાથી",
        "Children" to "સંતાનો",
        "Siblings" to "ભાઈ-બહેન",
        "Grandparents" to "દાદા-દાદી / નાના-નાની",
        "Grandchildren" to "પૌત્ર-પૌત્રી",
        "Great-grandparents" to "પ્રપિતામહ / પ્રમાતામહ",
        "Great-grandchildren" to "પ્રપૌત્ર / પ્રપૌત્રી",
        "Extended relatives" to "વિસ્તૃત પરિવાર",
        "Parents-in-law" to "સાસુ-સસરા",
        "Children-in-law" to "જમાઈ / પુત્રવધૂ",
        "Siblings-in-law" to "સાસરીના ભાઈ-બહેન",
        "Uncles / Aunts" to "કાકા / મામા / ફોઈ / માસી",
        "Nephews / Nieces" to "ભત્રીજા / ભાણેજ",
        "Cousins" to "પિતરાઈ / મોસાળના ભાઈ-બહેન"
    )[key] ?: key
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun FamilyTreeUi(
    gu: Boolean,
    root: String,
    selfId: String,
    search: String,
    graph: FamilyGraph?,
    busy: Boolean,
    error: String?,
    notice: String?,
    onSearchChange: (String) -> Unit,
    onSearch: () -> Unit,
    onMyFamily: () -> Unit,
    onRefresh: () -> Unit,
    onSelectRelative: (String) -> Unit,
    onBack: () -> Unit,
    onHome: () -> Unit
) {
    var menuOpen by remember { mutableStateOf(false) }
    var searchOpen by remember { mutableStateOf(false) }
    var profileOpen by remember { mutableStateOf(false) }

    var selected by remember(root) {
        mutableStateOf<String?>(root.ifBlank { null })
    }

    var zoomIn by remember { mutableIntStateOf(0) }
    var zoomOut by remember { mutableIntStateOf(0) }
    var fit by remember { mutableIntStateOf(0) }

    val ready = graph != null &&
            graph.people.isNotEmpty() &&
            !busy

    MemberScreen(
        titleEn = "Family Tree",
        titleGu = "પરિવાર વૃક્ષ",
        onBack = onBack,
        onHome = onHome,
        actions = {
            Box {
                IconButton(onClick = { menuOpen = true }) {
                    Icon(
                        Icons.Default.Menu,
                        contentDescription = "Family Tree menu",
                        tint = Color.White
                    )
                }

                DropdownMenu(
                    expanded = menuOpen,
                    onDismissRequest = { menuOpen = false }
                ) {
                    DropdownMenuItem(
                        text = {
                            Text(bilingual(gu, "Search", "શોધો"))
                        },
                        enabled = ready,
                        onClick = {
                            menuOpen = false
                            searchOpen = true
                        }
                    )

                    DropdownMenuItem(
                        text = {
                            Text(bilingual(gu, "My Family", "મારો પરિવાર"))
                        },
                        enabled = ready && selfId.isNotBlank(),
                        onClick = {
                            menuOpen = false
                            onMyFamily()
                        }
                    )

                    DropdownMenuItem(
                        text = {
                            Text(bilingual(gu, "Fit to Screen", "સ્ક્રીનમાં સમાવો"))
                        },
                        enabled = ready,
                        onClick = {
                            menuOpen = false
                            fit++
                        }
                    )

                    DropdownMenuItem(
                        text = {
                            Text(bilingual(gu, "Refresh", "રિફ્રેશ"))
                        },
                        onClick = {
                            menuOpen = false
                            onRefresh()
                        }
                    )

                    DropdownMenuItem(
                        text = {
                            Text(bilingual(gu, "Add Member", "સભ્ય ઉમેરો"))
                        },
                        enabled = false,
                        onClick = {}
                    )

                    DropdownMenuItem(
                        text = {
                            Text(bilingual(gu, "Connect Members", "સભ્યોને જોડો"))
                        },
                        enabled = false,
                        onClick = {}
                    )

                    DropdownMenuItem(
                        text = {
                            Text(bilingual(gu, "Share / Download", "શેર / ડાઉનલોડ"))
                        },
                        enabled = false,
                        onClick = {}
                    )
                }
            }
        }
    ) {
        Column(
            Modifier.fillMaxSize()
                .background(Color(0xFFF2F6FF))
        ) {
            Box(
                Modifier.weight(1f)
                    .fillMaxWidth()
                    .padding(12.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .border(
                        1.dp,
                        Color(0xFFE2E5ED),
                        RoundedCornerShape(14.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                when {
                    busy -> CircularProgressIndicator()

                    !ready -> {
                        Column(
                            Modifier.padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                error ?: bilingual(
                                    gu,
                                    "No family data available",
                                    "પરિવારની માહિતી ઉપલબ્ધ નથી"
                                ),
                                color = Color(0xFF7D1626),
                                textAlign = TextAlign.Center
                            )

                            Spacer(Modifier.height(12.dp))

                            OutlinedButton(onClick = onRefresh) {
                                Text(bilingual(gu, "Retry", "ફરી પ્રયાસ કરો"))
                            }
                        }
                    }

                    else -> {
                        val loadedGraph = graph!!

                        AnimatedFamilyCanvas(
                            graph = loadedGraph,
                            root = root,
                            gu = gu,
                            selected = selected,
                            onSelect = { selected = it },
                            zoomInEvent = zoomIn,
                            zoomOutEvent = zoomOut,
                            fitEvent = fit
                        )

                        if (!notice.isNullOrBlank()) {
                            Surface(
                                Modifier.align(Alignment.TopCenter)
                                    .padding(8.dp),
                                color = Color.White,
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    notice,
                                    Modifier.padding(8.dp),
                                    fontSize = 11.sp
                                )
                            }
                        }
                    }
                }
            }

            Row(
                Modifier.fillMaxWidth()
                    .height(70.dp)
                    .background(Color.White),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TreeFooter(
                    "+",
                    bilingual(gu, "Zoom In", "ઝૂમ ઇન"),
                    ready,
                    Modifier.weight(1f)
                ) { zoomIn++ }

                TreeFooter(
                    "−",
                    bilingual(gu, "Zoom Out", "ઝૂમ આઉટ"),
                    ready,
                    Modifier.weight(1f)
                ) { zoomOut++ }

                TreeFooter(
                    "◯",
                    bilingual(gu, "Profile", "પ્રોફાઇલ"),
                    ready && selected != null,
                    Modifier.weight(1f)
                ) { profileOpen = true }

                TreeFooter(
                    "⊞",
                    bilingual(gu, "Auto Arrange", "ઓટો ગોઠવો"),
                    ready,
                    Modifier.weight(1f)
                ) { fit++ }
            }
        }
    }

    if (searchOpen && graph != null) {
        var query by remember { mutableStateOf(search) }

        val matches = graph.people.values.filter {
            query.isBlank() ||
                    it.id.contains(query.trim()) ||
                    it.displayName(gu).contains(
                        query.trim(),
                        ignoreCase = true
                    )
        }.take(30)

        AlertDialog(
            onDismissRequest = { searchOpen = false },
            title = {
                Text(bilingual(gu, "Find Family Member", "પરિવારના સભ્યને શોધો"))
            },
            text = {
                Column {
                    OutlinedTextField(
                        value = query,
                        onValueChange = {
                            query = it.take(80)
                            onSearchChange(query)
                        },
                        label = {
                            Text(bilingual(gu, "Name or Member ID", "નામ અથવા સભ્ય ID"))
                        },
                        singleLine = true
                    )

                    Column(
                        Modifier.heightIn(max = 260.dp)
                            .verticalScroll(rememberScrollState())
                    ) {
                        matches.forEach { person ->
                            Text(
                                person.displayName(gu),
                                Modifier.fillMaxWidth()
                                    .clickable {
                                        selected = person.id
                                        searchOpen = false

                                        if (person.registered) {
                                            onSelectRelative(person.id)
                                        }
                                    }
                                    .padding(12.dp)
                            )

                            HorizontalDivider()
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { searchOpen = false }) {
                    Text(bilingual(gu, "Close", "બંધ કરો"))
                }
            }
        )
    }

    val person = selected?.let { graph?.people?.get(it) }

    if (profileOpen && person != null && graph != null) {
        ModalBottomSheet(onDismissRequest = { profileOpen = false }) {
            Column(
                Modifier.fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp)
            ) {
                Text(
                    person.displayName(gu),
                    fontSize = 23.sp,
                    fontWeight = FontWeight.Bold
                )

                Spacer(Modifier.height(8.dp))

                Text(
                    bilingual(
                        gu,
                        if (person.referenceOnly) "Name-only family reference (identity not linked)"
                        else if (person.registered) "Shared member" else "Unregistered relative with Member ID",
                        if (person.referenceOnly) "માત્ર નામથી ઓળખાતો સંબંધ (સભ્ય ID જોડાયેલ નથી)"
                        else if (person.registered) "નોંધાયેલ સભ્ય" else "સભ્ય ID ધરાવતા નોંધાયા વગરના સંબંધી"
                    )
                )

                Spacer(Modifier.height(6.dp))
                if (!person.referenceOnly) {
                    Text(
                        bilingual(gu, "Member ID: ", "સભ્ય ID: ") + person.id,
                        fontSize = 12.sp,
                        color = Color(0xFF657184)
                    )
                }

                val focused = graph.people[root]
                val derivedFamilyLink = focused?.derivedChildren?.contains(person.id) == true ||
                    focused?.derivedParents?.contains(person.id) == true ||
                    person.derivedChildren.contains(root) || person.derivedParents.contains(root)
                if (derivedFamilyLink) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        bilingual(
                            gu,
                            "Family connection inferred from the spouse's Member ID; parenthood not independently confirmed.",
                            "જીવનસાથીના સભ્ય ID પરથી પારિવારિક જોડાણ સૂચવાયું છે; માતા-પિતાનો સંબંધ અલગથી પુષ્ટિ થયો નથી."
                        ),
                        fontSize = 12.sp,
                        color = Color(0xFF9B6515)
                    )
                }

                Spacer(Modifier.height(12.dp))

                val relation = graph.relatives(root)
                    .entries.firstOrNull { (_, members) ->
                        members.any { it.id == person.id }
                    }?.key ?: "Relative"

                Text(
                    relationLabel(relation, gu),
                    fontWeight = FontWeight.SemiBold
                )

                Spacer(Modifier.height(16.dp))

                Button(
                    onClick = {
                        profileOpen = false
                        onSelectRelative(person.id)
                    },
                    enabled = person.registered,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(bilingual(gu, "Explore Family", "પરિવાર જુઓ"))
                }

                Spacer(Modifier.height(20.dp))
            }
        }
    }
}

@Composable
private fun TreeFooter(
    symbol: String,
    title: String,
    enabled: Boolean,
    modifier: Modifier,
    onClick: () -> Unit
) {
    Column(
        modifier.fillMaxHeight()
            .clickable(enabled = enabled, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            symbol,
            fontSize = 25.sp,
            color = if (enabled) siblingBlack else Color.Gray
        )

        Text(
            title,
            fontSize = 10.sp,
            color = if (enabled) siblingBlack else Color.Gray,
            maxLines = 1
        )
    }
}

/**
 * Same flow timing as the original Flutter painter:
 * 1200 ms / 60 logical units / 8-unit glowing marker.
 */
private fun DrawScope.drawRunningFlow(
    input: List<Offset>,
    phase: Float,
    upward: Boolean
) {
    if (input.size < 2) return

    val points = if (upward) input.reversed() else input
    val lengths = points.zipWithNext { a, b ->
        val dx = b.x - a.x
        val dy = b.y - a.y
        sqrt(dx * dx + dy * dy)
    }

    val total = lengths.sum()
    if (total <= 0f) return

    fun pointAt(distance: Float): Offset {
        var remaining = distance.coerceIn(0f, total)

        for (i in lengths.indices) {
            val length = lengths[i]

            if (remaining <= length || i == lengths.lastIndex) {
                val t = if (length <= 0f) {
                    0f
                } else {
                    (remaining / length).coerceIn(0f, 1f)
                }

                val a = points[i]
                val b = points[i + 1]

                return Offset(
                    a.x + (b.x - a.x) * t,
                    a.y + (b.y - a.y) * t
                )
            }

            remaining -= length
        }

        return points.last()
    }

    val spacing = 60.dp.toPx()
    val dash = 8.dp.toPx()

    var start = -spacing + phase * spacing

    while (start < total) {
        val from = max(0f, start)
        val to = min(total, start + dash)

        if (to > from) {
            val a = pointAt(from)
            val b = pointAt(to)

            // Flutter-style pink halo and bright white flow.
            drawLine(
                Color(0x55FF8FCF),
                a,
                b,
                strokeWidth = 12.dp.toPx()
            )

            drawLine(
                Color(0xAAFF8FCF),
                a,
                b,
                strokeWidth = 7.dp.toPx()
            )

            drawLine(
                Color.White,
                a,
                b,
                strokeWidth = 2.8.dp.toPx()
            )

            // Small moving arrowhead indicates direction.
            val dx = b.x - a.x
            val dy = b.y - a.y
            val magnitude = sqrt(dx * dx + dy * dy)

            if (magnitude > 1f) {
                val ux = dx / magnitude
                val uy = dy / magnitude
                val px = -uy
                val py = ux

                val back = Offset(
                    b.x - ux * 5.dp.toPx(),
                    b.y - uy * 5.dp.toPx()
                )

                val width = 3.dp.toPx()

                val head = Path().apply {
                    moveTo(b.x, b.y)
                    lineTo(
                        back.x + px * width,
                        back.y + py * width
                    )
                    lineTo(
                        back.x - px * width,
                        back.y - py * width
                    )
                    close()
                }

                drawPath(
                    head,
                    Color.White
                )
            }
        }

        start += spacing
    }
}

private fun DrawScope.drawConnection(
    points: List<Offset>,
    color: Color,
    highlighted: Boolean,
    faded: Boolean,
    phase: Float,
    upward: Boolean = false,
    animate: Boolean = true,
    width: Float = 4f
) {
    if (points.size < 2) return

    val path = Path().apply {
        moveTo(points.first().x, points.first().y)

        points.drop(1).forEach {
            lineTo(it.x, it.y)
        }
    }

    val lineWidth = if (highlighted) 6f else width

    if (highlighted) {
        drawPath(
            path,
            spousePink.copy(
                alpha = if (faded) .13f else .45f
            ),
            style = Stroke(width = 10.dp.toPx())
        )
    }

    drawPath(
        path,
        color.copy(alpha = if (faded) .13f else 1f),
        style = Stroke(width = lineWidth.dp.toPx())
    )

    if (animate && highlighted && !faded) {
        drawRunningFlow(
            points,
            phase,
            upward
        )
    }
}

@Composable
private fun AnimatedFamilyCanvas(
    graph: FamilyGraph,
    root: String,
    gu: Boolean,
    selected: String?,
    onSelect: (String?) -> Unit,
    zoomInEvent: Int,
    zoomOutEvent: Int,
    fitEvent: Int
) {
    val palette = TreePalette(false)

    val layout = remember(graph) {
        buildFamilyChartLayout(graph)
    }

    val density = LocalDensity.current.density

    val transition = rememberInfiniteTransition(
        label = "Family tree flow"
    )

    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = 1200,
                easing = LinearEasing
            ),
            repeatMode = RepeatMode.Restart
        ),
        label = "Running relationship arrows"
    )

    var viewport by remember {
        mutableStateOf(IntSize.Zero)
    }

    var zoom by remember(graph) {
        mutableFloatStateOf(1f)
    }

    var pan by remember(graph) {
        mutableStateOf(Offset.Zero)
    }

    fun fitToViewport() {
        if (
            viewport.width == 0 ||
            viewport.height == 0 ||
            layout.positions.isEmpty()
        ) return

        // Flutter initially frames the selected member's immediate family,
        // not the bounding rectangle of every distant relative.
        val framed = selected?.let { id ->
            layout.focus(id).mapNotNull { layout.positions[it] }
        }.orEmpty().ifEmpty { layout.positions.values.toList() }
        val xs = framed.map { it.x }
        val ys = framed.map { it.y }

        val left = (xs.minOrNull()!! - 12f) * density
        val right = (xs.maxOrNull()!! + 156f) * density
        val top = (ys.minOrNull()!! - 12f) * density
        val bottom = (ys.maxOrNull()!! + 150f) * density

        val width = max(1f, right - left)
        val height = max(1f, bottom - top)

        zoom = min(
            1f,
            min(
                viewport.width * .95f / width,
                viewport.height * .95f / height
            )
        ).coerceIn(.08f, 4f)

        pan = Offset(
            (viewport.width - width * zoom) / 2f - left * zoom,
            (viewport.height - height * zoom) / 2f - top * zoom
        )
    }

    fun changeZoom(factor: Float) {
        if (viewport.width == 0 || viewport.height == 0) return

        val previous = zoom
        val next = (previous * factor).coerceIn(.08f, 4f)

        val center = Offset(
            viewport.width / 2f,
            viewport.height / 2f
        )

        pan = center + (pan - center) * (next / previous)
        zoom = next
    }

    LaunchedEffect(layout, root, viewport) {
        fitToViewport()
    }

    LaunchedEffect(zoomInEvent) {
        if (zoomInEvent > 0) changeZoom(1.25f)
    }

    LaunchedEffect(zoomOutEvent) {
        if (zoomOutEvent > 0) changeZoom(.8f)
    }

    // Positions are independently editable. Initial layout is not mutated.
    val nodePositions = remember(graph) {
        mutableStateMapOf<String, Offset>().apply {
            layout.positions.forEach { (id, p) -> put(id, Offset(p.x, p.y)) }
        }
    }
    // Connector geometry is recalculated only when nodes actually move, not
    // on every animation-frame redraw.
    val branchRoutes by remember(layout, nodePositions) {
        derivedStateOf {
            buildFamilyBranchRoutes(
                layout.edges,
                nodePositions.mapValues { (_, point) ->
                    FamilyChartPoint(point.x, point.y)
                }
            )
        }
    }
    var activeDrag by remember { mutableStateOf<String?>(null) }

    fun hitNode(screen: Offset): String? {
        val local = (screen - pan) / zoom
        return nodePositions.entries.lastOrNull { (_, p) ->
            hypot(
                local.x - (p.x + 72f) * density,
                local.y - (p.y + 44f) * density
            ) <= 48f * density
        }?.key
    }

    LaunchedEffect(fitEvent) {
        if (fitEvent > 0) {
            nodePositions.clear()
            layout.positions.forEach { (id, p) ->
                nodePositions[id] = Offset(p.x, p.y)
            }
            fitToViewport()
        }
    }

    // Flutter focus + the requested complete vertical lineage:
    // parents/ancestors upward, children/descendants downward,
    // own spouse and siblings. Other members stay visible at 8% opacity.
    val focus = remember(selected, layout) {
        if (selected == null) null else buildSet<String> {
            val parentLinks = layout.edges.filter { it.kind == "parent" }
            val parentMap = parentLinks.groupBy({ it.to }, { it.from })
            val childMap = parentLinks.groupBy({ it.from }, { it.to })
            val up = linkedSetOf<String>()
            val down = linkedSetOf<String>()

            fun collect(
                from: String,
                lookup: Map<String, List<String>>,
                into: MutableSet<String>
            ) {
                val pending = ArrayDeque<String>()
                pending.add(from)
                val visited = mutableSetOf<String>()
                while (pending.isNotEmpty() && visited.size < 500) {
                    val current = pending.removeLast()
                    if (!visited.add(current)) continue
                    for (relative in lookup[current].orEmpty()) {
                        if (into.add(relative)) pending.add(relative)
                    }
                }
            }

            collect(selected, parentMap, up)
            collect(selected, childMap, down)
            add(selected)
            addAll(up)
            addAll(down)

            // A parent shared with the selected member means a sibling.
            val directParents = parentMap[selected].orEmpty().toSet()
            directParents.forEach { parent ->
                addAll(childMap[parent].orEmpty())
            }
            // Include explicitly linked siblings even without stored parents.
            layout.edges.filter {
                it.kind == "sibling" &&
                        (it.from == selected || it.to == selected)
            }.forEach { edge ->
                add(if (edge.from == selected) edge.to else edge.from)
            }

            // Include the other parent of each lineage child, even where
            // older records have no independent spouse link.
            val lineage = (up + down + selected).toSet()
            for (child in lineage) addAll(parentMap[child].orEmpty())

            // Include spouses of selected ancestors and descendants.
            layout.edges.filter {
                it.kind == "spouse" &&
                        (it.from in lineage || it.to in lineage)
            }.forEach { edge ->
                add(edge.from)
                add(edge.to)
            }
        }
    }

    // Gesture handling is a long-lived pointer coroutine. Read fresh values
    // without cancelling an active drag when selection changes.
    val latestSelected by rememberUpdatedState(selected)
    val latestOnSelect by rememberUpdatedState(onSelect)

    fun visible(id: String): Boolean =
        focus == null || id in focus

    val ancestors = remember(selected, layout) {
        val found = mutableSetOf<String>()
        val pending = mutableListOf<String>()

        if (selected != null) pending.add(selected)

        while (pending.isNotEmpty() && found.size < 80) {
            val current = pending.removeAt(pending.lastIndex)

            layout.edges.filter {
                it.kind == "parent" && it.to == current
            }.forEach { edge ->
                if (found.add(edge.from)) {
                    pending.add(edge.from)
                }
            }
        }

        found
    }

    Canvas(
        Modifier.fillMaxSize()
            .onSizeChanged { viewport = it }
            .pointerInput(graph) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val grabbed = hitNode(down.position)
                    activeDrag = grabbed
                    var moved = false
                    var cumulative = 0f
                    var multiTouch = false
                    while (true) {
                        val event = awaitPointerEvent()
                        val pressed = event.changes.filter { it.pressed }
                        if (pressed.isEmpty()) break

                        if (pressed.size >= 2) {
                            multiTouch = true
                            val previous = zoom
                            val next = (previous * event.calculateZoom())
                                .coerceIn(.08f, 4f)
                            val centroid = pressed.map { it.position }
                                .reduce { a, b -> a + b } / pressed.size.toFloat()
                            val movement = event.calculatePan()
                            pan = centroid + movement +
                                    (pan - centroid) * (next / previous)
                            zoom = next
                            event.changes.forEach { it.consume() }
                        } else if (!multiTouch) {
                            val change = pressed.first()
                            val delta = change.position - change.previousPosition
                            if (delta.getDistance() > 0f) {
                                cumulative += delta.getDistance()
                                if (cumulative >= 6f * density) moved = true
                                if (moved) {
                                    if (grabbed != null) {
                                        val previous = nodePositions[grabbed]
                                        if (previous != null) {
                                            nodePositions[grabbed] = previous +
                                                    delta / (zoom * density)
                                        }
                                    } else {
                                        pan += delta
                                    }
                                    change.consume()
                                }
                            }
                        }
                    }
                    if (!moved && !multiTouch) latestOnSelect(if (latestSelected == grabbed) null else grabbed)
                    else if (grabbed != null && !multiTouch) latestOnSelect(grabbed)
                    activeDrag = null
                }
            }
    ) {
        drawRect(palette.canvas)

        val dotStep = 23.dp.toPx()
        var x = dotStep / 2f

        while (x < size.width) {
            var y = dotStep / 2f

            while (y < size.height) {
                drawCircle(
                    palette.dots,
                    radius = .8.dp.toPx(),
                    center = Offset(x, y)
                )

                y += dotStep
            }

            x += dotStep
        }

        withTransform({
            translate(pan.x, pan.y)
            scale(zoom, zoom, pivot = Offset.Zero)
        }) {
            fun center(id: String): Offset? =
                nodePositions[id]?.let {
                    Offset(
                        (it.x + 72f) * density,
                        (it.y + 44f) * density
                    )
                }

            // The sibling-link route uses the same portrait-top anchor as
            // the original Family Tree renderer. Keep it in canvas pixels.
            fun top(id: String): Offset? =
                nodePositions[id]?.let {
                    Offset(
                        (it.x + 72f) * density,
                        (it.y - 2f) * density
                    )
                }

            val parentEdges = layout.edges.filter { it.kind == "parent" }

            // Only an explicitly recorded spouse link gets the pink marriage
            // connector. Sharing a child is NOT evidence of marriage: it may
            // represent separated parents or a blended family.
            val couples = linkedMapOf<String, Pair<String, String>>()
            layout.edges.filter { it.kind == "spouse" }.forEach { edge ->
                if (edge.from != edge.to) {
                    val pair = listOf(edge.from, edge.to).sorted()
                    couples[pair.joinToString("|")] = pair[0] to pair[1]
                }
            }

            // A child naming TWO direct parents also needs a pink parent-pair
            // connector, whether or not the parents are linked as spouses.
            // This is visual only; no marital relationship is inferred.
            for (route in branchRoutes.filter { it.fromCouple }) {
                if (route.parentIds.size != 2) continue
                val pair = route.parentIds.sorted()
                couples.putIfAbsent(pair.joinToString("|"), pair[0] to pair[1])
            }

            // 1. PINK SPOUSE OR TWO-PARENT VISUAL CONNECTIONS
            // Flow from the midpoint outward to both portraits.
            for ((_, couple) in couples) {
                if (!visible(couple.first) || !visible(couple.second)) continue

                val a = center(couple.first) ?: continue
                val b = center(couple.second) ?: continue

                val highlighted = selected != null &&
                        couple.first in focus.orEmpty() &&
                        couple.second in focus.orEmpty()

                val faded = selected != null && !highlighted
                val midX = (a.x + b.x) / 2f

                if (abs(a.y - b.y) < 20.dp.toPx()) {
                    val left = if (a.x < b.x) a else b
                    val right = if (a.x < b.x) b else a
                    val offset = 44.dp.toPx()

                    val start = Offset(left.x + offset, left.y)
                    val end = Offset(right.x - offset, right.y)

                    drawConnection(
                        listOf(start, end),
                        palette.pink,
                        highlighted,
                        faded,
                        phase,
                        animate = false
                    )

                    if (highlighted && activeDrag == null) {
                        drawRunningFlow(
                            listOf(
                                Offset(midX, left.y),
                                start
                            ),
                            phase,
                            upward = false
                        )

                        drawRunningFlow(
                            listOf(
                                Offset(midX, left.y),
                                end
                            ),
                            phase,
                            upward = false
                        )
                    }
                } else {
                    val points = listOf(
                        a,
                        Offset(midX, a.y),
                        Offset(midX, b.y),
                        b
                    )

                    drawConnection(
                        points,
                        palette.pink,
                        highlighted,
                        faded,
                        phase,
                        animate = activeDrag == null
                    )
                }
            }

            // 2. PARENT-CHILD CONNECTIONS
            // Exactly TWO connector colors: pink for spouses or documented
            // two-parent visual pairs; charcoal for all parent-child stems,
            // shared sibling buses and single-parent paths. Preserve the
            // existing moving pink-and-white arrow effects and 1200-ms cycle.
            for (route in branchRoutes) {
                if (!route.parentIds.any(::visible) ||
                    !route.childIds.any(::visible)) continue

                val highlighted = selected != null &&
                    route.parentIds.any { it in focus.orEmpty() } &&
                    route.childIds.any { it in focus.orEmpty() }
                val faded = selected != null && !highlighted

                if (route.fromCouple) {
                    // Both parent IDs are independently recorded for the child.
                    // The stem starts at the midpoint of their pink pair line.
                    val parentCenters = route.parentIds.mapNotNull(::center)
                    if (parentCenters.size != 2) continue
                    val anchor = Offset(
                        (parentCenters[0].x + parentCenters[1].x) / 2f,
                        (parentCenters[0].y + parentCenters[1].y) / 2f
                    )
                    val paths = route.paths.map { path ->
                        path.map { Offset(it.x * density, it.y * density) }
                    }
                    // Route builder emits: optional vertical stem, optional
                    // horizontal sibling bus, and individual child drops.
                    val stem = paths.firstOrNull { part ->
                        part.size == 2 &&
                            abs(part[0].x - anchor.x) < .5f &&
                            abs(part[0].y - anchor.y) < .5f &&
                            abs(part[0].x - part[1].x) < .5f
                    }
                    val bus = paths.firstOrNull { part ->
                        part.size == 2 &&
                            abs(part[0].y - part[1].y) < .5f &&
                            abs(part[0].x - part[1].x) > .5f
                    }
                    if (stem != null) {
                        drawConnection(
                            stem, palette.black, highlighted, faded, phase,
                            upward = true, animate = false
                        )
                        if (highlighted && activeDrag == null) {
                            drawRunningFlow(stem, phase, upward = true)
                        }
                    }
                    if (bus != null) {
                        drawConnection(
                            bus, palette.black, highlighted, faded, phase,
                            animate = false
                        )
                        if (highlighted && activeDrag == null) {
                            val left = min(bus[0].x, bus[1].x)
                            val right = max(bus[0].x, bus[1].x)
                            val y = bus.first().y
                            if (anchor.x - left > 1f) {
                                drawRunningFlow(
                                    listOf(Offset(left, y), Offset(anchor.x, y)),
                                    phase, upward = false
                                )
                            }
                            if (right - anchor.x > 1f) {
                                drawRunningFlow(
                                    listOf(Offset(right, y), Offset(anchor.x, y)),
                                    phase, upward = false
                                )
                            }
                        }
                    }
                    // Child drops are charcoal, with original upward flow.
                    paths.forEach { part ->
                        if (part !== stem && part !== bus) {
                            drawConnection(
                                part, palette.black, highlighted, faded, phase,
                                upward = true, animate = activeDrag == null
                            )
                        }
                    }
                } else {
                    // A single verified parent connects to the child in black.
                    // Never assume the spouse of one parent is also a parent.
                    for (edge in parentEdges) {
                        if (edge.from !in route.parentIds ||
                            edge.to !in route.childIds) continue
                        val a = nodePositions[edge.from]?.let {
                            Offset((it.x + 72f) * density,
                                (it.y + 90f) * density)
                        } ?: continue
                        val b = top(edge.to) ?: continue
                        val middle = (a.y + b.y) / 2f
                        drawConnection(
                            listOf(
                                a,
                                Offset(a.x, middle),
                                Offset(b.x, middle),
                                b
                            ),
                            palette.black, highlighted, faded, phase,
                            upward = true, animate = activeDrag == null
                        )
                    }
                }
            }

            // 3. BLACK SIBLING CONNECTIONS
            for (edge in layout.edges.filter { it.kind == "sibling" }) {
                if (!visible(edge.from) || !visible(edge.to)) continue

                val parentsA = parentEdges
                    .filter { it.to == edge.from }
                    .map { it.from }.toSet()

                val parentsB = parentEdges
                    .filter { it.to == edge.to }
                    .map { it.from }.toSet()

                // Shared-parent siblings already use
                // the common family connector.
                if (parentsA.intersect(parentsB).isNotEmpty()) continue

                val a = top(edge.from) ?: continue
                val b = top(edge.to) ?: continue

                val overY = min(a.y, b.y) - 22.dp.toPx()

                val highlighted = selected != null &&
                        edge.from in focus.orEmpty() &&
                        edge.to in focus.orEmpty()

                val faded = selected != null && !highlighted

                drawConnection(
                    listOf(
                        a,
                        Offset(a.x, overY),
                        Offset(b.x, overY),
                        b
                    ),
                    palette.black,
                    highlighted,
                    faded,
                    phase,
                    width = 2.8f
                )
            }

            // 4. MEMBER PORTRAITS
            // Always draw above the connection lines.
            val namePaint = AndroidPaint(
                AndroidPaint.ANTI_ALIAS_FLAG
            ).apply {
                textAlign = AndroidPaint.Align.CENTER
                textSize = 13.sp.toPx()
                typeface = Typeface.create(
                    "sans-serif",
                    Typeface.BOLD
                )
            }

            val initialPaint = AndroidPaint(
                AndroidPaint.ANTI_ALIAS_FLAG
            ).apply {
                textAlign = AndroidPaint.Align.CENTER
                textSize = 32.sp.toPx()
                typeface = Typeface.create(
                    "sans-serif",
                    Typeface.BOLD
                )
            }

            for ((id, point) in nodePositions) {
                val person = graph.people[id] ?: continue

                val female = person.gender.lowercase().let {
                    it.startsWith("f") || it.contains("સ્ત્રી")
                }

                val muted = focus != null && id !in focus
                val alpha = if (muted) .08f else 1f

                val center = Offset(
                    (point.x + 72f) * density,
                    (point.y + 44f) * density
                )

                val ring = when {
                    id == selected -> Color(0xFFE4AA20)
                    id in ancestors -> palette.black
                    focus != null && id in focus -> palette.pink
                    else -> palette.ring
                }

                drawCircle(
                    ring.copy(alpha = alpha),
                    radius = 46.dp.toPx(),
                    center = center
                )

                drawCircle(
                    Color.White.copy(alpha = alpha),
                    radius = 43.dp.toPx(),
                    center = center
                )

                drawCircle(
                    palette.avatar(female).copy(alpha = alpha),
                    radius = 41.dp.toPx(),
                    center = center
                )

                val name = person.displayName(gu)

                initialPaint.color =
                    palette.initial(female)
                        .copy(alpha = alpha)
                        .toArgb()

                drawContext.canvas.nativeCanvas.drawText(
                    name.take(1).uppercase().ifBlank { "?" },
                    center.x,
                    center.y + 11.dp.toPx(),
                    initialPaint
                )

                namePaint.color =
                    palette.text.copy(alpha = alpha).toArgb()

                // Reserve the previous relationship-tag space for names.
                // Keep a long surname visible on its own line instead of
                // truncating the combined name before the surname begins.
                val available = 145.dp.toPx()
                fun fitName(value: String): String {
                    var text = value
                    while (text.length > 1 &&
                        namePaint.measureText(text) > available) {
                        text = text.dropLast(1)
                    }
                    return if (text == value) text else
                        text.dropLast(1).ifBlank { text } + "…"
                }

                val words = name.trim().split(Regex("\\s+"))
                    .filter(String::isNotEmpty)
                val lines = if (namePaint.measureText(name) <= available ||
                    words.size < 2) {
                    listOf(fitName(name))
                } else {
                    // Wrap at a word boundary so both given name and
                    // surname remain readable whenever two lines can fit.
                    val split = (1 until words.size).minByOrNull { i ->
                        max(
                            namePaint.measureText(words.take(i).joinToString(" ")),
                            namePaint.measureText(words.drop(i).joinToString(" "))
                        )
                    } ?: words.lastIndex
                    listOf(
                        fitName(words.take(split).joinToString(" ")),
                        fitName(words.drop(split).joinToString(" "))
                    )
                }
                if (lines.size == 1) {
                    drawContext.canvas.nativeCanvas.drawText(
                        lines.single(), center.x, center.y + 66.dp.toPx(), namePaint
                    )
                } else {
                    drawContext.canvas.nativeCanvas.drawText(
                        lines[0], center.x, center.y + 60.dp.toPx(), namePaint
                    )
                    drawContext.canvas.nativeCanvas.drawText(
                        lines[1], center.x, center.y + 80.dp.toPx(), namePaint
                    )
                }
            }
        }
    }
}
