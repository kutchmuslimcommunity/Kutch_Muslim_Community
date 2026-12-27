package com.kutchmuslim.enterprise.features.bilingual

import android.os.Build
import com.google.firebase.functions.FirebaseFunctions
import com.kutchmuslim.enterprise.core.common.bilingual.BilingualText
import kotlinx.coroutines.tasks.await

/**
 * Reusable, non-UI conversion service. Names use phonetic script conversion
 * where the device supports it; otherwise request a server-side suggestion.
 * Descriptions use server-side meaning-based translation. No text is logged.
 * A failure returns null, never a fabricated translation.
 */
internal class BilingualConversionRepository(
    private val functions: FirebaseFunctions = FirebaseFunctions.getInstance("asia-south1")
) {
    suspend fun suggest(original: String, kind: String = "name"): String? {
        val draft = BilingualText.fromInput(original)
        if (draft.sourceLanguage !in setOf("en", "gu")) return null

        if (kind in setOf("name", "place") && Build.VERSION.SDK_INT >= 29) {
            val local = runCatching {
                val id = if (draft.sourceLanguage == "en") "Latin-Gujarati" else "Gujarati-Latin"
                val available = android.icu.text.Transliterator.getAvailableIDs().toList()
                if (id !in available) null else
                    android.icu.text.Transliterator.getInstance(id).transliterate(draft.originalText)
            }.getOrNull()
            if (local != null && draft.withSuggestion(local).counterpartStatus == "suggested") {
                return local.trim()
            }
        }

        return runCatching {
            val data = functions.getHttpsCallable("suggestCommunityBilingualTextV2")
                .call(mapOf("text" to draft.originalText, "kind" to kind)).await().data as? Map<*, *>
            val result = (data?.get("suggestion") as? String).orEmpty().trim()
            result.takeIf {
                draft.withSuggestion(it).counterpartStatus == "suggested"
            }
        }.getOrNull()
    }
}
