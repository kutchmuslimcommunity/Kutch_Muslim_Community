package com.kutchmuslim.enterprise.features.religious

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Home
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kutchmuslim.enterprise.core.common.bilingual.BilingualText
import com.kutchmuslim.enterprise.features.bilingual.BilingualEntryUi
import com.kutchmuslim.enterprise.features.registration.RegistrationCatalog
import com.kutchmuslim.enterprise.features.registration.RegSelect
import com.kutchmuslim.enterprise.features.shared.*

@Composable
internal fun InstitutionEditorUi(
    collection: String, existing: PublicRecord?, gu: Boolean,
    values: Map<String, String>, drafts: Map<String, BilingualText>,
    busy: Boolean, locating: Boolean, error: String,
    onValueChange: (String, String) -> Unit, onCounterpartChange: (String, String) -> Unit,
    onTime: (String) -> Unit, onLocation: () -> Unit, onSave: () -> Unit,
    onClose: () -> Unit, onHome: () -> Unit
) {
    val tab = institutionCategories.indexOf(collection).coerceAtLeast(0)
    val lang = if (gu) "gu" else "en"
    val fields = institutionCommonFields.filter { collection != "trusts" || it.key != "waqfNo" } + when (tab) {
        0 -> institutionMasjidFields
        1 -> institutionMadresaFields
        else -> institutionTrustFields
    }
    val blocked = busy || locating
    fun value(key: String) = values[key].orEmpty()
    val order = listOf("waqfNo", "imamName", "mutawalliName", "contactNo", "capacity")
    val canEditContact = existing == null || existing.fields["canEditContact"] == true
    val editableFields = fields.filter { canEditContact || it.key !in setOf("contactNo", "email") }
    val basicKeys = when(tab) {
        0 -> order
        1 -> listOf("waqfNo", "maulanaName")
        else -> listOf("registrationNo", "trustType", "chairpersonName", "secretaryName")
    }
    val basic = basicKeys.mapNotNull { key -> editableFields.firstOrNull { it.key == key } }
    BackHandler { if (!blocked) onClose() }
    Column(Modifier.fillMaxSize().background(InstitutionPale)) {
        Surface(color = InstitutionBlue) {
            Row(Modifier.fillMaxWidth().height(60.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onClose, enabled = !blocked) { Icon(Icons.AutoMirrored.Filled.ArrowBack, bilingual(gu,"Back","પાછળ"), tint = Color.White) }
                Text(institutionActionLabel(tab, gu, existing != null), Modifier.weight(1f), color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                IconButton(onClick = onHome, enabled = !blocked) { Icon(Icons.Filled.Home, bilingual(gu,"Home","મુખ્ય પૃષ્ઠ"), tint = Color.White) }
            }
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            InstitutionDirectoryPanel {
                Text(bilingual(gu,"Basic Information","મૂળભૂત માહિતી"), color = Color(0xFF11836B), fontWeight = FontWeight.Bold, fontSize = 19.sp)
                BilingualEntryUi(bilingual(gu,"Name *","નામ *"), value("name"), drafts["name"], gu, 120,
                    onOriginalChange = { if (!blocked) onValueChange("name", it) }, onCounterpartChange = { if (!blocked) onCounterpartChange("name", it) })
                basic.forEach { field -> InstitutionInput(field, collection, gu, values, drafts, blocked, onValueChange, onCounterpartChange) }
            }
            InstitutionDirectoryPanel {
                Text(bilingual(gu,"Location Information","સ્થાનની માહિતી"), color = InstitutionBlue, fontWeight = FontWeight.Bold, fontSize = 19.sp)
                RegSelect(bilingual(gu,"Taluka *","તાલુકો *"), RegistrationCatalog.taluka, value("taluka"), lang) { if (!blocked && it != value("taluka")) onValueChange("taluka", it) }
                val villages = RegistrationCatalog.villages(value("taluka")).filter { it.id != RegistrationCatalog.OTHER }
                var custom by remember(value("taluka")) { mutableStateOf(false) }
                val selected = villages.firstOrNull { it.id == value("cityVillage") }
                RegSelect(bilingual(gu,"City / Village *","શહેર / ગામ *"), villages + com.kutchmuslim.enterprise.features.registration.RegOption(RegistrationCatalog.OTHER, "Other", "અન્ય"),
                    if (custom || (selected == null && value("cityVillage").isNotBlank())) RegistrationCatalog.OTHER else selected?.id.orEmpty(), lang) {
                    if (!blocked) {
                        custom = it == RegistrationCatalog.OTHER
                        onValueChange("cityVillage", if (custom) "" else it)
                    }
                }
                if (custom || (selected == null && value("cityVillage").isNotBlank())) BilingualEntryUi(
                    bilingual(gu,"City / Village name","શહેર / ગામનું નામ"), value("cityVillage"), drafts["cityVillage"], gu, 120,
                    onOriginalChange = { if (!blocked) onValueChange("cityVillage", it) }, onCounterpartChange = { if (!blocked) onCounterpartChange("cityVillage", it) })
                fields.filter { it.key in setOf("area", "address") }.forEach { InstitutionInput(it, collection, gu, values, drafts, blocked, onValueChange, onCounterpartChange) }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("latitude", "longitude").forEach { key -> Box(Modifier.weight(1f)) {
                        InstitutionInput(fields.first { it.key == key }, collection, gu, values, drafts, blocked, onValueChange, onCounterpartChange)
                    } }
                }
                Button(onClick = onLocation, enabled = !blocked, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = InstitutionBlue)) {
                    Text(bilingual(gu, if (locating) "Fetching location…" else "Fetch Current GPS Location", if (locating) "સ્થાન મેળવી રહ્યા છીએ…" else "વર્તમાન GPS સ્થાન મેળવો"))
                }
            }
            if (tab == 1) InstitutionDirectoryPanel {
                Text(bilingual(gu,"Academic Information","શૈક્ષણિક માહિતી"), color = InstitutionBlue, fontWeight = FontWeight.Bold, fontSize = 19.sp)
                val types = listOf("Hifz School" to "હિફ્ઝ શાળા", "Alim Course" to "આલિમ અભ્યાસક્રમ", "Qirat Course" to "કિરાઅત અભ્યાસક્રમ", "Diniyat School" to "દીનિયાત શાળા", "Integrated School" to "સંકલિત શાળા", "Other" to "અન્ય")
                val options = types.map { (en,gj) -> com.kutchmuslim.enterprise.features.registration.RegOption(en,en,gj) }.let { opts ->
                    if (value("madresaType").isNotBlank() && opts.none { it.id == value("madresaType") }) opts + com.kutchmuslim.enterprise.features.registration.RegOption(value("madresaType"),value("madresaType"),value("madresaType")) else opts
                }
                RegSelect(bilingual(gu,"Madresa type","મદ્રેસાનો પ્રકાર"), options, value("madresaType"), lang) { if (!blocked) onValueChange("madresaType",it) }
                InstitutionCoursePicker(value("courses"), gu, blocked) { onValueChange("courses",it) }
                listOf("totalStudents","timings").forEach { key -> InstitutionInput(fields.first { it.key == key }, collection, gu, values, drafts, blocked, onValueChange, onCounterpartChange) }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("morningTimings","eveningTimings").forEach { key ->
                        val field = fields.first { it.key == key }
                        Column(Modifier.weight(1f)) {
                            Text(bilingual(gu,field.en,field.gu), color = InstitutionNavy, fontSize = 13.sp)
                            OutlinedButton(onClick = { onTime(key) }, enabled = !blocked) { Text(value(key).ifBlank { "--:--" }) }
                            if (value(key).isNotBlank()) TextButton(onClick = { onValueChange(key, "") }, enabled = !blocked) { Text(bilingual(gu,"Clear","દૂર કરો")) }
                        }
                    }
                }
            }
            if (tab != 0) InstitutionDirectoryPanel {
                Text(bilingual(gu,"Contact Information","સંપર્ક માહિતી"), color = InstitutionBlue, fontWeight = FontWeight.Bold, fontSize = 19.sp)
                val contactKeys = if (tab == 1) listOf("contactNo","email","website","facilities") else listOf("contactNo","email","website","services")
                contactKeys.mapNotNull { key -> editableFields.firstOrNull { it.key == key } }.forEach { InstitutionInput(it, collection, gu, values, drafts, blocked, onValueChange, onCounterpartChange) }
            }
            if (tab == 0) InstitutionDirectoryPanel {
                Text(bilingual(gu,"Namaz Timings","નમાઝનો સમય"), color = Color(0xFF6B48FF), fontWeight = FontWeight.Bold, fontSize = 19.sp)
                Row(Modifier.fillMaxWidth()) {
                    listOf(bilingual(gu,"Namaz","નમાઝ"), bilingual(gu,"Azan","અઝાન"), bilingual(gu,"Jamat","જમાત")).forEach { Text(it, Modifier.weight(1f), color = InstitutionNavy, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center) }
                }
                institutionPrayers.forEach { key ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(prayerLabel(key, gu), Modifier.weight(1f), color = InstitutionNavy, fontWeight = FontWeight.Medium)
                        listOf("Azan", "Jamat").forEach { kind ->
                            val field = key + kind
                            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                                OutlinedButton(onClick = { onTime(field) }, enabled = !blocked, contentPadding = PaddingValues(3.dp)) { Text(value(field).ifBlank { "--:--" }, fontSize = 12.sp, maxLines = 1) }
                                if (value(field).isNotBlank()) TextButton(onClick = { onValueChange(field, "") }, enabled = !blocked, contentPadding = PaddingValues(0.dp)) { Text(bilingual(gu,"Clear","દૂર કરો"), fontSize = 11.sp) }
                            }
                        }
                    }
                }
            }
            if (error.isNotBlank()) Text(error, color = Color(0xFFB42338), fontWeight = FontWeight.Medium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onClose, enabled = !blocked, modifier = Modifier.weight(1f)) { Text(bilingual(gu,"Cancel","રદ કરો")) }
                Button(onClick = onSave, enabled = !blocked, modifier = Modifier.weight(2f), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF11836B))) {
                    Text(bilingual(gu,if (busy) "Saving…" else "Save",if (busy) "સાચવી રહ્યા છીએ…" else "સાચવો"))
                }
            }
        }
    }
}

@Composable
private fun InstitutionInput(field: InstitutionField, category: String, gu: Boolean,
    values: Map<String, String>, drafts: Map<String, BilingualText>, blocked: Boolean,
    onChange: (String, String) -> Unit, onCounterpart: (String, String) -> Unit) {
    val key = field.key
    val label = bilingual(gu, field.en, field.gu)
    if (InstitutionBilingualFields.allows(category, key)) {
        BilingualEntryUi(label, values[key].orEmpty(), drafts[key], gu, InstitutionBilingualFields.spec(key)?.second ?: 250,
            multiline = key in setOf("courses", "facilities", "address", "services"),
            onOriginalChange = { if (!blocked) onChange(key, it) }, onCounterpartChange = { if (!blocked) onCounterpart(key, it) })
    } else {
        val numeric = field.numeric || key == "contactNo"
        EntryField(label, values[key].orEmpty(), { input -> if (!blocked) onChange(key, if (numeric) input.filter { it in '0'..'9' } else input) },
            max = when(key) { "contactNo" -> 10; "latitude", "longitude" -> 32; "waqfNo", "registrationNo" -> 90; "email" -> 160; "website" -> 250; "capacity", "totalStudents" -> 7; "timings", "morningTimings", "eveningTimings" -> 120; else -> 250 }, number = numeric)
    }
}
