package com.kutchmuslim.enterprise.features.jobs

import com.kutchmuslim.enterprise.features.directory.DirectoryProfile

/** A refresh can retain visible content without retaining fresh live-only grants. */
internal fun DirectoryProfile.withoutLiveJobsAccess(): DirectoryProfile = copy(
    memberId = "",
    publicDetails = publicDetails - setOf("phone", "careerEmail", "careerCvAvailable", "photoUrl"),
    careerRecords = emptyMap()
)
