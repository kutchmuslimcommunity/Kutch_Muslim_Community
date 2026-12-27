package com.kutchmuslim.enterprise.features.content

import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import com.kutchmuslim.enterprise.features.shared.PublicRecord
import com.kutchmuslim.enterprise.features.shared.localizedFirst

/** State/data coordinator; edit UpdatesUi.kt for layout-only changes. */
@Composable
fun KmcUpdatesScreen(onBack: () -> Unit, onHome: () -> Unit, initial: String = "all", localUid: String? = null) {
    val context = LocalContext.current
    val types = listOf("all", "death", "event", "news")
    var tab by remember(initial) { mutableIntStateOf(types.indexOf(initial).coerceAtLeast(0)) }
    val type = types[tab]
    if (localUid != null) {
        var rows by remember(localUid) { mutableStateOf<List<com.kutchmuslim.enterprise.features.home.HomeUpdate>>(emptyList()) }
        var loading by remember(localUid) { mutableStateOf(true) }
        var retry by remember(localUid) { mutableIntStateOf(0) }
        LaunchedEffect(localUid, retry) {
            loading = true
            rows = com.kutchmuslim.enterprise.features.home.HomeRepository(context.applicationContext).readCachedApprovedNews(localUid).orEmpty()
            loading = false
        }
        val gu = com.kutchmuslim.enterprise.features.shared.isGujarati()
        val language = if (gu) "gu" else "en"
        UpdatesPageUi(tab = tab, onTabChanged = { tab = it },
            updates = rows.filter { type == "all" || it.type.equals(type, true) }.map {
                CommunityUpdate(id = it.id, type = it.type, title = it.title.display(language).ifBlank { it.type }, date = "", description = it.displayText(language), imageUrl = "", location = "")
            }, loading = loading, more = false, error = if (!loading && rows.isEmpty()) if (gu) "સંગ્રહિત સમાચાર નથી. ઇન્ટરનેટ જોડો." else "No saved updates. Connect to check for news." else null,
            onRefresh = { retry++ }, onLoadMore = {}, onOpenImage = {}, onBack = onBack, onHome = onHome)
        return
    }
    val pages = remember(type) { UpdatesRepository.pages(type) }
    LaunchedEffect(pages) { pages.load() }
    val language = if (com.kutchmuslim.enterprise.features.shared.isGujarati()) "gu" else "en"
    UpdatesPageUi(
        tab = tab,
        onTabChanged = { tab = it },
        updates = pages.rows.filter { it.isPublic() }.map { it.asCommunityUpdate(language) },
        loading = pages.loading,
        more = pages.more,
        error = pages.error,
        onRefresh = pages::refresh,
        onLoadMore = pages::load,
        onOpenImage = { url ->
            if (url.startsWith("https://")) {
                runCatching {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                }
            }
        },
        onBack = onBack,
        onHome = onHome
    )
}

private fun PublicRecord.asCommunityUpdate(language: String) = CommunityUpdate(
    id = id,
    type = text("type"),
    title = localizedFirst(language, "title", "nameOfDeceased", "type"),
    date = first("date", "eventDate"),
    // Published articles have a separate sanitized description. Old records fall back to text.
    description = localizedFirst(language, "description", "text", "message"),
    imageUrl = first("image", "imageUrl"),
    location = localizedFirst(language, "cityVillage", "taluka")
)
