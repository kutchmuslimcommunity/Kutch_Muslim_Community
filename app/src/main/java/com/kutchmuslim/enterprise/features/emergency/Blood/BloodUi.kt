package com.kutchmuslim.enterprise.features.emergency.blood

import com.kutchmuslim.enterprise.features.shared.directoryBenchmarkTag

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.style.TextOverflow
import com.kutchmuslim.enterprise.features.registration.RegistrationDisplayCatalog
import com.kutchmuslim.enterprise.features.jobs.verifiedDirectoryMobile
import com.kutchmuslim.enterprise.core.common.bilingual.asciiDisplayDigits
import kotlinx.coroutines.delay
import com.kutchmuslim.enterprise.features.shared.ObserveDirectoryScroll

private val Blue = Color(0xFF4358B8)
private val Navy = Color(0xFF10243E)
private val Ink = Color(0xFF334155)
private val Red = Color(0xFFC1121F)
private val Teal = Color(0xFF087F5B)
private fun tr(gu: Boolean, en: String, gt: String) = if (gu) gt else en

@Composable
internal fun BloodDirectoryUi(
    gu: Boolean, header: LazyListScope.() -> Unit, donors: List<BloodDonor>, filters: BloodFilters,
    facets: List<BloodFacet>, facetsLoading: Boolean, facetsError: Boolean,
    loading: Boolean, error: String?, hasMore: Boolean, photoRefresh: Int,
    onApplyFilters: (BloodFilters) -> Unit, onRefresh: () -> Unit, onLoadMore: () -> Unit, localOnly: Boolean = false
) {
    val groups = remember(facets, filters) { facets.groupOptions(filters) }
    val talukas = remember(facets, filters) { facets.talukaOptions(filters) }
    val cities = remember(facets, filters) { facets.cityOptions(filters) }
    val listState = rememberLazyListState()
    val rows = donors
    val window = remember(rows) { BloodVisibleWindow(rows) }
    val visibleIds by remember(window, listState) { derivedStateOf {
        window.ids(listState.layoutInfo.visibleItemsInfo.map { it.key })
    } }
    ObserveDirectoryScroll("blood", listState)
    var photos by remember(photoRefresh) { mutableStateOf<Map<String, List<String>>>(emptyMap()) }
    LaunchedEffect(visibleIds, filters, photoRefresh) {
        if (localOnly) { photos = emptyMap(); return@LaunchedEffect }
        if (visibleIds.isEmpty()) { photos = emptyMap(); return@LaunchedEffect }
        photos = BloodPhotoRepository.cached(visibleIds)
        var force = false
        while (true) {
            val result = BloodPhotoRepository.load(visibleIds, force = force)
            photos = result.urls
            val remaining = photos.values.flatten().minOfOrNull { BloodPhotoReference.parse(it).remainingMs() } ?: 50_000L
            delay(if (result.error != null) 8_000L else (remaining - 20_000L).coerceIn(5_000L, 80_000L))
            force = true
        }
    }
    LazyColumn(Modifier.fillMaxSize(), state = listState, contentPadding = PaddingValues(bottom = 22.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)) {
        header()
        item("blood_filters") {
            val language = if (gu) "gu" else "en"
            Column(Modifier.fillMaxWidth().padding(horizontal = 15.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    BloodFilterPicker(Modifier.weight(1f), Red, filters.bloodGroup, groups,
                        { if (it.isBlank()) tr(gu,"Blood Group", "રક્ત જૂથ") else it },
                        tr(gu,"Blood Group", "રક્ત જૂથ"), !facetsLoading && !facetsError,
                        { if (it.isBlank()) tr(gu,"All Blood Groups", "બધા રક્ત જૂથો") else it }) {
                        onApplyFilters(filters.copy(bloodGroup = it))
                    }
                    BloodFilterPicker(Modifier.weight(1f), Blue, filters.taluka, talukas,
                        { if (it.isBlank()) tr(gu,"Taluka", "તાલુકો") else RegistrationDisplayCatalog.label("taluka", it, language) },
                        tr(gu,"Taluka", "તાલુકો"), !facetsLoading && !facetsError,
                        { if (it.isBlank()) tr(gu,"All Talukas", "બધા તાલુકા") else RegistrationDisplayCatalog.label("taluka", it, language) }) {
                        onApplyFilters(filters.copy(taluka = it))
                    }
                    BloodFilterPicker(Modifier.weight(1f), Blue, filters.cityVillage, cities,
                        { if (it.isBlank()) tr(gu,"City/Village", "શહેર/ગામ") else RegistrationDisplayCatalog.label("cityVillage", it, language, filters.taluka.ifBlank { facets.firstOrNull { facet -> facet.city == it }?.taluka.orEmpty() }) },
                        tr(gu,"City/Village", "શહેર/ગામ"), !facetsLoading && !facetsError,
                        { if (it.isBlank()) tr(gu,"All Cities/Villages", "બધા શહેરો/ગામો") else RegistrationDisplayCatalog.label("cityVillage", it, language, filters.taluka.ifBlank { facets.firstOrNull { facet -> facet.city == it }?.taluka.orEmpty() }) }) {
                        onApplyFilters(filters.copy(cityVillage = it))
                    }
                }
                if (facetsLoading) Text(tr(gu, "Loading available filters…", "ઉપલબ્ધ ફિલ્ટર લોડ થઈ રહ્યા છે…"), color = Ink, fontSize = 11.sp)
                if (facetsError) Text(tr(gu, "Filters unavailable. Tap Refresh to retry. [BLOOD_FILTERS]", "ફિલ્ટર ઉપલબ્ધ નથી. ફરી રિફ્રેશ કરો. [BLOOD_FILTERS]"), color = Red, fontSize = 11.sp)
            }
        }
        items(rows, key = { it.id }, contentType = { "blood_donor" }) { donor -> Box(Modifier.padding(horizontal = 15.dp)) { BloodDonorCard(donor, gu, photos[donor.uid]?.firstOrNull().orEmpty()) } }
        if (loading) item("blood_loading") { LinearProgressIndicator(Modifier.fillMaxWidth().padding(horizontal = 15.dp), color = Blue) }
        if (error != null) item("blood_error") {
            Column(Modifier.fillMaxWidth().padding(15.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(when(error) {
                    "BLOOD_ACCESS_REVOKED" -> tr(gu,"Directory access was revoked. Sign in again.","યાદીની ઍક્સેસ બંધ થઈ છે. ફરી લૉગિન કરો.")
                    "BLOOD_SIGN_IN" -> tr(gu,"Sign in to view blood donors.","રક્તદાતાઓ જોવા લૉગિન કરો.")
                    "BLOOD_BAD_RESPONSE" -> tr(gu,"Invalid directory response. Please refresh.","યાદીનો જવાબ અમાન્ય છે. ફરી રિફ્રેશ કરો.")
                    else -> tr(gu,"Could not refresh donors. Check your connection and retry.","રક્તદાતાની યાદી રિફ્રેશ થઈ નથી. ઇન્ટરનેટ તપાસી ફરી પ્રયાસ કરો.")
                } + " [$error]", color = Red, textAlign = TextAlign.Center)
                TextButton(onClick = { photos = emptyMap(); onRefresh() }) { Text(tr(gu, "Retry", "ફરી પ્રયાસ કરો"), color = Blue) }
            }
        }
        if (!loading && error == null && donors.isEmpty()) item("blood_empty") {
            Text(tr(gu, if (hasMore) "No donors on this page. Load more to continue." else "No matching blood donors found.",
                if (hasMore) "આ પાનામાં રક્તદાતા નથી. વધુ જુઓ." else "મેળ ખાતા રક્તદાતા મળ્યા નથી."),
                Modifier.fillMaxWidth().padding(20.dp), color = Ink, textAlign = TextAlign.Center)
        }
        if (hasMore && !loading) item("blood_more") {
            OutlinedButton(onClick = onLoadMore, modifier = Modifier.fillMaxWidth().padding(horizontal = 15.dp)) {
                Text(tr(gu,"Load More", "વધુ જુઓ"), color = Blue)
            }
        }
    }
}

@Composable
private fun BloodFilterPicker(
    modifier: Modifier,
    accent: Color,
    selected: String,
    choices: List<String>,
    labelFor: (String) -> String,
    description: String,
    enabled: Boolean,
    menuLabelFor: (String) -> String,
    onPick: (String) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier) {
        OutlinedButton(onClick = { expanded = true }, enabled = enabled, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            shape = RoundedCornerShape(10.dp), border = BorderStroke(1.dp, Color(0xFFDCE5EF)),
            colors = ButtonDefaults.outlinedButtonColors(containerColor = Color.White, contentColor = Navy),
            contentPadding = PaddingValues(horizontal = 5.dp, vertical = 6.dp)) {
            Text(labelFor(selected), Modifier.weight(1f), color = Navy, fontSize = 11.sp, lineHeight = 14.sp,
                maxLines = 2, overflow = TextOverflow.Ellipsis)
            Icon(Icons.Filled.ArrowDropDown, description, tint = accent, modifier = Modifier.size(15.dp))
        }
        DropdownMenu(expanded = expanded && enabled, onDismissRequest = { expanded = false },
            modifier = Modifier.heightIn(max = 325.dp), containerColor = Color.White) {
            choices.forEach { value ->
                DropdownMenuItem(text = { Text(menuLabelFor(value), color = Navy) }, onClick = {
                    expanded = false; onPick(value)
                }, modifier = Modifier.background(if (selected == value) Color(0xFFEAF0FF) else Color.White))
            }
        }
    }
}

@Composable
private fun BloodDonorCard(donor: BloodDonor, gu: Boolean, photo: String) {
    val context = LocalContext.current
    val language = if (gu) "gu" else "en"
    val phone = com.kutchmuslim.enterprise.features.shared.directoryContact("blood", donor.uid, verifiedDirectoryMobile(donor.phone))
    val name = if (gu) donor.nameGu.ifBlank { donor.name } else donor.nameEn.ifBlank { donor.name }
    val ageGender = listOfNotNull(RegistrationDisplayCatalog.label("gender", donor.gender, language).takeIf(String::isNotBlank),
        donor.age.takeIf(String::isNotBlank)?.let { "${asciiDisplayDigits(it)} ${tr(gu,"Years", "વર્ષ")}" }).joinToString(" | ")
    val city = RegistrationDisplayCatalog.label("cityVillage", donor.village, language, donor.taluka)
    val taluka = RegistrationDisplayCatalog.label("taluka", donor.taluka, language)
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), color = Color.White,
        shadowElevation = 3.dp, border = BorderStroke(1.dp, Color(0xFFDCE5EF))) {
        Box(Modifier.fillMaxWidth().drawBehind { drawRect(Blue, size = Size(5.dp.toPx(), size.height)) }.padding(start = 5.dp)) {
            Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                BoxWithConstraints(Modifier.fillMaxWidth()) {
                    val narrow = maxWidth < 280.dp || LocalDensity.current.fontScale >= 1.3f
                    val portrait: @Composable () -> Unit = {
                        Box(Modifier.size(78.dp, 96.dp).clip(RoundedCornerShape(12.dp))
                            .background(Brush.linearGradient(listOf(Color(0xFFDCE8FC), Color(0xFFE7F4F3)))),
                            contentAlignment = Alignment.Center) {
                            if (!BloodPhotoImage(donor.uid, photo, tr(gu, "Donor photo", "રક્તદાતાનો ફોટો")))
                                Icon(Icons.Filled.Person, tr(gu, "Donor photo unavailable", "રક્તદાતાનો ફોટો ઉપલબ્ધ નથી"), tint = Blue, modifier = Modifier.size(39.dp))
                        }
                    }
                    val details: @Composable (Modifier) -> Unit = { modifier ->
                        Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(asciiDisplayDigits(name.ifBlank { tr(gu,"Blood Donor", "રક્તદાતા") }), modifier = Modifier.directoryBenchmarkTag("kmc_offline_blood".takeIf { name.isNotBlank() }), color = Navy, fontSize = 17.sp,
                                lineHeight = 21.sp, fontWeight = FontWeight.Bold)
                            if (ageGender.isNotBlank()) Text(ageGender, color = Ink, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Icon(Icons.Filled.LocationOn, null, tint = Blue, modifier = Modifier.size(15.dp))
                                Text(asciiDisplayDigits(city.ifBlank { "—" }), color = Ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            }
                            if (taluka.isNotBlank()) Text(asciiDisplayDigits(tr(gu, "Taluka: $taluka", "તાલુકો: $taluka")), color = Color(0xFF475569), fontSize = 12.sp)
                        }
                    }
                    if (narrow) Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween) {
                            portrait(); PlainBloodGroup(donor.bloodGroup, gu)
                        }
                        details(Modifier.fillMaxWidth())
                    } else Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                        portrait(); details(Modifier.weight(1f)); PlainBloodGroup(donor.bloodGroup, gu)
                    }
                }
                Surface(color = Color(0xFFF0F4FA), shape = RoundedCornerShape(12.dp)) {
                    Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Filled.Smartphone, null, tint = Blue, modifier = Modifier.size(19.dp))
                        Column(Modifier.weight(1f)) {
                            Text(tr(gu,"Mobile Number", "મોબાઇલ નંબર"), color = Ink, fontSize = 11.sp)
                            Text(phone ?: tr(gu,"Not available", "ઉપલબ્ધ નથી"), modifier = com.kutchmuslim.enterprise.features.shared.contactTag("blood", phone), color = Navy, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        }
                        FilledTonalButton(onClick = { phone?.let { runCatching { context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:${Uri.encode(it)}"))) } } },
                            enabled = phone != null, colors = ButtonDefaults.filledTonalButtonColors(containerColor = Teal, contentColor = Color.White),
                            shape = RoundedCornerShape(9.dp), contentPadding = PaddingValues(horizontal = 10.dp, vertical = 9.dp)) {
                            Icon(Icons.Filled.Call, null, Modifier.size(18.dp)); Spacer(Modifier.width(5.dp)); Text(tr(gu,"Call", "ફોન કરો"), fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PlainBloodGroup(group: String, gu: Boolean) {
    Column(Modifier.widthIn(min = 68.dp), horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(1.dp)) {
        Text(asciiDisplayDigits(group.replace('-', '−')), color = Red,
            fontSize = 32.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        Text(tr(gu, "Blood Group", "રક્ત જૂથ"), color = Red, fontSize = 11.sp,
            textAlign = TextAlign.Center)
    }
}
