package com.kutchmuslim.enterprise.features.religious

import android.content.Context
import android.util.AtomicFile
import com.google.firebase.auth.FirebaseAuth
import com.kutchmuslim.enterprise.features.shared.LocalDirectoryRepository
import com.kutchmuslim.enterprise.features.shared.PublicRecord
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import com.kutchmuslim.enterprise.features.shared.DirectoryPhotoWork
import com.kutchmuslim.enterprise.features.shared.OptionalCachePressure
import com.kutchmuslim.enterprise.features.shared.MemoryPressurePolicy

/** Complete, account-scoped public snapshots. Never persist contact details or edit authority. */
internal class InstitutionDirectoryCache(context: Context, private val uid: String) {
    private val root = File(context.applicationContext.noBackupFilesDir, "institution-v48")
    private val account = DirectoryPhotoWork.hash(uid)
    private fun file(key: String) = AtomicFile(File(root, "$account-$key.json"))
    private fun current() = InstitutionSubmissionRepository.isCurrentMember(uid)
    private val safeFields = setOf("name", "nameEn", "nameGu", "taluka", "cityVillage", "area", "address", "latitude", "longitude",
        "waqfNo", "capacity", "registrationNo", "trustType", "services", "madresaType", "courses", "totalStudents",
        "timings", "morningTimings", "eveningTimings", "facilities", "revision", "website",
        "imamName", "mutawalliName", "maulanaName", "chairpersonName", "secretaryName") + institutionPrayers.flatMap { listOf(it+"Azan", it+"Jamat") }
    private fun publicJson(record: PublicRecord): JSONObject = JSONObject().apply {
        put("id", record.id)
        for ((key, value) in record.fields) {
            if (key in safeFields && (value is Number || value is Boolean || (value is String && value.length <= 1500))) put(key, value)
        }
        val translated = JSONObject()
        (record.fields["bilingualFields"] as? Map<*, *>)?.forEach { (key, raw) ->
            if (key is String && key in safeFields && raw is Map<*, *>) {
                val fields = JSONObject()
                raw.forEach { (label, value) ->
                    if (label is String && label in setOf("en", "gu", "nameEn", "nameGu", "originalText", "sourceLanguage", "counterpart", "counterpartStatus") && value is String && value.length <= 1500) fields.put(label, value)
                }
                if (fields.length() > 0) translated.put(key, fields)
            }
        }
        if (translated.length() > 0) put("bilingualFields", translated)
    }
    private fun decode(value: Any?): Any? = when (value) {
        JSONObject.NULL -> null
        is JSONObject -> value.keys().asSequence().associateWith { decode(value.get(it)) }
        is JSONArray -> (0 until value.length()).map { decode(value.get(it)) }
        else -> value
    }
    // Atomic disk contents remain authoritative. Exact text comparison, not a
    // file timestamp/hash, guards reuse across writes and cache invalidation.
    private fun readText(key: String): String? {
        if (!current()) return null
        return synchronized(ioLock) { runCatching {
            val f = file(key)
            if (f.baseFile.length() > MAX_BYTES) return@runCatching null
            f.readFully().toString(Charsets.UTF_8).takeIf { current() }
        }.getOrNull() }
    }
    private fun fresh(savedAt: Long) = savedAt > 0
    private fun read(key: String): JSONObject? = readText(key)?.let { text ->
        runCatching { JSONObject(text).takeIf { fresh(it.getLong("savedAt")) && current() } }.getOrNull()
    }
    private suspend fun write(key: String, rowCount: Int = -1, content: () -> JSONObject): Boolean = withContext(Dispatchers.IO) {
        if (!current()) return@withContext false
        try {
            val bytes = content().put("savedAt", System.currentTimeMillis()).toString().toByteArray(Charsets.UTF_8)
            require(bytes.size <= MAX_BYTES) { "Institution cache exceeds disk limit" }
            synchronized(ioLock) {
                if (!current()) return@synchronized false
                root.mkdirs()
                val f = file(key)
                val stream = f.startWrite()
                try { stream.write(bytes); f.finishWrite(stream) } catch (e: Exception) { f.failWrite(stream); throw e }
                com.kutchmuslim.enterprise.features.shared.OfflinePerf.diagnostic(
                    "institutions", mapOf("category" to key), "save", "success", rowCount)
                true
            }
        } catch (e: CancellationException) { throw e }
        catch (e: Exception) {
            com.kutchmuslim.enterprise.features.shared.OfflinePerf.diagnostic(
                "institutions", mapOf("category" to key), "save",
                com.kutchmuslim.enterprise.features.shared.OfflinePerf.failureType(e))
            false
        }
    }
    suspend fun rows(category: String): List<PublicRecord>? = withContext(Dispatchers.IO) {
        val started = android.os.SystemClock.elapsedRealtime()
        val text = readText(category)
        var source = "miss"
        val rows = text?.let { raw ->
            runCatching {
                val reused = if (raw.length <= MAX_DECODED_CHARS) decodedRows.lookup(uid, category, raw) else null
                if (reused != null) {
                    if (!fresh(reused.savedAt) || !current()) return@runCatching null
                    source = "decoded"
                    return@runCatching reused.rows
                }
                val data = JSONObject(raw)
                val savedAt = data.getLong("savedAt")
                if (!fresh(savedAt) || !current()) return@runCatching null
                val entries = data.getJSONArray("rows")
                require(entries.length() <= 20000)
                val parsed = (0 until entries.length()).map { i ->
                    val obj = entries.getJSONObject(i)
                    val rawRecord = PublicRecord(obj.getString("id"), obj.keys().asSequence().associateWith { decode(obj.get(it)) })
                    // Reapply the existing public projection at read time too. Cached
                    // edit authority or contact fields must never reach an offline screen.
                    val safe = publicJson(rawRecord)
                    PublicRecord(rawRecord.id, safe.keys().asSequence().associateWith { decode(safe.get(it)) })
                }
                if (!current()) return@runCatching null
                if (raw.length <= MAX_DECODED_CHARS && parsed.size <= MAX_DECODED_ROWS) {
                    decodedRows.remember(uid, category, raw, DecodedRows(savedAt, parsed))
                }
                source = "disk"
                parsed
            }.getOrNull()
        }?.takeIf { current() }
        com.kutchmuslim.enterprise.features.shared.OfflinePerf.read("institutions", mapOf("category" to category),
            if (rows == null) "miss" else source, android.os.SystemClock.elapsedRealtime() - started, rows?.size ?: 0)
        rows
    }
    suspend fun saveRows(category: String, rows: List<PublicRecord>) = write(category, rows.size) {
        JSONObject().put("rows", JSONArray().apply { rows.forEach { put(publicJson(it)) } })
    }
    suspend fun totals(): List<Long>? = withContext(Dispatchers.IO) {
        read("totals")?.let { data ->
            runCatching { val a = data.getJSONArray("counts"); require(a.length() == 3); (0..2).map { a.getLong(it) }.takeIf { it.all { n -> n >= 0 } && current() } }.getOrNull()
        }
    }
    suspend fun saveTotals(counts: List<Long>) = write("totals") { JSONObject().put("counts", JSONArray(counts)) }
    suspend fun clear(key: String) = withContext(Dispatchers.IO + kotlinx.coroutines.NonCancellable) { synchronized(ioLock) { decodedRows.remove(uid, key); file(key).delete() } }
    companion object {
        private data class DecodedRows(val savedAt: Long, val rows: List<PublicRecord>)
        private const val MAX_DECODED_CHARS = 64_000
        private const val MAX_DECODED_ROWS = 200
        private val decodedRows = LocalDirectoryRepository<String, DecodedRows>(3) {
            FirebaseAuth.getInstance().currentUser?.uid.orEmpty()
        }
        init {
            FirebaseAuth.getInstance().addAuthStateListener { decodedRows.accountChanged() }
            OptionalCachePressure.register("institution_rows", MemoryPressurePolicy.CacheKind.DECODED_ROWS, decodedRows::trim)
        }
        private val ioLock = Any()
        private const val MAX_BYTES = 12 * 1024 * 1024
    }
}
