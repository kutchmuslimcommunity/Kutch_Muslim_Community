
package com.kutchmuslim.enterprise.features.matrimonial

import androidx.compose.runtime.*
import com.kutchmuslim.enterprise.features.shared.measureDirectoryFilter
import com.kutchmuslim.enterprise.core.localization.LocalKmcLanguage

@Composable
fun KmcMatrimonialScreen(
    onBack: () -> Unit,
    onHome: () -> Unit,
    onEditOwn: () -> Unit = {},
    localOnly: Boolean = false
) {
    val gu = LocalKmcLanguage.current == "gu"

    val repository = remember {
        MatrimonialFirebase(localOnly = localOnly)
    }

    val viewerUid =
        repository.signedInUid()

    var profiles by remember(viewerUid) {
        mutableStateOf<List<MatrimonialProfile>>(
            emptyList()
        )
    }

    var cursor by remember(viewerUid) {
        mutableStateOf<String?>(null)
    }

    var loading by remember(viewerUid) {
        mutableStateOf(false)
    }

    var loaded by remember(viewerUid) {
        mutableStateOf(false)
    }

    var error by remember(viewerUid) {
        mutableStateOf<String?>(null)
    }

    var filters by remember(viewerUid) {
        mutableStateOf(
            MatrimonialFilters()
        )
    }

    var filtersOpen by remember(viewerUid) {
        mutableStateOf(false)
    }

    var selected by remember(viewerUid) {
        mutableStateOf<MatrimonialProfile?>(
            null
        )
    }

    var generation by remember(viewerUid) {
        mutableIntStateOf(0)
    }

    var photoError by remember(viewerUid) { mutableStateOf<String?>(null) }
    var photoLoading by remember(viewerUid) { mutableStateOf(false) }
    var photoRevision by remember(viewerUid) { mutableIntStateOf(0) }
    DisposableEffect(viewerUid) { onDispose { generation++ } }

    fun load(reset: Boolean, force: Boolean = false) {
        if (viewerUid.isBlank()) {
            loaded = true
            error = if (gu) {
                "પ્રોફાઇલ જોવા માટે લૉગિન કરો."
            } else {
                "Please sign in to view profiles."
            }
            return
        }

        if (loading && !reset) return

        if (
            !reset &&
            cursor.isNullOrBlank()
        ) return

        if (reset) {
            generation++
            cursor = null
            if (force) {
                profiles = profiles.map { it.copy(phone = "") }
                if (!localOnly) MatrimonialPhotoRepository.clear(revokeOffline = false)
                photoRevision++
            }
        }

        val serial = generation
        val nextCursor =
            if (reset) null else cursor

        loading = true
        error = null

        val previousPage = if (reset) emptyList() else profiles
        repository.loadProfiles(nextCursor, force = force, onAccessRevoked = {
            if (serial == generation) {
                profiles = emptyList(); cursor = null; selected = null
                MatrimonialPhotoRepository.clear()
                generation++
                loading = false
                error = "MATRIMONIAL_ACCESS_REVOKED"
            }
        }, onSettled = {
            if (serial == generation && repository.signedInUid() == viewerUid) loading = false
        }) {
                page, problem ->

            if (
                serial != generation ||
                repository.signedInUid() !=
                viewerUid
            ) {
                return@loadProfiles
            }

            loaded = true

            if (page != null) {
                profiles = (
                        if (reset) {
                            page.profiles
                        } else {
                            page.profiles.mapTo(HashSet()) { it.uid }.let { incoming ->
                                previousPage.filterNot { old -> old.uid in incoming } + page.profiles
                            }
                        }
                        ).distinctBy {
                        it.uid
                    }

                cursor = page.nextCursor
                error = null
            } else {
                error = problem
                    ?: "Unable to load profiles."
            }
        }
    }

    LaunchedEffect(viewerUid) {
        load(reset = true)
    }

    val visible = remember(profiles, filters, viewerUid) {
        measureDirectoryFilter("matrimonial", profiles.size) { profiles.filter { !it.own && filters.accepts(it, viewerUid) } }
    }
    // Prioritize the selected tab and own listing; the other tab is loaded on demand.
    val photoIds = remember(profiles, visible, selected) {
        (listOfNotNull(selected?.uid) + profiles.filter { it.own }.map { it.uid } + visible.map { it.uid }).distinct()
    }
    var photos by remember(viewerUid) { mutableStateOf(if (localOnly) emptyMap() else MatrimonialPhotoRepository.cached(photoIds)) }
    var handledRevision by remember(viewerUid) { mutableIntStateOf(0) }
    LaunchedEffect(viewerUid, photoIds, photoRevision) {
        if (localOnly) return@LaunchedEffect
        val force = handledRevision != photoRevision
        handledRevision = photoRevision
        val cached = MatrimonialPhotoRepository.cached(photoIds)
        photos = cached
        photoError = null
        if (photoIds.isEmpty()) { photoLoading = false; return@LaunchedEffect }
        try {
            var refresh = force
            while (true) {
                val requested = if (refresh) photoIds else photoIds.filterNot(MatrimonialPhotoRepository.cached(photoIds)::containsKey)
                photoLoading = requested.isNotEmpty()
                requested.chunked(15).forEach { batch ->
                    val result = MatrimonialPhotoRepository.load(batch, force = refresh)
                    if (repository.signedInUid() == viewerUid) {
                        photos = photos.filterKeys { it !in batch } + result.urls
                        if (result.error != null) photoError = result.error
                    }
                }
                photoLoading = false
                // Refresh authorization while the screen stays open; no network on every revisit.
                kotlinx.coroutines.delay(90_000)
                refresh = true
                photoError = null
            }
        } finally { photoLoading = false }
    }
    // If a list batch used the bounded one-image fallback, retrieve the rest of the
    // authorized gallery on demand rather than transferring every gallery on entry.
    val selectedUid = selected?.uid
    val selectedPhotos = selectedUid?.let { photos[it] }.orEmpty()
    val needsInlineGallery = selectedUid != null && selectedPhotos.isNotEmpty() && selectedPhotos.all(MatrimonialPhotoRepository::isInline)
    LaunchedEffect(viewerUid, selectedUid, needsInlineGallery, photoRevision) {
        if (!localOnly && selectedUid != null && needsInlineGallery) {
            val result = MatrimonialPhotoRepository.load(listOf(selectedUid), force = true, inline = true)
            if (repository.signedInUid() == viewerUid && selected?.uid == selectedUid) {
                val gallery = result.urls[selectedUid].orEmpty()
                if (gallery.isNotEmpty()) photos = photos + (selectedUid to gallery.distinct().take(6))
                if (result.error != null) photoError = result.error
            }
        }
    }
    val displayPhotos = if (localOnly) emptyMap() else MatrimonialPhotoRepository.cached(photoIds) + photos
    val viewed = selected?.let { previous -> profiles.firstOrNull { it.uid == previous.uid } }
    if (selected != null && viewed == null) {
        LaunchedEffect(selected) { selected = null }
    }
    if (viewed != null) {
        androidx.activity.compose.BackHandler { selected = null }
        MatrimonialFullProfile(viewed, gu, { selected = null }, onHome, onEditOwn, displayPhotos[viewed.uid].orEmpty(), photoLoading, photoError) { photoRevision++ }
        return
    }
    MatrimonialPageUi(
        gu = gu,
        profiles = profiles,
        visible = visible,
        filters = filters,
        filtersOpen = filtersOpen,
        photos = displayPhotos,
        photoError = photoError,
        loading = loading,
        loaded = loaded,
        error = error,
        hasMore =
            !cursor.isNullOrBlank(),
        onFiltersChange = {
            filters = it
        },
        onFiltersOpen = {
            filtersOpen = it
        },
        onSelected = {
            selected = it
        },
        onClear = {
            filters = MatrimonialFilters(gender = filters.gender)
        },
        onRefresh = {
            load(reset = true, force = true)
        },
        onMore = {
            load(reset = false)
        },
        onBack = onBack,
        onHome = onHome
    )
}
