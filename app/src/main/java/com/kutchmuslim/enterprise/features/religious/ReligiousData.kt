package com.kutchmuslim.enterprise.features.religious

import com.kutchmuslim.enterprise.features.shared.PublicRecord

/** Paginated, privacy-reviewed institution directory. No direct Firestore client access. */
internal object ReligiousData {

    fun load(
        collection: String,
        cursor: String = "",
        force: Boolean = false,
        onSettled: () -> Unit = {},
        onAccessRevoked: () -> Unit = {},
        done: (List<PublicRecord>?, String?, String?) -> Unit
    ) {
        if (collection !in setOf("masjids", "madresas", "trusts")) {
            done(null, null, "Institution category is unavailable")
            onSettled()
            return
        }
        com.kutchmuslim.enterprise.features.shared.OfflineDirectoryLoader.request(
            callable = "listCommunityInstitutionsV2",
            args = mapOf("category" to collection, "cursor" to cursor, "limit" to 30),
            force = force,
            onSettled = onSettled,
            onAccessRevoked = onAccessRevoked,
            onSuccess = success@{ payload ->
                val raw = payload["records"] as? List<*>
                if (raw == null) {
                    done(null, null, "Invalid institution directory response")
                    return@success
                }
                val records = raw.mapNotNull { item ->
                    val row = item as? Map<*, *> ?: return@mapNotNull null
                    val id = row["id"] as? String ?: return@mapNotNull null
                    val fields = row.entries.mapNotNull { (k, v) ->
                        if (k is String) k to v else null
                    }.toMap()
                    PublicRecord(id, fields)
                }
                val next = (payload["cursor"] as? String)?.takeIf { it.isNotBlank() }
                done(records, next, null)
            },
            onFailure = { message -> done(null, null, message) }
        )
    }

    fun invalidate(collection: String) {
        // Cache refresh is handled by the request's force=true parameter.
    }
}

