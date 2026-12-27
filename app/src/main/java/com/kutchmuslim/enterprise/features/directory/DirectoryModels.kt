package com.kutchmuslim.enterprise.features.directory

internal data class DirectoryProfile(
    val uid: String,
    val memberId: String,
    val name: String,
    val surname: String,
    val gender: String,
    val age: String,
    val location: String,
    val samaj: String,
    val title: String,
    val detail: String,
    val education: String,
    val type: String,
    val publicDetails: Map<String, String> =
        emptyMap(),
    val careerRecords: Map<String, List<Map<String, String>>> = emptyMap()
)

internal data class DirectoryPage(
    val members: List<DirectoryProfile>,
    val cursor: String?
)

