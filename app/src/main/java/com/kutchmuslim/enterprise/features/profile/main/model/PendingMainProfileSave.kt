package com.kutchmuslim.enterprise.features.profile

import java.util.UUID

internal data class PendingMainProfileSave(
    val baseline: MainProfileEditBaseline,
    val main: Map<String, Any>,
    val bilingual: Map<String, Map<String, String>>,
    val specialized: List<Map<String, Any?>>,
    val modifiedTypes: List<String>,
    val token: String = UUID.randomUUID().toString()
)
