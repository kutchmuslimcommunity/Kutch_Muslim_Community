package com.kutchmuslim.enterprise.features.publish

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import com.kutchmuslim.enterprise.core.database.PublicationLocalDao
import com.kutchmuslim.enterprise.core.database.PublicationLocalRow
import java.security.KeyStore
import java.security.MessageDigest
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import org.json.JSONObject
import org.json.JSONArray

/** Each ciphertext is bound to the account, category and slot; no plaintext form/photo in Room. */
internal class PublicationDraftVault(private val dao: PublicationLocalDao, private val namespace: String = "kmc.publish.v1.") {
    companion object {
        const val MAX_PHOTO = 3 * 1024 * 1024
        fun accountKey(uid: String): String = MessageDigest.getInstance("SHA-256")
            .digest(uid.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it.toInt() and 255) }
        fun canonical(value: Any?): Any = when(value) {
            null -> JSONObject.NULL
            is Map<*, *> -> JSONObject().apply { value.keys.map { it as String }.sorted().forEach { put(it, canonical(value[it])) } }
            is List<*> -> JSONArray().apply { value.forEach { put(canonical(it)) } }
            is String, is Number, is Boolean -> value
            else -> error("Unsupported publication value")
        }
        fun isJpeg(bytes: ByteArray): Boolean = bytes.size in 4..MAX_PHOTO &&
            bytes[0] == 0xff.toByte() && bytes[1] == 0xd8.toByte() &&
            bytes[bytes.lastIndex-1] == 0xff.toByte() && bytes.last() == 0xd9.toByte()
    }
    private fun keys() = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
    private fun key(account: String, create: Boolean): SecretKey {
        val alias = namespace + account
        (keys().getKey(alias, null) as? SecretKey)?.let { return it }
        check(create) { "Publication key missing" }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").apply {
            init(KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setKeySize(256).setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build())
        }.generateKey()
    }
    private fun aad(account: String, kind: String, slot: String) = "publish-v1:$account:$kind:$slot".toByteArray(Charsets.UTF_8)
    private fun encrypt(account: String, kind: String, slot: String, bytes: ByteArray): PublicationLocalRow {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key(account, true)); cipher.updateAAD(aad(account, kind, slot))
        check(cipher.iv.size == 12)
        return PublicationLocalRow(account, kind, slot, byteArrayOf(1) + cipher.iv + cipher.doFinal(bytes))
    }
    private fun decrypt(account: String, kind: String, slot: String, row: PublicationLocalRow): ByteArray {
        val bytes = row.ciphertext
        check(bytes.size >= 29 && bytes[0] == 1.toByte())
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key(account, false), GCMParameterSpec(128, bytes.copyOfRange(1,13)))
        cipher.updateAAD(aad(account, kind, slot))
        return cipher.doFinal(bytes.copyOfRange(13,bytes.size))
    }
    suspend fun put(uid: String, kind: String, slot: String, bytes: ByteArray) {
        val account = accountKey(uid)
        if (slot == "photo") {
            check(isJpeg(bytes))
            val chunks = (0 until bytes.size step 256 * 1024).mapIndexed { index, start ->
                encrypt(account,kind,"photo:$index",bytes.copyOfRange(start,minOf(bytes.size,start+256*1024)))
            }
            dao.replacePhoto(account,kind,chunks)
        } else {
            check(bytes.size <= 128 * 1024)
            dao.put(encrypt(account,kind,slot,bytes))
        }
    }
    suspend fun read(uid: String, kind: String, slot: String): ByteArray? {
        val account = accountKey(uid)
        if (slot != "photo") return dao.get(account,kind,slot)?.let { decrypt(account,kind,slot,it) }
        val rows = dao.photoChunks(account,kind).sortedBy { it.slot.substringAfter(':').toInt() }
        if(rows.isEmpty()) return null
        check(rows.size <= 12)
        val result = java.io.ByteArrayOutputStream()
        rows.forEachIndexed { index, row ->
            check(row.slot == "photo:$index")
            val part = decrypt(account,kind,row.slot,row)
            check(result.size()+part.size <= MAX_PHOTO); result.write(part)
        }
        return result.toByteArray().also { check(isJpeg(it)) }
    }
    suspend fun hasPhoto(uid: String, kind: String) = dao.photoCount(accountKey(uid), kind) != 0
    suspend fun clearKind(uid: String, kind: String) = dao.clearKind(accountKey(uid), kind)
    suspend fun retainOnly(uid: String?) {
        val keep = uid?.let(::accountKey)
        // Destroy excluded keys first: even stale SQLite/WAL pages cannot be decrypted.
        val ks = keys()
        val aliases = ks.aliases().toList().filter { it.startsWith(namespace) && it != namespace + keep }
        aliases.forEach { ks.deleteEntry(it) }
        if (keep == null) dao.clearAll() else dao.clearOtherAccounts(keep)
    }
    /** Freeze the request identity before sending. Different content cannot silently replace an ambiguous request. */
    suspend fun requestId(uid: String, kind: String, payload: Map<String, Any>, draft: ByteArray? = null): String? {
        val body = canonical(payload).toString()
        val saved = read(uid, kind, "attempt")?.let { JSONObject(String(it, Charsets.UTF_8)) }
        if (saved != null) return if (saved.getString("payload") == body) saved.getString("requestId") else null
        val id = java.util.UUID.randomUUID().toString()
        put(uid, kind, "attempt", JSONObject().put("payload", body).put("requestId", id).put("draft", draft?.let { android.util.Base64.encodeToString(it, android.util.Base64.NO_WRAP) } ?: "").toString().toByteArray(Charsets.UTF_8))
        return id
    }
    /** The attempt and queue marker commit together. Legacy interrupted attempts are recovered
     * with their original request identity, never replaced by a different payload. */
    suspend fun queueRequest(uid: String, kind: String, payload: Map<String, Any>, draft: ByteArray): String? {
        val account = accountKey(uid)
        val body = canonical(payload).toString()
        val previous = read(uid, kind, "attempt")?.let { JSONObject(String(it, Charsets.UTF_8)) }
        if (previous != null && previous.getString("payload") != body) return null
        val id = previous?.getString("requestId") ?: java.util.UUID.randomUUID().toString()
        val marker = read(uid, kind, "queued")?.let { String(it, Charsets.UTF_8) }
        check(marker == null || marker == id) { "Queue identity mismatch" }
        if (marker != null) return id
        val attempt = previous ?: JSONObject().put("payload", body).put("requestId", id)
            .put("draft", android.util.Base64.encodeToString(draft, android.util.Base64.NO_WRAP))
        val bytes = attempt.toString().toByteArray(Charsets.UTF_8)
        check(bytes.size <= 128 * 1024)
        // Room's list @Insert is one SQLite transaction; photo chunks were already committed.
        dao.putChunks(listOf(encrypt(account, kind, "attempt", bytes),
            encrypt(account, kind, "queued", id.toByteArray(Charsets.UTF_8))))
        return id
    }
    /** Separate encrypted immutable request buckets. Atomically move a draft and its photo into an outbox. */
    private fun outbox(kind: String) = "outbox:$kind"
    private fun outboxPhoto(kind: String, id: String) = "outbox-photo:$kind:$id"
    private fun outboxAttention(kind: String) = "outbox-attention:$kind"
    suspend fun outboxIds(uid: String, kind: String) = dao.slots(accountKey(uid), outbox(kind))
    suspend fun outboxAttempt(uid: String, kind: String, id: String) = read(uid, outbox(kind), id)
    suspend fun outboxAttachment(uid: String, kind: String, id: String) = read(uid, outboxPhoto(kind,id), "photo")
    suspend fun outboxNeedsAttention(uid: String, kind: String, id: String) = read(uid, outboxAttention(kind), id) != null
    suspend fun flagOutbox(uid: String, kind: String, id: String) {
        if (outboxAttempt(uid,kind,id) != null) put(uid,outboxAttention(kind),id,byteArrayOf(1))
    }
    suspend fun freezeMultiple(uid: String, kind: String, payload: Map<String, Any>, draft: ByteArray): String? {
        val body = canonical(payload).toString()
        val previous = read(uid, kind, "attempt")?.let { JSONObject(String(it, Charsets.UTF_8)) }
        if (previous != null && previous.getString("payload") != body) return null
        val id = previous?.getString("requestId") ?: java.util.UUID.randomUUID().toString()
        val marker = read(uid,kind,"queued")?.let { String(it,Charsets.UTF_8) }
        check(marker == null || marker == id)
        // Limit outstanding items rather than discarding any locally committed data.
        check(outboxIds(uid,kind).size < 50) { "Publication queue full" }
        val attempt = previous ?: JSONObject().put("payload",body).put("requestId",id)
            .put("draft",android.util.Base64.encodeToString(draft,android.util.Base64.NO_WRAP))
        val bytes = attempt.toString().toByteArray(Charsets.UTF_8)
        check(bytes.size <= 128 * 1024)
        moveAttempt(uid,kind,id,bytes)
        return id
    }
    private suspend fun moveAttempt(uid: String, kind: String, id: String, bytes: ByteArray) {
        val account = accountKey(uid)
        val queueRows = mutableListOf(encrypt(account,outbox(kind),id,bytes))
        read(uid,kind,"photo")?.let { photo ->
            val bucket = outboxPhoto(kind,id)
            for ((index,start) in (0 until photo.size step 256 * 1024).withIndex()) {
                queueRows += encrypt(account,bucket,"photo:$index",photo.copyOfRange(start,minOf(photo.size,start+256*1024)))
            }
        }
        if (read(uid,kind,"attention") != null) queueRows += encrypt(account,outboxAttention(kind),id,byteArrayOf(1))
        dao.freezeOutbox(account,kind,queueRows)
    }
    suspend fun migrateQueued(uid: String, kind: String) {
        val marker = read(uid,kind,"queued") ?: return
        val bytes = requireNotNull(read(uid,kind,"attempt"))
        val attempt = JSONObject(String(bytes,Charsets.UTF_8))
        val id = attempt.getString("requestId")
        check(String(marker,Charsets.UTF_8) == id)
        check(outboxAttempt(uid,kind,id) == null)
        moveAttempt(uid,kind,id,bytes)
    }
    suspend fun finishMultiple(uid: String, kind: String, id: String, rows: Map<String,ByteArray>) {
        val account = accountKey(uid); val bucket = "history:$kind"
        val encrypted = rows.map { (recordId,bytes) ->
            check(recordId != "@snapshot" && bytes.size <= 128 * 1024)
            encrypt(account,bucket,recordId,bytes)
        } + encrypt(account,bucket,"@snapshot",byteArrayOf(1))
        dao.finishOutbox(account,bucket,outbox(kind),id,outboxPhoto(kind,id),outboxAttention(kind),encrypted)
    }
    suspend fun frozenDraft(uid: String, kind: String): ByteArray? = read(uid,kind,"attempt")?.let {
        JSONObject(String(it,Charsets.UTF_8)).optString("draft").takeIf(String::isNotBlank)?.let { encoded ->
            android.util.Base64.decode(encoded, android.util.Base64.NO_WRAP)
        }
    }
    suspend fun history(uid: String, kind: String): List<ByteArray> {
        val account = accountKey(uid); val bucket = "history:$kind"
        return dao.rows(account, bucket).filter { !it.slot.startsWith("@") }.map { decrypt(account, bucket, it.slot, it) }
    }
    suspend fun historyPage(uid: String,kind: String,limit: Int): List<ByteArray> {
        val account = accountKey(uid); val bucket = "history:$kind"
        return dao.historyPage(account,bucket,limit).map { decrypt(account,bucket,it.slot,it) }
    }
    suspend fun hasHistory(uid: String, kind: String): Boolean = dao.count(accountKey(uid), "history:$kind", "@snapshot") != 0
    suspend fun replaceHistory(uid: String, kind: String, rows: Map<String, ByteArray>, complete: Boolean = false) {
        val account = accountKey(uid); val bucket = "history:$kind"
        val encrypted = rows.map { (id, bytes) ->
            check(id != "@snapshot")
            check(bytes.size <= 128 * 1024)
            encrypt(account, bucket, id, bytes)
        }
        val completeRows = encrypted + encrypt(account, bucket, "@snapshot", byteArrayOf(1))
        if (complete) dao.reconcileAndComplete(account, kind, bucket, completeRows)
        else dao.replaceHistory(account, bucket, completeRows)
    }
    suspend fun historyCursor(uid: String, kind: String): Long? = read(uid,"history:$kind","@cursor")?.let {
        String(it,Charsets.UTF_8).toLong().also { cursor -> check(cursor >= 0) }
    }
    suspend fun historyRecord(uid: String, kind: String, id: String): ByteArray? = read(uid,"history:$kind",id)
    suspend fun applyHistoryBatch(uid: String, kind: String, replacement: Boolean, cursor: Long?,
        changes: Map<String,ByteArray?>, complete: String?, acceptedPhoto: Triple<String,Long,ByteArray>? = null) {
        val account = accountKey(uid); val bucket = "history:$kind"
        val rows = changes.mapNotNull { (id,bytes) ->
            check(!id.startsWith("@"))
            bytes?.let { check(it.size <= 128*1024); encrypt(account,bucket,id,it) }
        }.toMutableList()
        rows += encrypt(account,bucket,"@snapshot",byteArrayOf(1))
        if (cursor != null) rows += encrypt(account,bucket,"@cursor",cursor.toString().toByteArray(Charsets.UTF_8))
        acceptedPhoto?.takeIf { (id,revision,_) -> !hasPublishedPhoto(uid,kind,id,revision) }?.let { (id,revision,bytes) ->
            check(isJpeg(bytes))
            val photoBucket = publishedPhotoBucket(kind,id,revision)
            for ((index,start) in (0 until bytes.size step 256*1024).withIndex()) {
                rows += encrypt(account,photoBucket,"photo:$index",bytes.copyOfRange(start,minOf(bytes.size,start+256*1024)))
            }
        }
        dao.applyHistoryBatch(account,bucket,replacement,changes.filterValues { it == null }.keys.toList(),rows,
            outbox(kind),complete,complete?.let { outboxPhoto(kind,it) }.orEmpty(),outboxAttention(kind),cursor == null)
    }
    private fun publishedPhotoBucket(kind: String, id: String, revision: Long) = "history-photo:$kind:$id:$revision"
    suspend fun publishedPhoto(uid: String, kind: String, id: String, revision: Long) = read(uid,publishedPhotoBucket(kind,id,revision),"photo")
    suspend fun hasPublishedPhoto(uid: String, kind: String, id: String, revision: Long) = hasPhoto(uid,publishedPhotoBucket(kind,id,revision))
    suspend fun photoUnavailable(uid: String, kind: String, id: String, revision: Long) =
        read(uid,publishedPhotoBucket(kind,id,revision),"unavailable") != null
    suspend fun markPhotoUnavailable(uid: String, kind: String, id: String, revision: Long) =
        put(uid,publishedPhotoBucket(kind,id,revision),"unavailable",byteArrayOf(1))
    suspend fun putPublishedPhoto(uid: String, kind: String, id: String, revision: Long, photo: ByteArray) = put(uid,publishedPhotoBucket(kind,id,revision),"photo",photo)
    suspend fun prunePhotoVersions(uid: String,kind: String,id: String,keep: Long?) {
        val account = accountKey(uid)
        val allowed = keep?.let { publishedPhotoBucket(kind,id,it) }
        dao.kindsWithPrefix(account,"history-photo:$kind:$id:").filterNot { it == allowed }.forEach { dao.clearKind(account,it) }
    }
    suspend fun prunePublishedPhotos(uid: String, kind: String, valid: Set<Pair<String,Long>>) {
        val account = accountKey(uid)
        val allowed = valid.map { (id,revision) -> publishedPhotoBucket(kind,id,revision) }.toSet()
        dao.kindsWithPrefix(account,"history-photo:$kind:").filterNot { it in allowed }.forEach { dao.clearKind(account,it) }
    }
    suspend fun hasAttempt(uid: String, kind: String) = dao.count(accountKey(uid),kind,"attempt") != 0
}
