package com.kutchmuslim.enterprise.features.profile

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.AtomicFile
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.KeyStore
import java.security.MessageDigest
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** One frozen ordinary-save request per account, in no-backup private storage. IO dispatcher only. */
internal object PrivateProfileSaveOutbox {
    private const val MAX_BYTES = 256 * 1024
    internal fun accountKey(uid: String) = MessageDigest.getInstance("SHA-256")
        .digest(uid.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it.toInt() and 255) }
    private fun file(context: Context, uid: String): AtomicFile {
        val folder = File(context.noBackupFilesDir, "profile_save_outbox")
        check(folder.isDirectory || folder.mkdirs())
        return AtomicFile(File(folder, accountKey(uid) + ".bin"))
    }
    private fun key(uid: String, create: Boolean): SecretKey {
        val alias = "kmc.profile.outbox.v1." + accountKey(uid)
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getKey(alias, null) as? SecretKey)?.let { return it }
        check(create) { "Outbox key missing" }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").apply {
            init(KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).setKeySize(256).build())
        }.generateKey()
    }
    private fun aad(uid: String) = ("kmc-profile-outbox-v1:" + uid).toByteArray(Charsets.UTF_8)
    private fun encode(value: Any?): Any = when (value) {
        null -> JSONObject.NULL
        is Map<*, *> -> JSONObject().apply { value.forEach { (k, v) -> put(k as String, encode(v)) } }
        is List<*> -> JSONArray().apply { value.forEach { put(encode(it)) } }
        is String, is Boolean, is Number -> value
        else -> error("Unsupported outbox value")
    }
    private fun decode(value: Any?): Any? = when (value) {
        null, JSONObject.NULL -> null
        is JSONObject -> value.keys().asSequence().associateWith { decode(value.get(it)) }
        is JSONArray -> (0 until value.length()).map { decode(value.get(it)) }
        is String, is Boolean, is Number -> value
        else -> error("Unsupported outbox value")
    }
    @Suppress("UNCHECKED_CAST")
    @Synchronized fun read(context: Context, uid: String): PendingMainProfileSave? {
        val f = file(context, uid)
        if (!f.baseFile.exists() && !File(f.baseFile.path + ".bak").exists()) return null
        val bytes = f.readFully()
        check(bytes.size in 29..MAX_BYTES && bytes[0] == 1.toByte())
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key(uid, false), GCMParameterSpec(128, bytes.copyOfRange(1, 13)))
        cipher.updateAAD(aad(uid))
        val data = JSONObject(String(cipher.doFinal(bytes.copyOfRange(13, bytes.size)), Charsets.UTF_8))
        check(data.getInt("version") == 1)
        val revision = data.getLong("revision")
        val main = decode(data.getJSONObject("main")) as Map<String, Any>
        val bilingual = decode(data.getJSONObject("bilingual")) as Map<String, Map<String, String>>
        val specialized = decode(data.getJSONArray("specialized")) as List<Map<String, Any?>>
        val types = decode(data.getJSONArray("types")) as List<String>
        return PendingMainProfileSave(MainProfileEditBaseline.restore(revision), main, bilingual,
            specialized, types, data.getString("token"))
    }
    @Synchronized fun put(context: Context, uid: String, request: PendingMainProfileSave) {
        check(read(context, uid) == null) { "A save is already pending" }
        val data = JSONObject().apply {
            put("version", 1); put("token", request.token); put("revision", requireNotNull(request.baseline.revision))
            put("main", encode(request.main)); put("bilingual", encode(request.bilingual))
            put("specialized", encode(request.specialized)); put("types", encode(request.modifiedTypes))
        }.toString().toByteArray(Charsets.UTF_8)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key(uid, true)); cipher.updateAAD(aad(uid))
        check(cipher.iv.size == 12)
        val bytes = byteArrayOf(1) + cipher.iv + cipher.doFinal(data)
        check(bytes.size <= MAX_BYTES)
        val f = file(context, uid)
        val output = f.startWrite()
        try { output.write(bytes); f.finishWrite(output) }
        catch (e: Exception) { f.failWrite(output); throw e }
    }
    @Synchronized fun remove(context: Context, uid: String, token: String) {
        val current = read(context, uid) ?: return
        check(current.token == token) { "Pending save changed" }
        val f = file(context, uid)
        f.delete()
        check(!f.baseFile.exists() && !File(f.baseFile.path + ".bak").exists() && !File(f.baseFile.path + ".new").exists())
    }
}
