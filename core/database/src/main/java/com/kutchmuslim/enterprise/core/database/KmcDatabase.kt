package com.kutchmuslim.enterprise.core.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        CachedPublicUpdate::class, CachedDirectoryPage::class,
        FlashDirectoryPage::class, FlashDirectoryRow::class
    ],
    version = 4,
    exportSchema = true
)
abstract class KmcDatabase : RoomDatabase() {
    abstract fun publicUpdateDao(): PublicUpdateDao
    abstract fun directoryPageDao(): DirectoryPageDao
    abstract fun memberLeadershipDao(): MemberLeadershipDao

    companion object {
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS cached_directory_pages (
                        cacheKey TEXT NOT NULL PRIMARY KEY,
                        recordsJson TEXT NOT NULL,
                        nextCursor TEXT,
                        refreshedAtMillis INTEGER NOT NULL
                    )
                """.trimIndent())
                db.execSQL("""
                    CREATE INDEX IF NOT EXISTS index_cached_directory_pages_refreshedAtMillis
                    ON cached_directory_pages (refreshedAtMillis)
                """.trimIndent())
            }
        }

        // Existing v2 cache tables remain unchanged. Add empty reserved FLASH
        // tables on v2 upgrades, or preserve the observed v3 tables and rows.
        // Room validates the complete declared schema before updating its identity.
        private fun ensureFlashTables(db: SupportSQLiteDatabase) {
            db.execSQL("""
                CREATE TABLE IF NOT EXISTS flash_directory_pages (
                    cacheKey TEXT NOT NULL PRIMARY KEY,
                    accountKey TEXT NOT NULL,
                    nextCursor TEXT,
                    refreshedAtMillis INTEGER NOT NULL
                )
            """.trimIndent())
            db.execSQL("""
                CREATE TABLE IF NOT EXISTS flash_directory_rows (
                    cacheKey TEXT NOT NULL,
                    position INTEGER NOT NULL,
                    recordId TEXT NOT NULL,
                    fieldsJson TEXT NOT NULL,
                    PRIMARY KEY(cacheKey, position),
                    FOREIGN KEY(cacheKey) REFERENCES flash_directory_pages(cacheKey)
                    ON UPDATE NO ACTION ON DELETE CASCADE
                )
            """.trimIndent())
            db.execSQL("""
                CREATE INDEX IF NOT EXISTS index_flash_directory_pages_accountKey
                ON flash_directory_pages(accountKey)
            """.trimIndent())
            db.execSQL("""
                CREATE INDEX IF NOT EXISTS index_flash_directory_pages_refreshedAtMillis
                ON flash_directory_pages(refreshedAtMillis)
            """.trimIndent())
            db.execSQL("""
                CREATE INDEX IF NOT EXISTS index_flash_directory_rows_recordId
                ON flash_directory_rows(recordId)
            """.trimIndent())
        }

        private val MIGRATION_2_4 = object : Migration(2, 4) {
            override fun migrate(db: SupportSQLiteDatabase) = ensureFlashTables(db)
        }

        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) = ensureFlashTables(db)
        }

        @Volatile private var instance: KmcDatabase? = null

        fun getInstance(context: Context): KmcDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(
                context.applicationContext,
                KmcDatabase::class.java,
                "kmc_public_cache.db"
            ).addMigrations(MIGRATION_1_2, MIGRATION_2_4, MIGRATION_3_4).build().also { instance = it }
        }
    }
}
