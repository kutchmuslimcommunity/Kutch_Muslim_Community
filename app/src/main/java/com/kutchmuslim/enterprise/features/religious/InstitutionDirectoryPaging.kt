package com.kutchmuslim.enterprise.features.religious

import com.kutchmuslim.enterprise.features.shared.PublicRecord

/** Traverse document-ID cursors before calling a list complete; never infer completion from an empty page. */
internal suspend fun collectInstitutionPages(
    fetch: suspend (String) -> Pair<List<PublicRecord>, String?>,
    onProgress: (List<PublicRecord>) -> Unit,
    maxPages: Int = 500
): List<PublicRecord> {
    val collected = LinkedHashMap<String, PublicRecord>()
    val visited = HashSet<String>()
    var cursor = ""
    repeat(maxPages) { index ->
        check(visited.add(cursor)) { "Repeated institution cursor" }
        val (rows, next) = fetch(cursor)
        rows.forEach { collected[it.id] = it }
        if (next == null) return collected.values.toList()
        if (index == 0 || index % 5 == 0) onProgress(collected.values.toList())
        cursor = next
    }
    error("Institution scan limit reached")
}
