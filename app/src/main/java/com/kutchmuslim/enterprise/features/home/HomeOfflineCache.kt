package com.kutchmuslim.enterprise.features.home

import android.content.Context
import android.util.AtomicFile
import com.kutchmuslim.enterprise.features.shared.PublicRecord
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest

/** Small, versioned, account-scoped read-only Home caches; never stores member profiles. */
internal object HomeOfflineCache {
    const val STATS_FRESH_MS = 20L * 60 * 1000
    const val MASJIDS_FRESH_MS = 7L * 24 * 60 * 60 * 1000
    private const val MAX_MASJIDS = 2000
    private const val MAX_CACHE_BYTES = 3_000_000L

    internal data class Saved<T>(val value: T, val savedAt: Long) {
        fun isFresh(maxAgeMs: Long): Boolean {
            val age = System.currentTimeMillis() - savedAt
            return savedAt > 0 && age >= 0 && age < maxAgeMs
        }
    }

    private fun cacheId(uid: String, suffix: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest("home-v1:$uid:$suffix".toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    private fun statsKey(uid: String, filters: CommunityFilters): String =
        cacheId(uid, filters.callableData().toSortedMap().entries.joinToString("|") { "${it.key}=${it.value}" })

    private fun JSONObject.nullableCount(key: String): Long? =
        if (!has(key) || isNull(key)) null else optLong(key, -1).takeIf { it >= 0 }

    fun readStatistics(
        context: Context, uid: String, filters: CommunityFilters
    ): Saved<CommunityNumbers>? = runCatching {
        val raw = context.applicationContext.getSharedPreferences("kmc_home_stats_v1", Context.MODE_PRIVATE)
            .getString(statsKey(uid, filters), null) ?: return@runCatching null
        val json = JSONObject(raw)
        val item = json.getJSONObject("numbers")
        val total = item.nullableCount("total") ?: return@runCatching null
        val details = mutableMapOf<String, Long?>()
        val objectDetails = item.optJSONObject("details")
        objectDetails?.keys()?.forEach { key -> details[key] = objectDetails.nullableCount(key) }
        Saved(
            CommunityNumbers(
                total = total,
                poor = item.nullableCount("poor"),
                unemployed = item.nullableCount("unemployed"),
                uneducated = item.nullableCount("uneducated"),
                unmarriedWidowDivorced = item.nullableCount("unmarriedWidowDivorced"),
                disabled = item.nullableCount("disabled"),
                islamicEducation = item.nullableCount("islamicEducation"),
                details = details,
                version = item.optInt("version", 1),
                asOf = item.optString("asOf").ifBlank { null }
            ),
            json.getLong("savedAt")
        )
    }.getOrNull()

    fun saveStatistics(
        context: Context, uid: String, filters: CommunityFilters, numbers: CommunityNumbers
    ): Boolean = runCatching {
            val item = JSONObject()
                .put("total", numbers.total)
                .put("poor", numbers.poor ?: JSONObject.NULL)
                .put("unemployed", numbers.unemployed ?: JSONObject.NULL)
                .put("uneducated", numbers.uneducated ?: JSONObject.NULL)
                .put("unmarriedWidowDivorced", numbers.unmarriedWidowDivorced ?: JSONObject.NULL)
                .put("disabled", numbers.disabled ?: JSONObject.NULL)
                .put("islamicEducation", numbers.islamicEducation ?: JSONObject.NULL)
                .put("version", numbers.version)
                .put("asOf", numbers.asOf ?: "")
            val details = JSONObject()
            numbers.details.forEach { (key, value) -> details.put(key, value ?: JSONObject.NULL) }
            item.put("details", details)
            val serialized = JSONObject()
                .put("savedAt", System.currentTimeMillis())
                .put("numbers", item).toString()
            context.applicationContext.getSharedPreferences("kmc_home_stats_v1", Context.MODE_PRIVATE)
                .edit().putString(statsKey(uid, filters), serialized).commit()
        }.getOrDefault(false)

    /** Aggregate keys are hashed with filter and UID; invalidate all aggregate entries
     * on explicit access denial so another filter cannot resurrect denied data. */
    fun clearStatistics(context: Context) {
        context.applicationContext.getSharedPreferences("kmc_home_stats_v1", Context.MODE_PRIVATE)
            .edit().clear().apply()
    }

    private fun masjidFile(context: Context, uid: String): File = File(
        context.applicationContext.filesDir, "kmc_public_masjids_${cacheId(uid, "directory")}.json"
    )

    /** Keep only fields actually used by Nearby Masjid, excluding private directory payload. */
    fun compactMasjids(rows: List<PublicRecord>): List<PublicRecord> = rows
        .asSequence().filter { it.isPublic() }.take(MAX_MASJIDS)
        .map { record ->
            val fields = mutableMapOf<String, Any?>()
            val keys = listOf(
                "name", "masjidName", "latitude", "longitude", "fajrJamat", "zuhrJamat",
                "asrJamat", "maghribJamat", "ishaJamat", "jumaJamat"
            )
            for (key in keys) {
                record.fields[key]?.toString()?.takeIf { it.isNotBlank() }?.let { fields[key] = it }
            }
            val bilingual = record.fields["bilingualFields"] as? Map<*, *>
            val names = mutableMapOf<String, Map<String, String>>()
            for (key in listOf("name", "masjidName")) {
                val value = bilingual?.get(key) as? Map<*, *> ?: continue
                val safe = listOf("originalText", "nameEn", "nameGu", "sourceLanguage", "counterpartStatus")
                    .mapNotNull { field ->
                        (value[field] as? String)?.let { field to it.take(200) }
                    }.toMap()
                if (safe.isNotEmpty()) names[key] = safe
            }
            if (names.isNotEmpty()) fields["bilingualFields"] = names
            PublicRecord(record.id, fields)
        }.toList()

    suspend fun readMasjids(context: Context, uid: String): Saved<List<PublicRecord>>? =
        withContext(Dispatchers.IO) {
            runCatching {
                val file = masjidFile(context, uid)
                if (!file.exists() || file.length() > MAX_CACHE_BYTES) return@runCatching null
                val raw = AtomicFile(file).openRead().bufferedReader(Charsets.UTF_8).use { it.readText() }
                val data = JSONObject(raw)
                val array = data.getJSONArray("rows")
                if (array.length() > MAX_MASJIDS) return@runCatching null
                val records = ArrayList<PublicRecord>(array.length())
                for (i in 0 until array.length()) {
                    val item = array.getJSONObject(i)
                    val id = item.getString("id")
                    val fieldsObject = item.getJSONObject("fields")
                    val fields = mutableMapOf<String, Any?>()
                    fieldsObject.keys().forEach { key ->
                        if (key == "bilingualFields") {
                            val translations = fieldsObject.optJSONObject(key)
                            if (translations != null) {
                                val safe = mutableMapOf<String, Map<String, String>>()
                                translations.keys().forEach { name ->
                                    val entry = translations.optJSONObject(name) ?: return@forEach
                                    val translation = mutableMapOf<String, String>()
                                    entry.keys().forEach { field -> translation[field] = entry.optString(field) }
                                    safe[name] = translation
                                }
                                fields[key] = safe
                            }
                        } else fields[key] = fieldsObject.optString(key)
                    }
                    records += PublicRecord(id, fields)
                }
                Saved(records.toList(), data.getLong("savedAt"))
            }.getOrNull()
        }

    suspend fun saveMasjids(context: Context, uid: String, rows: List<PublicRecord>) =
        withContext(Dispatchers.IO) {
            runCatching {
                val safeRows = compactMasjids(rows)
                if (safeRows.isEmpty()) return@runCatching
                val array = JSONArray()
                safeRows.forEach { record ->
                    array.put(JSONObject().put("id", record.id).put("fields", JSONObject(record.fields)))
                }
                val bytes = JSONObject().put("savedAt", System.currentTimeMillis())
                    .put("rows", array).toString().toByteArray(Charsets.UTF_8)
                if (bytes.size > MAX_CACHE_BYTES) return@runCatching
                val target = AtomicFile(masjidFile(context, uid))
                var output: java.io.FileOutputStream? = null
                try {
                    output = target.startWrite()
                    output.write(bytes)
                    target.finishWrite(output)
                } catch (error: Exception) {
                    output?.let(target::failWrite)
                    throw error
                }
            }
        }
}
