package com.kutchmuslim.enterprise.features.religious

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kutchmuslim.enterprise.features.shared.*

/** Full-screen detail layout based on Flutter Masjid and Madresa detail screens. */
@Composable
internal fun InstitutionDetailUi(record: PublicRecord, tab: Int, gu: Boolean,
    onClose: () -> Unit, onEdit: () -> Unit, onDirections: (Double, Double) -> Unit, readOnly: Boolean = false) {
    val lang = if (gu) "gu" else "en"
    val fields = institutionCommonFields + when (tab) {
        0 -> institutionMasjidFields
        1 -> institutionMadresaFields
        else -> institutionTrustFields
    }
    val canEdit = !readOnly && record.fields["canEdit"] == true
    val point = coordinates(record)
    BackHandler(onBack = onClose)
    Column(Modifier.fillMaxSize().background(InstitutionPale)) {
        Surface(color = InstitutionBlue) {
            Row(Modifier.fillMaxWidth().height(60.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onClose) { Icon(Icons.AutoMirrored.Filled.ArrowBack, bilingual(gu,"Back","પાછળ"), tint = Color.White) }
                Text(listOf(bilingual(gu,"Masjid Details","મસ્જિદની વિગતો"), bilingual(gu,"Madresa Details","મદ્રેસાની વિગતો"), bilingual(gu,"Trust Details","ટ્રસ્ટની વિગતો"))[tab], Modifier.weight(1f), color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                if (canEdit) IconButton(onClick = onEdit) { Icon(Icons.Filled.Edit, bilingual(gu,"Edit","સુધારો"), tint = Color.White) }
            }
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            InstitutionDirectoryPanel {
                Text(record.localizedText("name", lang), color = InstitutionNavy, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                if (tab != 2) Detail(bilingual(gu,"Waqf number","વકફ નંબર"), record.text("waqfNo"))
            }
            InstitutionDirectoryPanel {
                Heading(bilingual(gu,"Location Information","સ્થાનની માહિતી"))
                Detail(bilingual(gu,"Taluka","તાલુકો"), record.localizedText("taluka", lang))
                Detail(bilingual(gu,"City / Village","શહેર / ગામ"), record.localizedText("cityVillage", lang))
                InstitutionDetailFields(fields, listOf("area","address"), record, gu)
                point?.let { Detail(bilingual(gu,"Coordinates","સ્થાનાંક"), "${it.first}, ${it.second}") }
            }
            InstitutionDirectoryPanel {
                Heading(bilingual(gu,if (tab == 0) "Contact Information" else "Basic Information",if (tab == 0) "સંપર્ક માહિતી" else "મૂળભૂત માહિતી"))
                InstitutionDetailFields(fields, when(tab) {
                    0 -> listOf("imamName","mutawalliName","contactNo","capacity")
                    1 -> listOf("maulanaName","contactNo","madresaType","email","website")
                    else -> listOf("registrationNo","trustType","chairpersonName","secretaryName","contactNo","email","website")
                }, record, gu)
                if (!readOnly) PhoneDial(record.text("contactNo"), bilingual(gu,"Call","કૉલ કરો"))
            }
            if (tab == 0) InstitutionDirectoryPanel {
                Heading(bilingual(gu,"Prayer Times","નમાઝનો સમય"))
                Row(Modifier.fillMaxWidth()) {
                    listOf(bilingual(gu,"Namaz","નમાઝ"),bilingual(gu,"Azan","અઝાન"),bilingual(gu,"Jamat","જમાત")).forEach { Text(it, Modifier.weight(1f), textAlign = TextAlign.Center, fontWeight = FontWeight.Bold, color = InstitutionBlue) }
                }
                institutionPrayers.forEach { key ->
                    HorizontalDivider()
                    Row(Modifier.fillMaxWidth()) {
                        listOf(prayerLabel(key,gu), record.text(key+"Azan").ifBlank { "—" }, record.text(key+"Jamat").ifBlank { "—" }).forEach { Text(it, Modifier.weight(1f), textAlign = TextAlign.Center, color = InstitutionNavy, fontSize = 13.sp) }
                    }
                }
            } else InstitutionDirectoryPanel {
                Heading(bilingual(gu,if (tab == 1) "Academic Information" else "Services / Activities",if (tab == 1) "શૈક્ષણિક માહિતી" else "સેવાઓ / પ્રવૃત્તિઓ"))
                InstitutionDetailFields(fields, if (tab == 1) listOf("totalStudents","courses","timings","morningTimings","eveningTimings","facilities") else listOf("services"), record, gu)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (!readOnly) point?.let { Button(onClick = { onDirections(it.first,it.second) }, modifier = Modifier.weight(1f)) { Text(bilingual(gu,"Directions","દિશા")) } }
                if (canEdit) OutlinedButton(onClick = onEdit, modifier = Modifier.weight(1f)) { Text(bilingual(gu,"Edit","સુધારો")) }
            }
        }
    }
}

@Composable
private fun InstitutionDetailFields(fields: List<InstitutionField>, keys: List<String>, record: PublicRecord, gu: Boolean) {
    for (key in keys) fields.firstOrNull { it.key == key }?.let { field ->
        Detail(bilingual(gu,field.en,field.gu), record.localizedText(key,if (gu) "gu" else "en"))
    }
}
