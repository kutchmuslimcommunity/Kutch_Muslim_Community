package com.kutchmuslim.enterprise.features.publish

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.CancellationException
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.foundation.border
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kutchmuslim.enterprise.R
import com.kutchmuslim.enterprise.core.common.bilingual.BilingualText
import com.kutchmuslim.enterprise.core.common.bilingual.asciiDisplayDigits
import com.kutchmuslim.enterprise.features.religious.InstitutionBlue
import com.kutchmuslim.enterprise.features.religious.InstitutionNavy
import com.kutchmuslim.enterprise.features.religious.InstitutionPale
import com.kutchmuslim.enterprise.features.religious.InstitutionEdge
import com.kutchmuslim.enterprise.features.shared.*

private val PublishPurple = Color(0xFF6B48FF)
private val categoryIcons = listOf(R.drawable.publish_janazah_3d, R.drawable.publish_job_3d, R.drawable.publish_event_3d)
private fun categoryIndex(kind: String) = when (kind) { "job" -> 1; "event" -> 2; else -> 0 }
internal fun publicationTitle(record: PublicRecord, gu: Boolean): String {
    val titleKey = if (record.text("kind") == "death") "nameOfDeceased" else "title"
    return asciiDisplayDigits(BilingualText.fromDocument(record.fields, titleKey).display(if (gu) "gu" else "en")
        .ifBlank { record.first("title", "nameOfDeceased", "text") }
        .ifBlank { bilingual(gu, "Untitled publication", "શીર્ષક વગરનું પ્રકાશન") })
}
private fun statusLabel(status: String, gu: Boolean, direct: Boolean = false) = when (status) {
    "Approved" -> if (direct) bilingual(gu, "Published", "પ્રકાશિત") else bilingual(gu, "Approved", "મંજૂર")
    "Pending" -> bilingual(gu, "Pending", "બાકી")
    "QueuedOffline" -> bilingual(gu, "Queued", "મોકલવાનું બાકી")
    "NeedsAttention" -> bilingual(gu, "Needs attention", "ધ્યાન જરૂરી")
    "Rejected" -> bilingual(gu, "Rejected", "નામંજૂર")
    else -> asciiDisplayDigits(status.ifBlank { bilingual(gu, "Legacy record", "જૂની નોંધ") })
}

/** Presentation only: shares the institutions palette, tabs and header; all requests stay in the screen. */
@Composable
internal fun PublishDashboardUi(state: PublishUiState, actions: PublishUiActions,
                                onBack: () -> Unit, onHome: () -> Unit) {
    val gu = state.gu
    val labels = listOf(bilingual(gu, "Death News", "અવસાન સમાચાર"),
        bilingual(gu, "Job", "નોકરી"), bilingual(gu, "Event", "કાર્યક્રમ"))
    val enabled = !state.busy && !state.fetching
    var detailsId by remember { mutableStateOf<String?>(null) }
    val selected = state.records.firstOrNull { it.id == detailsId }
    val deathState = rememberLazyListState()
    val jobState = rememberLazyListState()
    val eventState = rememberLazyListState()
    val allState = rememberLazyListState()
    val listState = if (state.showAll) allState else listOf(deathState, jobState, eventState)[state.tab]
    Column(Modifier.fillMaxSize().background(InstitutionPale)) {
        Surface(color = InstitutionBlue) {
            Row(Modifier.fillMaxWidth().height(60.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack, enabled = enabled) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, bilingual(gu, "Back", "પાછળ"), tint = Color.White)
                }
                Text(bilingual(gu, "Publish", "પ્રકાશિત કરો"), Modifier.weight(1f), color = Color.White,
                    fontSize = 17.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                IconButton(onClick = actions.onRefresh, enabled = enabled && !state.loading) {
                    Icon(Icons.Filled.Refresh, bilingual(gu, "Refresh", "રિફ્રેશ"),
                        tint = Color.White.copy(alpha = if (state.loading) .45f else 1f))
                }
                IconButton(onClick = onHome, enabled = enabled) {
                    Icon(Icons.Filled.Home, bilingual(gu, "Home", "મુખ્ય પૃષ્ઠ"), tint = Color.White)
                }
            }
        }
        // The icon and label belong to the same selectable tab. Keep the selector visible
        // while the publication list scrolls; no duplicate category tiles.
        Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp)
            .clip(RoundedCornerShape(22.dp)).background(Color(0xFFF0F0F0)).selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            labels.forEachIndexed { index, label ->
                val active = state.tab == index
                Column(Modifier.weight(1f).heightIn(min = 100.dp).clip(RoundedCornerShape(20.dp))
                    .background(PublicationTints[index])
                    .border(if (active) 2.dp else 1.dp, if (active) PublishPurple else Color.Transparent, RoundedCornerShape(20.dp))
                    .testTag("publish_tab_$index")
                    .selectable(selected = active, enabled = enabled, role = Role.Tab,
                        onClick = { actions.onTab(index) }).padding(horizontal = 3.dp, vertical = 7.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center) {
                    Image(painterResource(categoryIcons[index]), contentDescription = null,
                        modifier = Modifier.size(64.dp).clip(RoundedCornerShape(10.dp)),
                        contentScale = ContentScale.Fit)
                    Spacer(Modifier.height(4.dp))
                    Text(label, color = PublicationInk,
                        fontWeight = FontWeight.SemiBold, fontSize = 12.sp,
                        textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            LazyColumn(Modifier.fillMaxSize(), state = listState,
                contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 2.dp, bottom = 100.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                item("heading") {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(bilingual(gu, "My Publications", "મારા પ્રકાશનો"), Modifier.weight(1f), color = PublicationInk,
                            fontWeight = FontWeight.Bold, fontSize = 19.sp)
                        TextButton(onClick = actions.onShowAll, enabled = enabled) {
                            Text(if (state.showAll) bilingual(gu, "By category", "શ્રેણી પ્રમાણે") else bilingual(gu, "View All", "બધા જુઓ"),
                                color = PublishPurple, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                if (state.canReview) item("review") {
                    Button(onClick = actions.onReview, enabled = enabled, colors = publicationActionColors()) {
                        Text(bilingual(gu, "Review pending publications", "બાકી પ્રકાશનોની સમીક્ષા"))
                    }
                }
                if (state.notice.isNotBlank()) item("notice") {
                    Text(state.notice, color = InstitutionBlue, fontSize = 13.sp)
                }
                if (state.error != null) item("error") {
                    PageNotice(bilingual(gu, "Unable to load publications. Refresh to retry.", "પ્રકાશનો મેળવી શકાયા નથી. ફરી પ્રયાસ કરો."), actions.onRefresh)
                }
                if (state.records.isEmpty() && !state.loading && state.error == null) item("empty") {
                    Panel { Text(bilingual(gu, "No publications in this view.", "આ વિભાગમાં કોઈ પ્રકાશન નથી."), color = PublicationInk) }
                }
                items(state.records, key = { "publication_${it.id}" }, contentType = { "publication" }) { record ->
                    PublicationRow(record, gu, enabled) { detailsId = record.id }
                }
                if (state.loading) item("loading") { LinearProgressIndicator(Modifier.fillMaxWidth(), color = InstitutionBlue) }
                if (state.more && !state.loading && state.error == null) item("more") {
                    Button(onClick = actions.onLoadMore, modifier = Modifier.fillMaxWidth(), enabled = enabled, colors = publicationActionColors()) {
                        Text(bilingual(gu, "Load more", "વધુ જુઓ"))
                    }
                }
            }
            Button(onClick = { actions.onHistory(false) }, enabled = enabled,
                modifier = Modifier.align(Alignment.BottomEnd).navigationBarsPadding().padding(16.dp).heightIn(min = 52.dp)
                    .testTag("publish_add").semantics { contentDescription = labels[state.tab] },
                shape = RoundedCornerShape(16.dp), colors = publicationActionColors()) {
                Icon(Icons.Filled.Add, null); Spacer(Modifier.width(8.dp)); Text(labels[state.tab], fontWeight = FontWeight.SemiBold, modifier = Modifier.testTag("publish_add_label"))
            }
        }
    }
    if (selected != null) {
        val direct = selected.text("kind") == "job" && selected.text("publicationMode") == "direct"
        val pending = selected.text("status") == "Pending" || (direct && selected.text("status") == "Approved")
        AlertDialog(onDismissRequest = { detailsId = null },
            title = { Text(publicationTitle(selected, gu)) },
            text = { Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(statusLabel(selected.text("status"), gu, direct), color = PublicationInk)
                val date = asciiDisplayDigits(selected.text("date"))
                if (date.isNotBlank()) Text(date)
                Text(asciiDisplayDigits(BilingualText.fromDocument(selected.fields, "description")
                    .display(if (gu) "gu" else "en").ifBlank { selected.first("description", "text") }))
                if (selected.fields["imageAttached"] == true) {
                    PublicationCachedPhotoUi(selected,gu,actions.loadCachedPhoto)
                }
                if (pending) Row {
                    Button(enabled = enabled, colors = publicationActionColors(), onClick = { detailsId = null; actions.onEdit(selected) }) { Text(bilingual(gu, "Edit", "સુધારો")) }
                    TextButton(enabled = enabled, onClick = { detailsId = null; actions.onDelete(selected) }) { Text(bilingual(gu, "Delete", "દૂર કરો")) }
                }
            } }, confirmButton = { TextButton(onClick = { detailsId = null }) { Text(bilingual(gu, "Close", "બંધ કરો")) } })
    }
}

@Composable
private fun PublicationRow(record: PublicRecord, gu: Boolean, enabled: Boolean, onClick: () -> Unit) {
    val status = record.text("status")
    val (background, foreground) = when (status) {
        "Approved" -> Color(0xFFDDF4E3) to Color(0xFF176B32)
        "Pending" -> Color(0xFFFFEFC5) to Color(0xFF7B4900)
        "Rejected" -> Color(0xFFFFDEDE) to Color(0xFF9C2525)
        else -> Color(0xFFE9EDF4) to InstitutionNavy
    }
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp), color = Color.White,
        border = BorderStroke(1.dp, InstitutionEdge), shadowElevation = 2.dp) {
        Row(Modifier.fillMaxWidth().clickable(enabled = enabled, onClick = onClick).padding(10.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Image(painterResource(categoryIcons[categoryIndex(record.text("kind"))]), null,
                Modifier.size(58.dp).clip(RoundedCornerShape(9.dp)), contentScale = ContentScale.Crop)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(publicationTitle(record, gu), color = PublicationInk, fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                val date = asciiDisplayDigits(record.text("date"))
                if (date.isNotBlank()) Text(date, color = PublicationMuted, fontSize = 12.sp)
            }
            Surface(color = background, shape = RoundedCornerShape(10.dp)) {
                Text(statusLabel(status, gu, record.text("kind") == "job" && record.text("publicationMode") == "direct"), Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                    color = foreground, fontWeight = FontWeight.SemiBold, fontSize = 11.sp, maxLines = 2)
            }
        }
    }
}

/** Decode only the opened detail photo, never a full-resolution list of JPEGs. */
@Composable
private fun PublicationCachedPhotoUi(record: PublicRecord,gu: Boolean,load: suspend (PublicRecord)->ByteArray?) {
    val image by produceState<ImageBitmap?>(null,record.id,record.fields["revision"]) {
        value = null
        try {
            val bytes = load(record) ?: return@produceState
            value = withContext(Dispatchers.Default) {
                val options = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
                android.graphics.BitmapFactory.decodeByteArray(bytes,0,bytes.size,options)
                if (options.outWidth <= 0 || options.outHeight <= 0) return@withContext null
                var sample = 1
                while (maxOf(options.outWidth,options.outHeight)/sample > 720) sample *= 2
                options.inJustDecodeBounds = false; options.inSampleSize = sample
                android.graphics.BitmapFactory.decodeByteArray(bytes,0,bytes.size,options)?.asImageBitmap()
            }
        } catch(e: CancellationException) { throw e }
        catch (_: Exception) { value = null }
    }
    image?.let { bitmap -> Image(bitmap,bilingual(gu,"Publication photo","પ્રકાશનનો ફોટો"),
        modifier = Modifier.fillMaxWidth().heightIn(max = 220.dp).clip(RoundedCornerShape(10.dp)),contentScale = ContentScale.Fit) }
        ?: Text(bilingual(gu,"Photo not downloaded yet. Refresh when connected.","ફોટો હજી ડાઉનલોડ થયો નથી. જોડાઈને રિફ્રેશ કરો."),color = PublicationMuted,fontSize = 12.sp)
}
