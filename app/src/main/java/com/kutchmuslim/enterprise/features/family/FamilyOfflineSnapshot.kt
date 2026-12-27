package com.kutchmuslim.enterprise.features.family

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.AtomicFile
import com.google.firebase.auth.FirebaseAuth
import com.kutchmuslim.enterprise.app.startup.OfflineHomeLeaseStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.KeyStore
import java.security.MessageDigest
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Owner-scoped, server-authorized Family Tree snapshot, never a public directory cache.
 * No age-based expiry: reads need the current Firebase UID and an existing, unrevoked
 * offline account grant. The app cannot learn a new server revocation while offline.
 * Only the names and relationship IDs used by FamilyGraph are persisted.
 */
internal object FamilyOfflineSnapshot {
    internal data class Saved(val selfId: String, val records: List<Map<String, Any?>>, val note: String?)
    private const val MAX_BYTES = 2 * 1024 * 1024
    private const val MAX_RECORDS = 1200
    private const val VERSION = 1
    private const val KEY_PREFIX = "kmc.family.snapshot.v1."
    private const val DIRECTORY = "family_tree_authorized_v1"
    private val memberId = Regex("^[0-9]{8}$")
    private val fields = setOf("memberId", "name", "surname", "gender", "fatherAadhaar", "motherAadhaar",
        "husbandAadhaar", "wifeAadhaar", "fatherName", "fatherSurname",
        "motherName", "motherGivenName", "motherSurname",
        "husbandName", "husbandSurname", "wifeName", "wifeSurname",
        "children", "siblings", "familyDependents", "bilingualFields")
    private val dependentFields = setOf("memberId", "relationship", "givenName", "surname", "nameEn", "nameGu")
    private val translations = setOf("originalText", "nameEn", "nameGu", "sourceLanguage", "counterpartStatus")
    private var generation = 0L

    private fun id(uid: String) = MessageDigest.getInstance("SHA-256")
        .digest(uid.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it.toInt() and 0xff) }
    private fun folder(context: Context) = File(context.applicationContext.noBackupFilesDir, DIRECTORY)
    private fun atomic(context: Context, uid: String): AtomicFile {
        val dir = folder(context)
        check(dir.isDirectory || dir.mkdirs())
        return AtomicFile(File(dir, id(uid) + ".bin"))
    }
    private fun key(uid: String, create: Boolean): SecretKey {
        val alias = KEY_PREFIX + id(uid)
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getKey(alias, null) as? SecretKey)?.let { return it }
        check(create) { "Family Tree encryption key unavailable" }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").apply {
            init(KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256).build())
        }.generateKey()
    }
    private fun aad(uid: String) = ("family-tree-authorized-v1:" + uid).toByteArray(Charsets.UTF_8)
    private fun signedIn(uid: String) = uid.isNotBlank() && FirebaseAuth.getInstance().currentUser?.uid == uid
    @Synchronized fun ticket(): Long = generation

    private fun trimmed(value: Any?, max: Int = 200): String = (value as? String).orEmpty().trim().take(max)
    private fun sanitize(record: Map<String, Any?>): Map<String, Any?> {
        val selected = linkedMapOf<String, Any?>()
        val owner = trimmed(record["memberId"], 8)
        if (!memberId.matches(owner)) return emptyMap()
        selected["memberId"] = owner
        for (field in fields) {
            if (field == "memberId") continue
            when (field) {
                "children", "siblings" -> {
                    val ids = (record[field] as? List<*>).orEmpty().take(40)
                        .mapNotNull { (it as? String)?.takeIf(memberId::matches) }
                    if (ids.isNotEmpty()) selected[field] = ids
                }
                "familyDependents" -> {
                    val dependents = (record[field] as? List<*>).orEmpty().take(40)
                        .mapNotNull { item ->
                            val obj = item as? Map<*, *> ?: return@mapNotNull null
                            val dependentId = (obj["memberId"] as? String)?.takeIf(memberId::matches)
                                ?: return@mapNotNull null
                            dependentFields.associateWith { key ->
                                if (key == "memberId") dependentId else trimmed(obj[key])
                            }
                        }
                    if (dependents.isNotEmpty()) selected[field] = dependents
                }
                "bilingualFields" -> {
                    val translationsMap = record[field] as? Map<*, *> ?: continue
                    val bilingual = linkedMapOf<String, Map<String, String>>()
                    for (name in listOf("name", "surname")) {
                        val item = translationsMap[name] as? Map<*, *> ?: continue
                        val mapped = translations.associateWith { trimmed(item[it], 220) }
                        if (mapped["originalText"] == selected[name] && mapped["originalText"]?.isNotBlank() == true) {
                            bilingual[name] = mapped
                        }
                    }
                    if (bilingual.isNotEmpty()) selected[field] = bilingual
                }
                else -> {
                    val data = trimmed(record[field])
                    if (data.isNotBlank()) selected[field] = data
                }
            }
        }
        return selected
    }
    private fun encode(value: Any?): Any = when (value) {
        null -> JSONObject.NULL
        is Map<*, *> -> JSONObject().apply {
            value.forEach { (k, v) -> if (k is String) put(k, encode(v)) }
        }
        is List<*> -> JSONArray().apply { value.forEach { put(encode(it)) } }
        is String, is Boolean, is Number -> value
        else -> error("Unsupported Family Tree cache value")
    }
    private fun decode(value: Any?): Any? = when (value) {
        null, JSONObject.NULL -> null
        is JSONObject -> value.keys().asSequence().associateWith { decode(value.get(it)) }
        is JSONArray -> (0 until value.length()).map { decode(value.get(it)) }
        is String, is Boolean, is Number -> value
        else -> error("Invalid Family Tree cache data")
    }

    /** Read only on an I/O dispatcher and only with a persistent authorized account lease. */
    suspend fun read(context: Context, uid: String): Saved? = withContext(Dispatchers.IO) {
        if (!signedIn(uid) || !OfflineHomeLeaseStore(context).hasGrant(uid)) return@withContext null
        runCatching { synchronized(this@FamilyOfflineSnapshot) {
            val f = atomic(context, uid)
            if (!f.baseFile.exists() && !File(f.baseFile.path + ".bak").exists()) return@synchronized null
            if (f.baseFile.length() > MAX_BYTES + 29L) return@synchronized null
            val bytes = f.readFully()
            if (bytes.size !in 29..(MAX_BYTES + 29) || bytes[0] != VERSION.toByte()) return@synchronized null
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, key(uid, false), GCMParameterSpec(128, bytes.copyOfRange(1, 13)))
            cipher.updateAAD(aad(uid))
            val plain = cipher.doFinal(bytes.copyOfRange(13, bytes.size))
            val obj = JSONObject(String(plain, Charsets.UTF_8))
            if (obj.getInt("version") != VERSION) return@synchronized null
            val selfId = obj.getString("selfId")
            if (!memberId.matches(selfId)) return@synchronized null
            val raw = decode(obj.getJSONArray("records")) as? List<*> ?: return@synchronized null
            if (raw.isEmpty() || raw.size > MAX_RECORDS) return@synchronized null
            val records = raw.mapNotNull { item ->
                val map = item as? Map<*, *> ?: return@mapNotNull null
                val typed = map.entries.mapNotNull { (key, value) ->
                    (key as? String)?.let { it to value }
                }.toMap()
                sanitize(typed)
            }.filter { it.isNotEmpty() }
            if (records.isEmpty() || records.none { it["memberId"] == selfId }) return@synchronized null
            if (!signedIn(uid) || !OfflineHomeLeaseStore(context).hasGrant(uid)) return@synchronized null
            Saved(selfId, records, obj.optString("note").ifBlank { null })
        } }.getOrNull()
    }

    /** Only call after getMyFamilyTreeV2 returned an owner-matched authorized graph. */
    suspend fun save(context: Context, uid: String, selfId: String, raw: List<Map<String, Any?>>,
        note: String?, issuedTicket: Long): Boolean = withContext(Dispatchers.IO) {
        if (!memberId.matches(selfId) || raw.isEmpty() || raw.size > MAX_RECORDS || !signedIn(uid)) return@withContext false
        runCatching { synchronized(this@FamilyOfflineSnapshot) {
            if (generation != issuedTicket || !signedIn(uid)) return@synchronized false
            val records = raw.map(::sanitize).filter { it.isNotEmpty() }
            if (records.none { it["memberId"] == selfId }) return@synchronized false
            val data = JSONObject().put("version", VERSION).put("selfId", selfId)
                .put("records", encode(records)).put("note", note.orEmpty().take(220))
                .toString().toByteArray(Charsets.UTF_8)
            if (data.size > MAX_BYTES) return@synchronized false
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, key(uid, true))
            cipher.updateAAD(aad(uid))
            val encrypted = byteArrayOf(VERSION.toByte()) + cipher.iv + cipher.doFinal(data)
            if (encrypted.size > MAX_BYTES + 29) return@synchronized false
            if (generation != issuedTicket || !signedIn(uid)) return@synchronized false
            val f = atomic(context, uid)
            val output = f.startWrite()
            try { output.write(encrypted); f.finishWrite(output) }
            catch (e: Exception) { f.failWrite(output); throw e }
            true
        } }.getOrDefault(false)
    }

    @Synchronized fun clear(context: Context, uid: String) {
        generation++
        runCatching { atomic(context, uid).delete() }
        runCatching {
            KeyStore.getInstance("AndroidKeyStore").apply { load(null) }.deleteEntry(KEY_PREFIX + id(uid))
        }
    }
    /** Called after local grant withdrawal on logout, account change and confirmed revocation. */
    @Synchronized fun clearAll(context: Context) {
        generation++
        runCatching { folder(context).listFiles()?.forEach { it.delete() } }
        runCatching {
            val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
            ks.aliases().toList().filter { it.startsWith(KEY_PREFIX) }.forEach { ks.deleteEntry(it) }
        }
    }
}
