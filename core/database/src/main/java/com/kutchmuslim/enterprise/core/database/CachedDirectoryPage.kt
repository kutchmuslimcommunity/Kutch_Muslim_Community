package com.kutchmuslim.enterprise.core.database

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** Only approved public directory fields; never cache private profiles or approvals. */
@Entity(tableName = "cached_directory_pages", indices = [Index(value = ["refreshedAtMillis"])])
data class CachedDirectoryPage(
    @PrimaryKey val cacheKey: String,
    val recordsJson: String,
    val nextCursor: String?,
    val refreshedAtMillis: Long
)
