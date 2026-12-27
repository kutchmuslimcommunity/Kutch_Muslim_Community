package com.kutchmuslim.enterprise.core.database

import android.content.Context
import androidx.room.*
import java.io.File

/** Separate private database: no migration or destructive reset of the shared KMC cache. */
@Entity(tableName = "publication_local", primaryKeys = ["account", "kind", "slot"])
data class PublicationLocalRow(val account: String, val kind: String, val slot: String, val ciphertext: ByteArray)

@Dao
interface PublicationLocalDao {
    @Query("SELECT * FROM publication_local WHERE account = :account AND kind = :kind AND slot = :slot LIMIT 1")
    suspend fun get(account: String, kind: String, slot: String): PublicationLocalRow?
    @Query("SELECT * FROM publication_local WHERE account = :account AND kind = :kind ORDER BY slot")
    suspend fun rows(account: String, kind: String): List<PublicationLocalRow>
    @Query("SELECT * FROM publication_local WHERE account = :account AND kind = :kind AND substr(slot,1,1) != '@' ORDER BY slot LIMIT :limit")
    suspend fun historyPage(account: String,kind: String,limit: Int): List<PublicationLocalRow>
    @Query("SELECT slot FROM publication_local WHERE account = :account AND (kind = :kind OR kind = :historyKind OR kind = ('outbox:' || :kind) OR kind = ('outbox-attention:' || :kind)) ORDER BY kind, slot")
    fun observeSlots(account: String, kind: String, historyKind: String): kotlinx.coroutines.flow.Flow<List<String>>
    @Transaction
    suspend fun replaceHistory(account: String, kind: String, rows: List<PublicationLocalRow>) {
        clearKind(account, kind)
        putChunks(rows)
    }
    @Transaction
    suspend fun reconcileAndComplete(account: String, kind: String, historyKind: String, rows: List<PublicationLocalRow>) {
        clearKind(account, historyKind)
        putChunks(rows)
        clearKind(account, kind)
    }
    @Query("DELETE FROM publication_local WHERE account = :account AND kind = :kind AND slot IN (:slots)")
    suspend fun removeSlots(account: String, kind: String, slots: List<String>)
    @Query("SELECT DISTINCT kind FROM publication_local WHERE account = :account AND substr(kind,1,length(:prefix)) = :prefix")
    suspend fun kindsWithPrefix(account: String, prefix: String): List<String>
    @Transaction
    suspend fun applyHistoryBatch(account: String, historyKind: String, replacement: Boolean,
        deleted: List<String>, rows: List<PublicationLocalRow>, queueKind: String, id: String?,
        photoKind: String, attentionKind: String, clearCursor: Boolean) {
        if (replacement) clearKind(account,historyKind)
        else if (deleted.isNotEmpty()) deleted.chunked(100).forEach { removeSlots(account,historyKind,it) }
        if (clearCursor) remove(account,historyKind,"@cursor")
        putChunks(rows)
        if (id != null) {
            remove(account,queueKind,id)
            remove(account,attentionKind,id)
            clearKind(account,photoKind)
        }
    }
    @Query("SELECT slot FROM publication_local WHERE account = :account AND kind = :kind ORDER BY slot")
    suspend fun slots(account: String, kind: String): List<String>
    @Transaction
    suspend fun freezeOutbox(account: String, draftKind: String, rows: List<PublicationLocalRow>) {
        putChunks(rows)
        clearKind(account, draftKind)
    }
    @Transaction
    suspend fun finishOutbox(account: String, historyKind: String, queueKind: String, id: String,
        photoKind: String, attentionKind: String, rows: List<PublicationLocalRow>) {
        clearKind(account, historyKind)
        putChunks(rows)
        remove(account, queueKind, id)
        remove(account, attentionKind, id)
        clearKind(account, photoKind)
    }
    @Query("SELECT COUNT(*) FROM publication_local WHERE account = :account AND kind = :kind AND slot = :slot")
    suspend fun count(account: String, kind: String, slot: String): Int
    @Query("SELECT * FROM publication_local WHERE account = :account AND kind = :kind AND slot LIKE 'photo:%' ORDER BY slot")
    suspend fun photoChunks(account: String, kind: String): List<PublicationLocalRow>
    @Query("SELECT COUNT(*) FROM publication_local WHERE account = :account AND kind = :kind AND slot LIKE 'photo:%'")
    suspend fun photoCount(account: String, kind: String): Int
    @Query("DELETE FROM publication_local WHERE account = :account AND kind = :kind AND slot LIKE 'photo:%'")
    suspend fun removePhoto(account: String, kind: String)
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun putChunks(rows: List<PublicationLocalRow>)
    @Transaction
    suspend fun replacePhoto(account: String, kind: String, rows: List<PublicationLocalRow>) {
        removePhoto(account, kind); putChunks(rows)
    }
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun put(row: PublicationLocalRow)
    @Query("DELETE FROM publication_local WHERE account = :account AND kind = :kind AND slot = :slot")
    suspend fun remove(account: String, kind: String, slot: String)
    @Query("DELETE FROM publication_local WHERE account = :account AND kind = :kind")
    suspend fun clearKind(account: String, kind: String)
    @Query("DELETE FROM publication_local WHERE account != :account")
    suspend fun clearOtherAccounts(account: String)
    @Query("DELETE FROM publication_local")
    suspend fun clearAll()
}

@Database(entities = [PublicationLocalRow::class], version = 1, exportSchema = true)
abstract class PublicationLocalDatabase : RoomDatabase() {
    abstract fun publications(): PublicationLocalDao
    companion object {
        @Volatile private var instance: PublicationLocalDatabase? = null
        fun getInstance(context: Context): PublicationLocalDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(context.applicationContext, PublicationLocalDatabase::class.java,
                File(context.noBackupFilesDir, "kmc_publish_private.db").absolutePath).build().also { instance = it }
        }
    }
}
