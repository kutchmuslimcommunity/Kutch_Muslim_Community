package com.kutchmuslim.enterprise.core.database

import kotlinx.coroutines.flow.Flow

class PublicUpdatesCache(
    private val dao: PublicUpdateDao
) {

    fun observeLatest(
        limit: Int = 50
    ): Flow<List<CachedPublicUpdate>> {
        return dao.observeLatest(
            limit.coerceIn(1, 100)
        )
    }

    suspend fun saveUpdates(
        updates: List<CachedPublicUpdate>
    ) {
        if (updates.isNotEmpty()) {
            dao.upsertAll(updates)
        }
    }

    suspend fun removeDeletedUpdates(
        ids: List<String>
    ) {
        if (ids.isNotEmpty()) {
            dao.deleteByIds(ids)
        }
    }

    suspend fun mergeCloudCache(
        updates: List<CachedPublicUpdate>
    ) {
        if (updates.isNotEmpty()) {
            dao.upsertAll(
                updates.filter {
                    it.id.startsWith("cloud-")
                }
            )
        }
    }

    suspend fun replaceCloudSnapshot(
        updates: List<CachedPublicUpdate>
    ) {
        dao.replaceCloudUpdates(
            updates.filter {
                it.id.startsWith("cloud-")
            }
        )
    }

    suspend fun applyCloudChanges(
        updated: List<CachedPublicUpdate>,
        deletedIds: List<String>
    ) {
        dao.applyCloudChanges(
            updated.filter {
                it.id.startsWith("cloud-")
            },
            deletedIds.filter {
                it.startsWith("cloud-")
            }
        )
    }

    suspend fun clearCloudUpdates() {
        dao.deleteAllCloudUpdates()
    }
}