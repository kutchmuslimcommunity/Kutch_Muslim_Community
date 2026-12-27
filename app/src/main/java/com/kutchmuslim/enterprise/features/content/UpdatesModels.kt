package com.kutchmuslim.enterprise.features.content

internal data class CommunityUpdate(
    val id: String,
    val type: String,
    val title: String,
    val date: String,
    val description: String,
    val imageUrl: String,
    val location: String
)
