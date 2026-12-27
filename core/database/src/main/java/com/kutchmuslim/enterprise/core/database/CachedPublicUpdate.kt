package com.kutchmuslim.enterprise.core.database

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "cached_public_updates",
    indices = [
        Index(value = ["publishedAtMillis"])
    ]
)
data class CachedPublicUpdate(
    @PrimaryKey
    val id: String,

    val title: String,

    val summary: String,

    val publishedAtMillis: Long,

    val refreshedAtMillis: Long
)