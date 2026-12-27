package com.kutchmuslim.enterprise.features.religious

import com.kutchmuslim.enterprise.features.shared.DirectoryNetworkReads

/** Aggregate counts only; independent of the directory's current page. */
internal object InstitutionStatisticsRepository {
    suspend fun fetch(uid: String, force: Boolean): List<Long> {
        check(InstitutionSubmissionRepository.isCurrentMember(uid))
        val result = DirectoryNetworkReads.read(uid, "getCommunityInstitutionTotalsV1",
            emptyMap(), share = !force)
        check(InstitutionSubmissionRepository.isCurrentMember(uid))
        return institutionCategories.map { category ->
            val count = (result[category] as? Number)?.toLong() ?: error("Missing institution total")
            require(count >= 0)
            count
        }
    }
}
