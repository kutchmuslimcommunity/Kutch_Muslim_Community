
package com.kutchmuslim.enterprise.features.emergency.blood

import androidx.compose.runtime.*
import androidx.compose.foundation.lazy.LazyListScope
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.functions.FirebaseFunctions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeout

internal class BloodScreenState(
    private val verifiedUid: String, val localOnly: Boolean = false
) {
    var filters by mutableStateOf(BloodFilters())
        private set

    var repository by mutableStateOf(
        BloodRepository(verifiedUid, filters, localOnly)
    )
        private set

    fun applyFilters(next: BloodFilters) {
        if (next == filters) return

        filters = next
        repository = BloodRepository(verifiedUid, filters, localOnly)
    }

    var facets by mutableStateOf<List<BloodFacet>>(emptyList())
        private set
    var facetsLoading by mutableStateOf(true)
        private set
    var facetsError by mutableStateOf(false)
        private set
    var facetRefresh by mutableIntStateOf(0)
        private set

    suspend fun loadFacets() {
        if (localOnly) { facetsLoading = false; return }
        facetsLoading = true
        facetsError = false
        facets = emptyList()
        val refresh = facetRefresh
        try {
            val combinations = linkedSetOf<BloodFacet>()
            val seen = mutableSetOf<String>()
            var cursor: String? = null
            do {
                check(FirebaseAuth.getInstance().currentUser?.uid == verifiedUid)
                val args = mutableMapOf<String, Any>("type" to "blood", "limit" to 25, "bloodFacetsOnly" to true)
                cursor?.let { args["cursor"] = it }
                val result = withTimeout(35_000L) {
                    FirebaseFunctions.getInstance("asia-south1").getHttpsCallable("listCommunityCensusDiscoveriesV3")
                        .call(args).await().data as? Map<*, *> ?: error("Invalid facet response")
                }
                val rows = result["facets"] as? List<*> ?: error("Missing facets")
                for (row in rows) {
                    val map = row as? Map<*, *> ?: continue
                    val group = map["bloodGroup"] as? String ?: continue
                    if (!Regex("^(A|B|AB|O)[+-]$").matches(group)) continue
                    combinations.add(BloodFacet(group, map["taluka"] as? String ?: "", map["cityVillage"] as? String ?: ""))
                }
                cursor = (result["cursor"] as? String)?.takeIf(String::isNotBlank)
                if (cursor != null) check(seen.add(cursor))
            } while (cursor != null)
            if (refresh != facetRefresh || FirebaseAuth.getInstance().currentUser?.uid != verifiedUid) return
            facets = combinations.toList()
            val current = filters
            // A refreshed directory may no longer contain a selected combination.
            if (current.active && facets.none { (current.bloodGroup.isBlank() || it.group == current.bloodGroup) &&
                    (current.taluka.isBlank() || it.taluka == current.taluka) &&
                    (current.cityVillage.isBlank() || it.city == current.cityVillage) }) applyFilters(BloodFilters())
        } catch (e: kotlinx.coroutines.TimeoutCancellationException) {
            if (refresh == facetRefresh) facetsError = true
        } catch (e: CancellationException) { throw e }
        catch (e: Exception) { if (refresh == facetRefresh) facetsError = true }
        finally { if (refresh == facetRefresh) facetsLoading = false }
    }

    var photoRefresh by mutableIntStateOf(0)
        private set

    fun refresh() {
        repository.refresh()
        photoRefresh++
        facetRefresh++
    }

    fun loadMore() = repository.load()
}

@Composable
internal fun rememberBloodScreenState(
    verifiedUid: String, localOnly: Boolean = false
): BloodScreenState {
    val state = remember(verifiedUid) {
        BloodScreenState(verifiedUid, localOnly)
    }

    LaunchedEffect(state.repository) {
        state.repository.load()
    }

    // A rare filter can produce an empty scan page before the first match.
    // Follow the bounded server cursor until a result or true end is reached.
    val repository = state.repository
    LaunchedEffect(repository, repository.loading, repository.loaded, repository.hasMore, repository.donors.size, repository.error) {
        if (state.filters.active && repository.loaded && !repository.loading && repository.hasMore &&
            repository.donors.isEmpty() && repository.error == null) repository.load()
    }
    LaunchedEffect(state.facetRefresh) { state.loadFacets() }

    return state
}

@Composable
internal fun BloodScreen(
    state: BloodScreenState,
    gu: Boolean,
    header: LazyListScope.() -> Unit
) {
    BloodDirectoryUi(
        gu = gu,
        header = header,
        donors = state.repository.donors.toList(),
        filters = state.filters,
        facets = if (state.localOnly) state.repository.donors.map { BloodFacet(it.bloodGroup, it.taluka, it.village) }.distinct() else state.facets,
        facetsLoading = state.facetsLoading,
        facetsError = state.facetsError,
        loading = state.repository.loading,
        error = state.repository.error,
        hasMore = state.repository.hasMore,
        onApplyFilters = state::applyFilters,
        onRefresh = state::refresh,
        photoRefresh = state.photoRefresh,
        onLoadMore = state::loadMore, localOnly = state.localOnly
    )
}
