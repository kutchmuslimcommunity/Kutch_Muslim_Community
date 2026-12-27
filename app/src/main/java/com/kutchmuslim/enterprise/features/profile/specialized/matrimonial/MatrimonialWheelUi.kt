package com.kutchmuslim.enterprise.features.profile

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt

private fun localNumber(value: String): String = com.kutchmuslim.enterprise.core.common.bilingual.asciiDisplayDigits(value)

/** Same searchable dropdown as other Matrimonial fields. */
@Composable
private fun NumberDropdown(title: String, value: String, range: IntRange, gu: Boolean, modifier: Modifier = Modifier, onChanged: (String) -> Unit) {
    Column(modifier) { MatrimonialChoiceField(title, value, gu, matrimonialNumberChoices(range), onChanged) }
}

@Composable
internal fun MatrimonialMeasurements(gu: Boolean, editing: Boolean, values: Map<String, String>, record: Map<String, Any?>, change: (String, String) -> Unit) {
    fun tr(en: String, gj: String) = if (gu) gj else en
    val unit = values["heightUnit"].orEmpty().ifBlank { "cm" }
    val cm = values["heightCm"].orEmpty()
    val ft = values["heightFeet"].orEmpty()
    val inches = values["heightInches"].orEmpty()
    val weight = values["weightKg"].orEmpty()
    if (!editing) {
        val height = if (unit == "ft" && ft.isNotBlank()) "$ft′ ${inches.ifBlank { "0" }}″" else if (cm.isNotBlank()) "$cm ${tr("cm", "સેમી")}" else record["height"]?.toString().orEmpty()
        MainProfileReadLine(tr("Height", "ઊંચાઈ"), localNumber(height))
        MainProfileReadLine(tr("Weight (private)", "વજન (ખાનગી)"), weight.takeIf { it.isNotBlank() }?.let { localNumber(it) + " " + tr("kg", "કિગ્રા") }.orEmpty())
        return
    }
    Text(tr("Height", "ઊંચાઈ"), color = MainProfilePalette.Text, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        for ((id, title) in listOf("ft" to tr("Ft / In", "ફૂટ / ઇંચ"), "cm" to tr("CM", "સેમી"))) {
            val active = unit == id
            OutlinedButton(modifier = Modifier.weight(1f), colors = ButtonDefaults.outlinedButtonColors(containerColor = if (active) MainProfilePalette.Personal else Color.White, contentColor = if (active) Color.White else MainProfilePalette.Text), onClick = {
                if (id != unit) {
                    if (id == "ft") {
                        val total = cm.toIntOrNull()?.let { (it / 2.54).roundToInt().coerceAtLeast(36) }
                        change("heightFeet", total?.let { (it / 12).toString() }.orEmpty())
                        change("heightInches", total?.let { (it % 12).toString() }.orEmpty())
                        change("heightCm", "")
                    } else {
                        val converted = ft.toIntOrNull()?.let { ((it * 12 + (inches.toIntOrNull() ?: 0)) * 2.54).roundToInt() }?.takeIf { it in 90..250 }
                        change("heightCm", converted?.toString().orEmpty())
                        change("heightFeet", ""); change("heightInches", "")
                    }
                    change("heightUnit", id)
                }
            }) { Text(title) }
        }
    }
    key(unit) {
        if (unit == "ft") Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            NumberDropdown(tr("Feet", "ફૂટ"), ft, 3..8, gu, Modifier.weight(1f)) { next ->
                change("heightFeet", next); if (next.isBlank()) change("heightInches", "")
            }
            if (ft.isNotBlank()) NumberDropdown(tr("Inches", "ઇંચ"), inches, 0..11, gu, Modifier.weight(1f)) { change("heightInches", it) }
        } else NumberDropdown(tr("Centimetres", "સેન્ટિમીટર"), cm, 90..250, gu, Modifier.fillMaxWidth()) { change("heightCm", it) }
    }
    val invalidWeight = weight.isNotBlank() && (weight.any { it !in '0'..'9' } || weight.toIntOrNull() !in 25..250)
    OutlinedTextField(value = localNumber(weight), onValueChange = { raw ->
        val normalized = localNumber(raw)
        if (normalized.length <= 8) change("weightKg", normalized)
    }, label = { Text(tr("Weight (kg, private)", "વજન (કિગ્રા, ખાનગી)"), color = Ink) },
        singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp), isError = invalidWeight,
        colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Ink, unfocusedTextColor = Ink,
            focusedLabelColor = Ink, unfocusedLabelColor = Ink, focusedBorderColor = Blue,
            unfocusedBorderColor = Border, focusedContainerColor = White, unfocusedContainerColor = White),
        supportingText = { if (invalidWeight) Text(tr("Enter a whole number between 25 and 250 kg.", "25 થી 250 કિગ્રા વચ્ચે પૂર્ણાંક વજન દાખલ કરો."), color = ErrorRed) })
}

@Composable
internal fun MatrimonialAgeRange(gu: Boolean, editing: Boolean, values: Map<String, String>, change: (String, String) -> Unit) {
    val min = values["partnerAgeMin"].orEmpty(); val max = values["partnerAgeMax"].orEmpty()
    val title = if (gu) "જીવનસાથીની ઉંમર" else "Partner age range"
    if (!editing) {
        if (min.isNotBlank() || max.isNotBlank()) MainProfileReadLine(title, localNumber("${min.ifBlank { "—" }} – ${max.ifBlank { "—" }}"))
        return
    }
    Text(title, color = MainProfilePalette.Text, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        NumberDropdown(if (gu) "ઓછામાં ઓછી" else "Minimum", min, 18..(max.toIntOrNull()?.coerceIn(18,85) ?: 85), gu, Modifier.weight(1f)) { change("partnerAgeMin", it) }
        Text("–", color = MainProfilePalette.Text)
        NumberDropdown(if (gu) "વધુમાં વધુ" else "Maximum", max, (min.toIntOrNull()?.coerceIn(18,85) ?: 18)..85, gu, Modifier.weight(1f)) { change("partnerAgeMax", it) }
    }
}
