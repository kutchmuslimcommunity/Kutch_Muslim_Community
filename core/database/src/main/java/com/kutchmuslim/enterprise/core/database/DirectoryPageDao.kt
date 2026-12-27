package com.kutchmuslim.enterprise.core.database

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import androidx.room.Transaction

@Dao
interface DirectoryPageDao {
    @Query("SELECT * FROM cached_directory_pages WHERE cacheKey = :key LIMIT 1")
    suspend fun find(key: String): CachedDirectoryPage?

    @Upsert
    suspend fun upsert(page: CachedDirectoryPage)

    /** Bounded shared public-projection cache; news and user drafts use other tables. */
    @Transaction
    suspend fun storeBounded(page: CachedDirectoryPage) {
        upsert(page)
        purgeBefore(page.refreshedAtMillis - 24L * 60 * 60 * 1000)
        trimToBudget()
    }

    @Query("""DELETE FROM cached_directory_pages WHERE cacheKey NOT IN
        (SELECT cacheKey FROM cached_directory_pages
         ORDER BY refreshedAtMillis DESC, cacheKey ASC LIMIT 128)""")
    suspend fun trimToBudget()

    @Query("DELETE FROM cached_directory_pages WHERE cacheKey = :key")
    suspend fun delete(key: String)

    // A stale read must never remove a newer page committed by another request.
    @Query("DELETE FROM cached_directory_pages WHERE cacheKey = :key AND refreshedAtMillis = :observedAt")
    suspend fun deleteObserved(key: String, observedAt: Long)

    @Query("DELETE FROM cached_directory_pages WHERE refreshedAtMillis < :before")
    suspend fun purgeBefore(before: Long)

    @Query("DELETE FROM cached_directory_pages")
    suspend fun clear()
}
