package com.kutchmuslim.enterprise.features.profile

import java.util.Calendar

/** Structured records stay in the owner's specialized Firestore document. */
internal fun structuredRecords(source: Map<String, Any?>, key: String): List<Map<String, String>> =
    (source[key] as? List<*>)?.mapNotNull { item ->
        val raw = item as? Map<*, *> ?: return@mapNotNull null
        raw.entries.mapNotNull entry@{ (k, v) ->
            val name = k as? String ?: return@entry null
            name to (v?.toString().orEmpty())
        }.toMap()
    }.orEmpty().take(30)

internal fun recordsFor(
    type: String, key: String, saved: Map<String, Any?>,
    drafts: Map<String, List<Map<String, String>>>
): List<Map<String, String>> = drafts["$type.$key"] ?: structuredRecords(saved, key)
