package com.kutchmuslim.enterprise.features.shared

import androidx.compose.runtime.*
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.Source

internal data class PublicRecord(val id:String,val fields:Map<String,Any?>) {
    fun text(key:String)=fields[key]?.toString().orEmpty()
    fun isPublic() = text("status").trim().lowercase() in setOf("", "approved", "published", "active")
    fun first(vararg keys:String)=keys.firstNotNullOfOrNull {
        fields[it]?.toString()?.takeIf(String::isNotBlank)
    }.orEmpty()
}

/**
 * Hydrate a previously fetched Firestore page first, then reconcile it with one
 * authoritative server page. A provisional cache hit must not advance the cursor
 * or permit the next page request while this page is still being reconciled.
 */
internal class FirestorePages(private val source: () -> Query) {
    val rows = mutableStateListOf<PublicRecord>()
    var loading by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var fromCache by mutableStateOf(false)
        private set
    var more by mutableStateOf(true)
        private set

    private var last: DocumentSnapshot? = null
    private var generation = 0
    private var inFlight = false

    fun refresh() {
        // Discard callbacks from an earlier refresh, but keep visible rows until replacement.
        generation++
        inFlight = false
        loading = false
        last = null
        more = true
        error = null
        load()
    }

    fun load() {
        if (inFlight || !more) return
        inFlight = true
        loading = true
        error = null
        val request = ++generation
        val pageStart = last
        val baseRows = if (pageStart == null) emptyList() else rows.toList()
        var query = source().limit(20)
        pageStart?.let { query = query.startAfter(it) }
        var serverCompleted = false

        fun apply(documents: List<DocumentSnapshot>, cached: Boolean) {
            if (request != generation) return
            // Replace this page (not append twice) if a server result supersedes cache.
            val seen = baseRows.mapTo(HashSet<String>()) { it.id }
            val merged = baseRows.toMutableList()
            for (doc in documents) {
                if (seen.add(doc.id)) merged.add(PublicRecord(doc.id, doc.data.orEmpty()))
            }
            rows.clear()
            rows.addAll(merged)
            last = documents.lastOrNull() ?: pageStart
            more = documents.size == 20
            fromCache = cached
            // The cache is immediately visible, but pagination remains locked
            // until the server request finishes or reports that it is offline.
            loading = false
            if (!cached) inFlight = false
        }

        query.get(Source.CACHE).addOnSuccessListener { snapshot ->
            if (request == generation && !serverCompleted && snapshot.documents.isNotEmpty()) {
                apply(snapshot.documents, cached = true)
            }
        }
        query.get(Source.SERVER).addOnSuccessListener { snapshot ->
            serverCompleted = true
            if (request == generation) apply(snapshot.documents, cached = false)
        }.addOnFailureListener { failure ->
            serverCompleted = true
            if (request == generation) {
                inFlight = false
                loading = false
                if (rows.isEmpty()) error = failure.localizedMessage ?: "Unable to load"
            }
        }
    }
}

// The unused legacy MemberProjectionPages adapter was retired in Step 16.
// Leadership uses the consent-aware listCommunityLeadershipV2 callable.
// Career/Matrimonial use listCommunityCensusDiscoveriesV3.
