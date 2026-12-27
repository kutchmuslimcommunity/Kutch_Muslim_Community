package com.kutchmuslim.enterprise.core.database

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert

import kotlinx.coroutines.flow.Flow

@Dao
interface PublicUpdateDao {

    @Query(
        """
        SELECT * FROM cached_public_updates
        ORDER BY publishedAtMillis DESC
        LIMIT :limit
        """
    )
    fun observeLatest(
        limit: Int
    ): Flow<List<CachedPublicUpdate>>

    @Upsert
    suspend fun upsertAll(
        updates: List<CachedPublicUpdate>
    )

    @Query(
        """
        DELETE FROM cached_public_updates
        WHERE id IN (:ids)
        """
    )
    suspend fun deleteByIds(
        ids: List<String>
    )

    @Query(
        """
        DELETE FROM cached_public_updates
        WHERE id LIKE 'cloud-%'
        """
    )
    suspend fun deleteAllCloudUpdates()

    @Transaction
    suspend fun replaceCloudUpdates(
        updates: List<CachedPublicUpdate>
    ) {
        deleteAllCloudUpdates()

        if (updates.isNotEmpty()) {
            upsertAll(updates)
        }
    }

    @Transaction
    suspend fun applyCloudChanges(
        updated: List<CachedPublicUpdate>,
        deletedIds: List<String>
    ) {
        if (deletedIds.isNotEmpty()) {
            deleteByIds(deletedIds)
        }

        if (updated.isNotEmpty()) {
            upsertAll(updated)
        }
    }
}