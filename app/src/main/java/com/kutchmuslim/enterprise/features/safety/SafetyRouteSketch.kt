package com.kutchmuslim.enterprise.features.safety

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import kotlin.math.cos

/** Offline schematic of owner-only recorded points. Not a basemap or road-matched route. */
@Composable
internal fun SafetyRouteSketch(history: List<SafetyLocationRepository.History>) {
    val points = history.asReversed().takeLast(120).map { it.point }
    if (points.size < 2) return
    val averageLatitude = points.map { it.latitude }.average()
    val lonScale = cos(Math.toRadians(averageLatitude)).coerceAtLeast(0.01)
    val projected = points.map { it.longitude * lonScale to it.latitude }
    val west = projected.minOf { it.first }
    val east = projected.maxOf { it.first }
    val south = projected.minOf { it.second }
    val north = projected.maxOf { it.second }
    val stroke = MaterialTheme.colorScheme.primary
    val marker = MaterialTheme.colorScheme.tertiary
    Canvas(Modifier.fillMaxWidth().height(150.dp)) {
        val availableWidth = (size.width - 28f).coerceAtLeast(1f)
        val availableHeight = (size.height - 28f).coerceAtLeast(1f)
        val spanX = (east - west).coerceAtLeast(0.0000001)
        val spanY = (north - south).coerceAtLeast(0.0000001)
        val offsets = projected.map { (lon, lat) -> Offset(
            14f + ((lon - west) / spanX).toFloat() * availableWidth,
            14f + (1f - ((lat - south) / spanY).toFloat()) * availableHeight
        ) }
        val path = Path().apply {
            offsets.forEachIndexed { i, point ->
                if (i == 0) moveTo(point.x, point.y) else lineTo(point.x, point.y)
            }
        }
        drawPath(path, stroke, style = Stroke(width = 4f))
        drawCircle(marker, radius = 7f, center = offsets.first())
        drawCircle(marker, radius = 7f, center = offsets.last())
    }
}
