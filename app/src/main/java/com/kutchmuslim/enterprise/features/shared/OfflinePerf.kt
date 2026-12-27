package com.kutchmuslim.enterprise.features.shared

import android.util.Log

/** Aggregate cache diagnostics only: never log account IDs, filters, cursors or row contents. */
internal object OfflinePerf {
    private const val TAG = "KMCOfflinePerf"
    private val endpoints = setOf("listCommunityPublicListingsV2", "listCommunityInstitutionsV2",
        "listCommunityCensusDiscoveriesV3", "listCommunityLeadershipV2", "institutions", "getCommunityInstitutionTotalsV1")
    private val kinds = setOf("job", "blood", "ambulance", "doctor", "lawyer", "legal",
        "career", "matrimonial", "masjids", "madresas", "trusts")
    private fun label(callable: String, args: Map<String, Any>): String? {
        if (callable !in endpoints) return null
        val kind = (args["category"] ?: args["type"]) as? String
        return "$callable/${kind?.takeIf { it in kinds } ?: "other"}"
    }
    fun network(callable: String, args: Map<String, Any>, event: String, elapsedMs: Long) {
        val label = label(callable, args) ?: return
        Log.i(TAG, "network_flight=$label event=$event elapsed_ms=$elapsedMs")
    }
    fun diagnostic(callable: String, args: Map<String, Any>, stage: String, outcome: String, rows: Int = -1) {
        val label = label(callable, args) ?: return
        Log.i(TAG, "cache_diag=$label stage=$stage outcome=$outcome rows=$rows")
    }
    // Classify known database failures without emitting exception messages,
    // stack traces, member identifiers, SQL arguments or any record contents.
    fun failureType(error: Throwable): String {
        if (error is com.google.firebase.functions.FirebaseFunctionsException) return error.code.name
        val causes = generateSequence(error) { it.cause }.take(8).toList()
        val messages = causes.map { it.message.orEmpty().lowercase(java.util.Locale.ROOT) }
        fun has(vararg fragments: String): Boolean =
            messages.any { message -> fragments.any { message.contains(it) } }
        return when {
            has("cannot find implementation for", "is room annotation processor correctly configured",
                "_impl does not exist", "could not find generated implementation") ||
                (causes.any { it is ClassNotFoundException } && has("kmcdatabase")) -> "ROOM_IMPL_MISSING"
            has("room cannot verify the data integrity", "room cannot verify", "identity hash") -> "ROOM_SCHEMA_IDENTITY"
            has("migration didn't properly handle", "migration did not properly handle",
                "pre-packaged database has an invalid schema", "migration failed to validate") -> "ROOM_SCHEMA_VALIDATION"
            has("a migration from", "migration was required but not found", "required migration") -> messages.firstNotNullOfOrNull { message ->
                Regex("""a migration from\s+(\d+)\s+to\s+(\d+)""")
                    .find(message)
                    ?.let {
                        "ROOM_MIGRATION_MISSING_FROM_${it.groupValues[1]}_TO_${it.groupValues[2]}"
                    }
            } ?: "ROOM_MIGRATION_MISSING"
            has("cannot access database on the main thread") -> "ROOM_MAIN_THREAD"
            has("different coroutine context", "confined to a different coroutine",
                "cannot access database on a different coroutine") -> "ROOM_COROUTINE_CONTEXT"
            has("connection pool has been closed", "database is closed", "connection is closed",
                "cannot perform this operation because the connection pool") -> "ROOM_CONNECTION_CLOSED"
            has("timed out attempting to acquire a connection", "timeout acquiring", "connection pool timeout") -> "ROOM_CONNECTION_TIMEOUT"
            has("no such table", "no such column") -> "SQLITE_SCHEMA_MISSING"
            causes.any { it is android.database.sqlite.SQLiteFullException } -> "SQLITE_FULL"
            causes.any { it is android.database.sqlite.SQLiteDatabaseCorruptException } -> "SQLITE_CORRUPT"
            causes.any { it is android.database.sqlite.SQLiteCantOpenDatabaseException } -> "SQLITE_CANNOT_OPEN"
            has("database is locked", "database is busy") -> "SQLITE_LOCKED"
            has("cannot downgrade database", "can't downgrade database") -> "ROOM_DOWNGRADE"
            causes.any { it is IllegalStateException } -> "IllegalStateException"
            else -> error.javaClass.simpleName.ifBlank { "UnknownError" }
        }
    }

    fun read(callable: String, args: Map<String, Any>, source: String, elapsedMs: Long, rows: Int) {
        val label = label(callable, args) ?: return
        Log.i(TAG, "cache_read=$label source=$source elapsed_ms=$elapsedMs rows=$rows")
    }
    fun delivery(callable: String, args: Map<String, Any>, source: String, connected: Boolean,
                 rows: Int, elapsedMs: Long, callbackMs: Long) {
        val label = label(callable, args) ?: return
        Log.i(TAG, "cache_delivery=$label source=$source connected=$connected rows=$rows elapsed_ms=$elapsedMs callback_ms=$callbackMs")
    }
    fun emit(callable: String, args: Map<String, Any>, connected: Boolean, rows: Int) {
        val label = label(callable, args) ?: return
        Log.i(TAG, "cache_emit=$label connected=$connected rows=$rows")
    }
}
