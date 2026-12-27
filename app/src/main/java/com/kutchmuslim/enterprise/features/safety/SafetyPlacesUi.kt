package com.kutchmuslim.enterprise.features.safety

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.kutchmuslim.enterprise.features.shared.*

/** Owner's safe places: name, address, 10–1000m radius, picker, edit and delete. */
@Composable
internal fun SafetyPlacesUi(
    gu: Boolean, places: List<SafetyLocationRepository.Place>,
    myLocation: SafetyLocationRepository.Position?,
    viewedPositions: List<SafetyLocationRepository.Position>, busy: Boolean,
    onSave: (String, String, SafetyLocationRepository.Position, Int) -> Unit,
    onUpdate: (SafetyLocationRepository.Place, String, String, SafetyLocationRepository.Position, Int) -> Unit,
    onDelete: (SafetyLocationRepository.Place) -> Unit
) {
    var editing by remember { mutableStateOf<SafetyLocationRepository.Place?>(null) }
    var editorOpen by remember { mutableStateOf(false) }
    var title by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }
    var radiusText by remember { mutableStateOf("200") }
    var point by remember { mutableStateOf<SafetyLocationRepository.Position?>(null) }
    fun open(place: SafetyLocationRepository.Place?) {
        editing = place; title = place?.name.orEmpty(); address = place?.address.orEmpty()
        radiusText = (place?.radiusMeters ?: 200).toString()
        point = if (place != null) SafetyLocationRepository.Position(
            place.latitude, place.longitude, 0.0, System.currentTimeMillis()) else myLocation
        editorOpen = true
    }
    val validRadius = radiusText.toIntOrNull()?.let { it in 10..1000 } == true
    Panel {
        Heading(bilingual(gu,"Safe places / geofences","સુરક્ષિત સ્થળો / સીમા"))
        Text(bilingual(gu,
            "Create Home, School or Work boundaries (10–1000m); you may edit or delete them. GPS entry/exit timing is approximate.",
            "ઘર, શાળા અથવા કામની સુરક્ષા સીમા બનાવો (10–1000 મીટર); સુધારો કે કાઢો. આગમન/પ્રસ્થાનનો સમય અંદાજિત છે."),
            color = KmcMuted)
        places.forEach { place ->
            Text("${place.name} · ${place.radiusMeters} m" +
                if (place.address.isNotBlank()) " · ${place.address}" else "")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(enabled = !busy, onClick = { open(place) }) {
                    Text(bilingual(gu,"Edit","સુધારો")) }
                TextButton(enabled = !busy, onClick = { onDelete(place) }) {
                    Text(bilingual(gu,"Delete","કાઢો")) }
            }
        }
        if (places.size < 3) Button(onClick = { open(null) }, enabled = !busy) {
            Text(bilingual(gu,"Add safe place","સુરક્ષિત સ્થળ ઉમેરો"))
        }
        if (editorOpen) {
            HorizontalDivider()
            OutlinedTextField(value = title, onValueChange = { title = it.take(45) },
                label = { Text(bilingual(gu,"Name (Home / School / Work)","નામ (ઘર / શાળા / કામ)")) },
                modifier = Modifier.fillMaxWidth(), singleLine = true)
            OutlinedTextField(value = address, onValueChange = { address = it.take(160) },
                label = { Text(bilingual(gu,"Address","સરનામું")) },
                modifier = Modifier.fillMaxWidth(), maxLines = 3)
            Text(bilingual(gu,"Radius (metres): 10–1000","ત્રિજ્યા (મીટર): 10–1000"))
            Row(Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                listOf(10,25,50,100,200,500,1000).forEach { value ->
                    FilterChip(selected = radiusText == value.toString(),
                        onClick = { radiusText = value.toString() },
                        label = { Text("${value}m") })
                }
            }
            OutlinedTextField(value = radiusText,
                onValueChange = { radiusText = it.filter(Char::isDigit).take(4) },
                label = { Text(bilingual(gu,"Custom radius","પોતાની ત્રિજ્યા")) },
                modifier = Modifier.fillMaxWidth(), singleLine = true)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = { point = myLocation }, enabled = myLocation != null) {
                    Text(bilingual(gu,"My location","મારું સ્થાન")) }
                TextButton(onClick = { point = viewedPositions.firstOrNull() },
                    enabled = viewedPositions.isNotEmpty()) {
                    Text(bilingual(gu,"Member location","સભ્યનું સ્થાન")) }
            }
            Text(bilingual(gu,"Tap the map to choose a location","સ્થળ પસંદ કરવા નકશા પર સ્પર્શ કરો"))
            val chosen = point
            SafetyFamilyMapUi(gu,
                markers = chosen?.let { listOf(FamilyMapMarker("selected",bilingual(gu,"Safe place","સુરક્ષિત સ્થળ"),it)) }
                    ?: emptyList(), onPick = { point = it },
                modifier = Modifier.fillMaxWidth().height(220.dp))
            if (chosen != null) Text("${chosen.latitude}, ${chosen.longitude}", color = KmcMuted)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(enabled = !busy && title.trim().isNotEmpty() && chosen != null &&
                    validRadius,
                    onClick = {
                        val radius = radiusText.toIntOrNull() ?: return@Button
                        val p = point ?: return@Button
                        if (editing != null) onUpdate(requireNotNull(editing), title.trim(), address.trim(),p,radius)
                        else onSave(title.trim(),address.trim(),p,radius)
                        editorOpen = false
                    }) { Text(bilingual(gu,"Save","સાચવો")) }
                TextButton(onClick = { editorOpen = false }) { Text(bilingual(gu,"Cancel","રદ કરો")) }
            }
        }
    }
}
