package com.kutchmuslim.enterprise.core.database

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

// Preserve the observed version-3 FLASH schema. These tables are not read
// by current directory loaders; using their legacy rows requires a separate
// authorization and cache-policy review.
@Entity(
    tableName = "flash_directory_pages",
    indices = [Index(value = ["accountKey"]), Index(value = ["refreshedAtMillis"])]
)
data class FlashDirectoryPage(
    @PrimaryKey val cacheKey: String,
    val accountKey: String,
    val nextCursor: String?,
    val refreshedAtMillis: Long
)

@Entity(
    tableName = "flash_directory_rows",
    primaryKeys = ["cacheKey", "position"],
    foreignKeys = [ForeignKey(
        entity = FlashDirectoryPage::class,
        parentColumns = ["cacheKey"],
        childColumns = ["cacheKey"],
        onDelete = ForeignKey.CASCADE,
        onUpdate = ForeignKey.NO_ACTION
    )],
    indices = [Index(value = ["recordId"])]
)
data class FlashDirectoryRow(
    val cacheKey: String,
    val position: Int,
    val recordId: String,
    val fieldsJson: String
)
