package com.kutchmuslim.enterprise.core.database

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert

/** Reuses reserved normalized FLASH tables; isolated by member-v3 account/key prefix. */
@Dao
interface MemberLeadershipDao {
    @Query("SELECT * FROM flash_directory_pages WHERE cacheKey = :key AND accountKey = :account LIMIT 1")
    suspend fun page(key: String, account: String): FlashDirectoryPage?
    @Query("SELECT * FROM flash_directory_rows WHERE cacheKey = :key ORDER BY position")
    suspend fun rows(key: String): List<FlashDirectoryRow>
    @Upsert suspend fun putPage(page: FlashDirectoryPage)
    @Upsert suspend fun putRows(rows: List<FlashDirectoryRow>)
    @Query("DELETE FROM flash_directory_rows WHERE cacheKey = :key")
    suspend fun clearRows(key: String)
    @Query("DELETE FROM flash_directory_pages WHERE accountKey = :account AND cacheKey LIKE 'member-v3:%'")
    suspend fun clearAccount(account: String)
    @Query("DELETE FROM flash_directory_pages WHERE accountKey != :account AND cacheKey LIKE 'member-v3:%'")
    suspend fun clearOtherAccounts(account: String)
    @Transaction suspend fun replace(page: FlashDirectoryPage, rows: List<FlashDirectoryRow>) {
        putPage(page); clearRows(page.cacheKey); if (rows.isNotEmpty()) putRows(rows)
    }
}
