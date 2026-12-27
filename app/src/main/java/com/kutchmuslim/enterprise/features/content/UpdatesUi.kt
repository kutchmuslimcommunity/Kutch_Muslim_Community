package com.kutchmuslim.enterprise.features.content

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.kutchmuslim.enterprise.features.shared.*

/** UI-only component: no Firestore queries, Firebase SDK or navigation decisions. */
@Composable
internal fun UpdatesPageUi(
    tab: Int,
    onTabChanged: (Int) -> Unit,
    updates: List<CommunityUpdate>,
    loading: Boolean,
    more: Boolean,
    error: String?,
    onRefresh: () -> Unit,
    onLoadMore: () -> Unit,
    onOpenImage: (String) -> Unit,
    onBack: () -> Unit,
    onHome: () -> Unit
) {
    val gu = isGujarati()
    MemberScreen("Latest Updates", "તાજેતરના સમાચાર", onBack, onHome) {
        Tabs(
            listOf(
                bilingual(gu, "All", "બધા"), bilingual(gu, "Death", "અવસાન"),
                bilingual(gu, "Events", "કાર્યક્રમો"), bilingual(gu, "News", "સમાચાર")
            ), tab, onTabChanged
        )
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item("refresh") {
                Row(modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(bilingual(gu,
                        "Approved updates: ${updates.size} loaded",
                        "મંજૂર સમાચાર: ${updates.size} લોડ થયેલ"),
                        color = KmcMuted)
                    TextButton(onClick = onRefresh, enabled = !loading) {
                        Text(bilingual(gu, "Refresh", "રિફ્રેશ"))
                    }
                }
            }
            if (error != null) item("error") { PageNotice(error, onRefresh) }
            if (!loading && error == null && updates.isEmpty()) item("empty") {
                PageNotice(bilingual(gu, "No approved updates yet.", "હાલમાં કોઈ મંજૂર સમાચાર નથી."))
            }
            items(updates, key = { it.id }) { update ->
                Panel {
                    val emoji = when (update.type.lowercase()) {
                        "death" -> "🕊️"; "event" -> "📅"; else -> "📰"
                    }
                    Heading("$emoji  ${update.title}")
                    Detail(bilingual(gu, "Date", "તારીખ"), update.date)
                    if (update.description.isNotBlank()) Text(update.description, modifier = Modifier.directoryBenchmarkTag("kmc_offline_update"), color = KmcInk)
                    Detail(bilingual(gu, "Location", "સ્થળ"), update.location)
                    if (update.imageUrl.startsWith("https://")) {
                        OutlinedButton(onClick = { onOpenImage(update.imageUrl) }) {
                            Text(bilingual(gu, "View photo", "ફોટો જુઓ"), color = KmcBlue)
                        }
                    }
                }
            }
            if (loading) item("loading") {
                LinearProgressIndicator(Modifier.fillMaxWidth(), color = KmcBlue)
            }
            if (more && !loading) item("more") {
                OutlinedButton(onClick = onLoadMore, modifier = Modifier.fillMaxWidth()) {
                    Text(bilingual(gu, "Load more updates", "વધુ સમાચાર જુઓ"))
                }
            }
        }
    }
}
