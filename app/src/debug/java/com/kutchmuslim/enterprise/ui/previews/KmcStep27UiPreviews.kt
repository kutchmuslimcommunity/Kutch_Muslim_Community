package com.kutchmuslim.enterprise.ui.previews

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.tooling.preview.Preview
import com.kutchmuslim.enterprise.core.designsystem.KutchTheme
import com.kutchmuslim.enterprise.core.localization.LocalKmcLanguage
import com.kutchmuslim.enterprise.features.family.FamilyGraph
import com.kutchmuslim.enterprise.features.family.FamilyTreeUi
import com.kutchmuslim.enterprise.features.publish.PublishUi
import com.kutchmuslim.enterprise.features.publish.PublishUiActions
import com.kutchmuslim.enterprise.features.publish.PublishUiState
import com.kutchmuslim.enterprise.features.religious.ReligiousDirectoryUi
import com.kutchmuslim.enterprise.features.shared.PublicRecord

// DEBUG-ONLY sample data for Android Studio visual previews; not included in release APK/AAB.
private val noop: () -> Unit = {}

@Preview(name = "Publish — Gujarati", widthDp = 360, heightDp = 780, showBackground = true)
@Composable
private fun PublishPreview() {
    KutchTheme {
        CompositionLocalProvider(LocalKmcLanguage provides "gu") {
            PublishUi(
                state = PublishUiState(
                    gu = true, tab = 2, history = false, showAll = false, canReview = false,
                    contactConsent = false, busy = false, fetching = false,
                    notice = "", values = emptyMap(), bilingualFields = emptyMap(),
                    isEditing = false, hasPhoto = false,
                    records = emptyList(), loading = false, more = false, error = null
                ),
                actions = PublishUiActions(
                    onReview = noop, onTab = {}, onHistory = {}, onShowAll = noop, onEdit = {}, onDelete = {},
                    onRefresh = noop, onLoadMore = noop, onField = { _, _ -> },
                    onCounterpart = { _, _ -> },
                    onLookupMember = noop, onContactConsent = {}, onDate = noop,
                    onPhoto = noop, onCancelEdit = noop, onSubmit = noop
                ), onBack = noop, onHome = noop
            )
        }
    }
}

@Preview(name = "Family Tree — English", widthDp = 360, heightDp = 780, showBackground = true)
@Composable
private fun FamilyPreview() {
    val family = FamilyGraph(listOf(
        mapOf<String, Any?>("memberId" to "12345678", "name" to "Example", "surname" to "Member",
            "fatherAadhaar" to "12345679", "fatherName" to "Example Father")
    ))
    KutchTheme {
        CompositionLocalProvider(LocalKmcLanguage provides "en") {
            FamilyTreeUi(
                gu = false, root = "12345678", selfId = "12345678", search = "",
                graph = family, busy = false, error = null, notice = null,
                onSearchChange = {}, onSearch = noop, onMyFamily = noop,
                onRefresh = noop, onSelectRelative = {}, onBack = noop, onHome = noop
            )
        }
    }
}

@Preview(name = "Masjid — English", widthDp = 360, heightDp = 780, showBackground = true)
@Composable
private fun ReligiousPreview() {
    val list = listOf(PublicRecord("sample-masjid", mapOf(
        "name" to "Sample Masjid", "taluka" to "Bhuj", "cityVillage" to "Bhuj",
        "fajrJamat" to "6:00 AM", "zuhrJamat" to "1:00 PM"
    )))
    KutchTheme {
        CompositionLocalProvider(LocalKmcLanguage provides "en") {
            ReligiousDirectoryUi(
                gu = false, tab = 0, taluka = "", village = "", search = "",
                rows = list, shown = list, loading = false, error = null,
                statistics = listOf(1L, 0L, 0L), totalsError = false,
                notice = "", hasMore = false, onMore = noop,
                onTabChange = {}, onTalukaChange = {}, onVillageChange = {},
                onSearchChange = {}, onRefresh = noop, onDetails = {},
                onDirections = { _, _ -> },
                onAdd = noop, onBack = noop, onHome = noop
            )
        }
    }
}
