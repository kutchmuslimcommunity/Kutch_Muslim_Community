package com.kutchmuslim.enterprise.features.shared

/** Original sync time, separate from request settlement and connectivity hints. */
internal enum class DirectoryReadOrigin { SAVED, SERVER }

internal data class DirectoryReadState(
    val origin: DirectoryReadOrigin,
    val savedAtMillis: Long
)

/** Freshness never extends retention; future dates fail closed. */
internal object DirectoryCachePolicy {
    private const val HOUR_MS = 60L * 60 * 1000
    fun retentionMillis(callable: String, args: Map<String, Any>): Long =
        if (callable == "listCommunityCensusDiscoveriesV3" || callable == "listCommunityLeadershipV2")
            HOUR_MS else 24 * HOUR_MS

    fun retained(savedAt: Long, now: Long, retentionMillis: Long): Boolean =
        savedAt > 0 && now >= savedAt && now - savedAt <= retentionMillis
}
