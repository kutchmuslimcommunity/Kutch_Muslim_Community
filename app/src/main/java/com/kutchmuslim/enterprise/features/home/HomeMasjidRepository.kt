package com.kutchmuslim.enterprise.features.home

import android.util.Log
import com.google.firebase.firestore.FieldPath
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.functions.FirebaseFunctions
import com.google.firebase.functions.FirebaseFunctionsException
import com.kutchmuslim.enterprise.features.shared.PublicRecord

/**
 * Home-only source for the closest Masjid. Prefer the reviewed paged V2 directory.
 * The separately deployed Flutter database is supported when the staging-only V2
 * directory does not exist or is disabled. Do not bypass an access-denied response.
 *
 * The legacy bridge is a development compatibility path, not the final scalable
 * location-indexed/public-projection backend. No private user documents are read.
 */
internal object HomeMasjidRepository {
    private const val CACHE_MS = 7L * 24 * 60 * 60 * 1000
    private const val PAGE_SIZE = 40
    private const val MAX_RECORDS = 5000
    private var cachedAt = 0L
    private var cached: List<PublicRecord>? = null
    private val fields = setOf(
        "name", "masjidName", "bilingualFields", "latitude", "longitude",
        "fajrJamat", "zuhrJamat", "asrJamat", "maghribJamat", "ishaJamat", "jumaJamat"
    )

    private fun publicRecord(id: String, values: Map<String, Any?>): PublicRecord =
        PublicRecord(id, values.filterKeys { it in fields })

    fun load(force: Boolean = false, done: (List<PublicRecord>?, String?) -> Unit) {
        val prior = cached
        if (!force && prior != null && System.currentTimeMillis() - cachedAt < CACHE_MS) {
            done(prior, null)
            return
        }
        fun complete(rows: List<PublicRecord>) {
            cached = rows
            cachedAt = System.currentTimeMillis()
            done(rows, null)
        }
        fun error(message: String) = done(prior, message)

        // The original Flutter app reads the `masjids` collection. Read it in
        // bounded pages, filter out non-public records, and keep only Home fields.
        fun loadLegacy() {
            val db = FirebaseFirestore.getInstance()
            val gathered = ArrayList<PublicRecord>()
            var scanned = 0
            fun page(after: DocumentSnapshot?) {
                var query: Query = db.collection("masjids")
                    .orderBy(FieldPath.documentId()).limit(100)
                if (after != null) query = query.startAfter(after)
                query.get().addOnSuccessListener { snapshot ->
                    if (snapshot.metadata.isFromCache && prior == null) {
                        error("Masjid directory needs an internet connection")
                        return@addOnSuccessListener
                    }
                    scanned += snapshot.size()
                    for (doc in snapshot.documents) {
                        val values = doc.data.orEmpty()
                        val status = values["status"]?.toString()?.trim()?.lowercase().orEmpty()
                        if (status in setOf("", "approved", "published", "active")) {
                            gathered += publicRecord(doc.id, values)
                        }
                    }
                    if (snapshot.size() == 100) {
                        if (scanned >= MAX_RECORDS) {
                            error("Masjid directory is too large for exact nearby lookup")
                        } else page(snapshot.documents.last())
                    } else complete(gathered)
                }.addOnFailureListener {
                    Log.w("KMCHomeMasjid", "Legacy masjids read failed", it)
                    error("Unable to load Masjid directory")
                }
            }
            page(null)
        }

        val functions = FirebaseFunctions.getInstance("asia-south1")
        val gathered = ArrayList<PublicRecord>()
        fun page(cursor: String, pageNumber: Int) {
            functions.getHttpsCallable("listCommunityInstitutionsV2")
                .call(mapOf("category" to "masjids", "cursor" to cursor, "limit" to PAGE_SIZE))
                .addOnSuccessListener { response ->
                    val payload = response.data as? Map<*, *>
                    val items = payload?.get("records") as? List<*>
                    if (items == null) {
                        error("Invalid Masjid directory response")
                        return@addOnSuccessListener
                    }
                    items.forEach { item ->
                        val values = item as? Map<*, *> ?: return@forEach
                        val id = values["id"] as? String ?: return@forEach
                        val safe = values.entries.mapNotNull { (k, v) ->
                            if (k is String) k to v else null
                        }.toMap()
                        gathered += publicRecord(id, safe)
                    }
                    val next = payload["cursor"] as? String
                    when {
                        next == null -> complete(gathered)
                        next == cursor || pageNumber >= (MAX_RECORDS / PAGE_SIZE) ->
                            error("Masjid directory is too large for exact nearby lookup")
                        else -> page(next, pageNumber + 1)
                    }
                }
                .addOnFailureListener { failure ->
                    val code = (failure as? FirebaseFunctionsException)?.code
                    Log.w("KMCHomeMasjid", "V2 Masjid directory failed: $code")
                    when (code) {
                        FirebaseFunctionsException.Code.NOT_FOUND,
                        FirebaseFunctionsException.Code.UNIMPLEMENTED,
                        FirebaseFunctionsException.Code.FAILED_PRECONDITION -> loadLegacy()
                        else -> error(when (code) {
                            FirebaseFunctionsException.Code.UNAUTHENTICATED -> "Sign in required for Masjid directory"
                            FirebaseFunctionsException.Code.PERMISSION_DENIED -> "Masjid directory access denied; check account and App Check"
                            else -> "Unable to load Masjid directory"
                        })
                    }
                }
        }
        page("", 1)
    }
}
