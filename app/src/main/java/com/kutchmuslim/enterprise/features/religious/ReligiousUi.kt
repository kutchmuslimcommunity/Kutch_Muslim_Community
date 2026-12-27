package com.kutchmuslim.enterprise.features.religious

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.sp
import androidx.compose.material3.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.kutchmuslim.enterprise.features.shared.*

/** Directory presentation, completely independent of Firebase and Android platform dialogs. */
@Composable
internal fun ReligiousDirectoryUi(
    gu: Boolean,
    tab: Int,
    taluka: String,
    village: String,
    search: String,
    rows: List<PublicRecord>,
    shown: List<PublicRecord>,
    loading: Boolean,
    error: String?,
    statistics: List<Long>?,
    totalsError: Boolean,
    notice: String,
    hasMore: Boolean,
    onMore: () -> Unit,
    onTabChange: (Int) -> Unit,
    onTalukaChange: (String) -> Unit,
    onVillageChange: (String) -> Unit,
    onSearchChange: (String) -> Unit,
    onRefresh: () -> Unit,
    onDetails: (PublicRecord) -> Unit,
    onDirections: (Double, Double) -> Unit,
    onAdd: () -> Unit,
    onBack: () -> Unit,
    onHome: () -> Unit,
    canReview: Boolean = false,
    onReview: () -> Unit = {},
    onHistory: () -> Unit = {},
    distances: Map<String, Double?> = emptyMap(),
    locationReady: Boolean = false,
    locating: Boolean = false,
    onLocation: () -> Unit = {},
    cached: Boolean = false,
    cachedTotals: Boolean = false,
    readOnly: Boolean = false
) {
    var filtersOpen by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()
    ObserveDirectoryScroll("institutions", listState)
    ObserveDirectorySearch("institutions", filtersOpen, search, rows.size, shown.size, gu,
        otherFiltersActive = taluka.isNotBlank() || village.isNotBlank())
    val labels = listOf(bilingual(gu, "Masjid", "મસ્જિદ"),
        bilingual(gu, "Madresa", "મદ્રેસા"), bilingual(gu, "Trust", "ટ્રસ્ટ"))
    val countLabels = listOf(bilingual(gu, "Total Masjid", "કુલ મસ્જિદ"),
        bilingual(gu, "Total Madresa", "કુલ મદ્રેસા"), bilingual(gu, "Total Trust", "કુલ ટ્રસ્ટ"))
    Column(Modifier.fillMaxSize().background(InstitutionPale)) {
        Surface(color = InstitutionBlue) {
            Row(Modifier.fillMaxWidth().height(60.dp).padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, bilingual(gu, "Back", "પાછળ"), tint = Color.White)
                }
                Text(bilingual(gu, "Masjid / Madresa / Trust", "મસ્જિદ / મદ્રેસા / ટ્રસ્ટ"),
                    Modifier.weight(1f), color = Color.White, fontSize = 17.sp,
                    fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, maxLines = 2)
                IconButton(onClick = onRefresh, enabled = !loading) {
                    Icon(Icons.Filled.Refresh, bilingual(gu, "Refresh", "રિફ્રેશ"),
                        tint = if (loading) Color.White.copy(alpha = 0.45f) else Color.White)
                }
                IconButton(onClick = onHome) {
                    Icon(Icons.Filled.Home, bilingual(gu, "Home", "મુખ્ય પૃષ્ઠ"), tint = Color.White)
                }
            }
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
        LazyColumn(Modifier.fillMaxSize().directoryBenchmarkTag("kmc_inst_list"), state = listState, contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 14.dp, bottom = 100.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            item("statistics") {
                Surface(Modifier.fillMaxWidth(), color = Color.White,
                    shape = RoundedCornerShape(16.dp), shadowElevation = 5.dp) {
                    Column(Modifier.padding(horizontal = 17.dp, vertical = 19.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.BarChart, null, tint = Color(0xFF4358B8), modifier = Modifier.size(27.dp))
                            Spacer(Modifier.width(11.dp))
                            Text(bilingual(gu, "Institution Statistics", "સંસ્થાઓના આંકડા"),
                                color = Color(0xFF2D3D98), fontSize = 19.sp, fontWeight = FontWeight.Bold)
                        }
                        countLabels.forEachIndexed { index, label ->
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Text(label, Modifier.weight(1f), color = InstitutionInk, fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold)
                                Text(statistics?.getOrNull(index)?.toString() ?: "—",
                                    color = listOf(Color(0xFF11836B), InstitutionBlue, Color(0xFF8850C8))[index], fontSize = 19.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                        if (cachedTotals) Text(bilingual(gu, "Last synced totals", "છેલ્લે મેળવેલા કુલ આંકડા"), color = InstitutionInk, fontSize = 12.sp)
                        if (totalsError) Text(bilingual(gu, "Totals unavailable. Refresh to retry. [INSTITUTION_TOTALS]", "કુલ આંકડા ઉપલબ્ધ નથી. ફરી પ્રયાસ કરો. [INSTITUTION_TOTALS]"), color = Color(0xFFB42338), fontSize = 12.sp)
                    }
                }
            }
            item("tabs") {
                Row(Modifier.fillMaxWidth().height(49.dp).clip(RoundedCornerShape(28.dp))
                    .background(Color(0xFFF0F0F0))) {
                    labels.forEachIndexed { index, label ->
                        val active = tab == index
                        Box(Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(28.dp))
                            .background(Brush.horizontalGradient(if (active) listOf(Color(0xFF6E47FF), Color(0xFF754AFF))
                                else listOf(Color(0xFFF0F0F0), Color(0xFFF0F0F0))))
                            .clickable { if (!active) { filtersOpen = false; onTabChange(index) } },
                            contentAlignment = Alignment.Center) {
                            Text(label, color = if (active) Color.White else InstitutionNavy,
                                fontWeight = FontWeight.SemiBold, fontSize = 13.sp, textAlign = TextAlign.Center)
                        }
                    }
                }
            }
            item("controls") {
                Column {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = onLocation, enabled = !locating) {
                            Text(when {
                                locating -> bilingual(gu, "Finding location…", "સ્થાન શોધી રહ્યા છીએ…")
                                locationReady && !hasMore -> bilingual(gu, "Nearest first", "નજીકની સંસ્થા પ્રથમ")
                                locationReady -> bilingual(gu, "Nearest of loaded", "લોડ થયેલીમાંથી નજીકની")
                                else -> bilingual(gu, "Enable location", "સ્થાન ચાલુ કરો")
                            }, color = Color(0xFF11836B), fontSize = 12.sp)
                        }
                        TextButton(onClick = { filtersOpen = !filtersOpen }, modifier = Modifier.directoryBenchmarkTag("kmc_inst_filters")) {
                            Icon(Icons.Filled.FilterList, null, tint = InstitutionBlue, modifier = Modifier.size(21.dp))
                            Spacer(Modifier.width(7.dp))
                            Text(bilingual(gu, "Filters", "ફિલ્ટર") +
                                if (taluka.isNotBlank() || village.isNotBlank() || search.isNotBlank()) " •" else "", color = InstitutionBlue,
                                fontWeight = FontWeight.SemiBold)
                        }
                    }
                    if (filtersOpen) InstitutionDirectoryPanel {
                        Text(bilingual(gu, "Search & Filters", "શોધ અને ફિલ્ટર"),
                            color = InstitutionBlue, fontWeight = FontWeight.Bold)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Box(Modifier.weight(1f)) {
                                SelectEntry(bilingual(gu, "Taluka", "તાલુકો"), taluka,
                                    remember(rows) { listOf("") + rows.map { it.text("taluka") }
                                        .filter(String::isNotBlank).distinct().sorted() }, onTalukaChange)
                            }
                            Box(Modifier.weight(1f)) {
                                SelectEntry(bilingual(gu, "City / Village", "શહેર / ગામ"), village,
                                    remember(rows, taluka) { listOf("") + rows.filter { taluka.isBlank() || it.text("taluka") == taluka }
                                        .map { it.text("cityVillage") }.filter(String::isNotBlank)
                                        .distinct().sorted() }, onVillageChange)
                            }
                        }
                        EntryField(bilingual(gu, "Search institution name", "સંસ્થાનું નામ શોધો"),
                            search, onSearchChange, 80, benchmarkTag = "kmc_inst_query")
                        if (hasMore) Text(bilingual(gu, "Searching loaded records while syncing.", "સિંક દરમિયાન લોડ થયેલી માહિતીમાં શોધ."), color = InstitutionInk, fontSize = 12.sp)
                    }
                    if (cached) Text(bilingual(gu, "Saved offline records", "ઓફલાઇન સાચવેલી માહિતી"), color = InstitutionInk, fontSize = 12.sp)
                }
            }
            if (notice.isNotBlank()) item("notice") {
                InstitutionDirectoryPanel { Text(notice, color = Color(0xFF087F75)) }
            }
            if (error != null) item("error") {
                InstitutionDirectoryPanel {
                    Text(when (error) {
                        "INSTITUTION_ACCESS_DENIED" -> bilingual(gu, "Directory access unavailable. Sign in again.", "સંસ્થાની માહિતી ઉપલબ્ધ નથી. ફરી લૉગિન કરો.")
                        "INSTITUTION_OFFLINE_NO_CACHE" -> bilingual(gu, "No saved records. Connect once and finish downloading institutions.", "સંગ્રહિત માહિતી નથી. ઇન્ટરનેટ જોડીને સંસ્થાની માહિતી મેળવવાનું પૂર્ણ કરો.")
                        "INSTITUTION_CACHE_WRITE" -> bilingual(gu, "Records loaded, but could not be saved for offline use. Refresh to retry.", "માહિતી મળી છે પરંતુ ઓફલાઇન માટે સાચવી શકાઈ નથી. ફરી પ્રયાસ કરો.")
                        else -> bilingual(gu, "Unable to refresh institutions. Retry when connected.", "સંસ્થાની માહિતી ફરી મેળવી શકાઈ નથી. જોડાણ મળતાં ફરી પ્રયાસ કરો.")
                    } + " [$error]", color = Color(0xFFB42338))
                    TextButton(onClick = onRefresh) { Text(bilingual(gu, "Retry", "ફરી પ્રયાસ કરો")) }
                }
            }
            if (shown.isEmpty() && !loading && error == null) item("empty") {
                InstitutionDirectoryPanel {
                    Text(if (hasMore) bilingual(gu, "No matches in the available records. Refresh to retry.",
                        "ઉપલબ્ધ માહિતીમાં મેળ નથી. ફરી પ્રયાસ કરો.")
                    else bilingual(gu, "No matching institutions.", "મેળ ખાતી સંસ્થા નથી."),
                        color = InstitutionInk)
                }
            }
            items(shown, key = { "institution_${it.id}" }, contentType = { "institution" }) { record ->
                InstitutionListRow(record, tab, gu, distances[record.id], onClick = { onDetails(record) })
            }
            if (loading) item("loading") { LinearProgressIndicator(Modifier.fillMaxWidth(), color = InstitutionBlue) }
        }
        if (!readOnly) ExtendedFloatingActionButton(
            onClick = onAdd,
            modifier = Modifier.align(Alignment.BottomEnd).navigationBarsPadding().padding(16.dp),
            containerColor = Color(0xFF6B48FF), contentColor = Color.White,
            icon = { Icon(Icons.Filled.Add, contentDescription = null) },
            text = { Text(institutionActionLabel(tab, gu, false), fontWeight = FontWeight.SemiBold) }
        )
        }
    }
}

internal val InstitutionBlue = Color(0xFF315CC4)
internal val InstitutionNavy = Color(0xFF142844)
internal val InstitutionPale = Color(0xFFF0F5FC)
internal val InstitutionInk = Color(0xFF505662)
internal val InstitutionEdge = Color(0xFFDCE5EF)

@Composable
internal fun InstitutionDirectoryPanel(content: @Composable ColumnScope.() -> Unit) {
    Surface(Modifier.fillMaxWidth(), color = Color.White, shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, InstitutionEdge), shadowElevation = 2.dp) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(9.dp), content = content)
    }
}

