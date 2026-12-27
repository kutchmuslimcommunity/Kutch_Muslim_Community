package com.kutchmuslim.enterprise.features.profile

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
internal fun BloodDonationDetailsUi(
    gu: Boolean, editing: Boolean, value: (String) -> String,
    nextBloodDateText: String?, waitingIntervalComplete: Boolean?,
    onDonationDateChange: (String) -> Unit, onPickDonationDate: () -> Unit,
    onBeginEdit: () -> Unit
) {
    fun label(en: String, guText: String) = if (gu) guText else en
    Text(label("Last Whole Blood Donation", "છેલ્લું સંપૂર્ણ રક્તદાન"),
        color = Ink, fontWeight = FontWeight.Bold, fontSize = 13.sp)
    if (editing) {
        DateEntry(
            label("Last Donation Date", "છેલ્લા રક્તદાનની તારીખ"),
            value("lastBloodDonationDate"),
            { onDonationDateChange(it) }, { onPickDonationDate() }
        )
    } else {
        ReadLine(label("Last Donation Date", "છેલ્લા રક્તદાનની તારીખ"),
            value("lastBloodDonationDate"))
        TextButton(onClick = onBeginEdit) {
            Text(label("✎ Add / Change Date", "✎ તારીખ ઉમેરો / બદલો"), color = Blue)
        }
    }
    if (nextBloodDateText != null) {
        val ready = waitingIntervalComplete == true
        Surface(color = if (ready) Color(0xFFE9F6EF) else Color(0xFFFFF2E8),
            shape = RoundedCornerShape(12.dp)) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(label("Next possible donation date: $nextBloodDateText",
                    "ફરી રક્તદાનની સંભવિત તારીખ: $nextBloodDateText"),
                    color = if (ready) Green else ErrorRed,
                    fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Text(label(
                    if (ready) "Minimum waiting interval completed."
                    else "Minimum waiting interval has not yet completed.",
                    if (ready) "ઓછામાં ઓછો રાહ જોવાનો સમય પૂર્ણ થયો છે."
                    else "ઓછામાં ઓછો રાહ જોવાનો સમય હજી પૂર્ણ થયો નથી."
                ), color = Ink, fontSize = 12.sp)
            }
        }
    } else {
        Text(label("Enter your last donation date to calculate the next possible date.",
            "ફરી રક્તદાનની તારીખ જાણવા છેલ્લી રક્તદાનની તારીખ દાખલ કરો."),
            color = Muted, fontSize = 12.sp)
    }
    Text(label(
        "Medical screening, hemoglobin, weight and other health criteria must still be checked by the blood bank.",
        "રક્તદાન પહેલાં બ્લડ બેંક દ્વારા આરોગ્ય, હિમોગ્લોબિન, વજન અને અન્ય તપાસ જરૂરી છે."
    ), color = Muted, fontSize = 11.sp)
}
