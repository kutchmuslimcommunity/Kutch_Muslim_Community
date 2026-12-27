package com.kutchmuslim.enterprise.features.safety

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import java.util.UUID
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import org.json.JSONArray
import org.json.JSONObject

/**
 * AES-GCM encrypted, app-private, bounded queue. Fail closed if Android Keystore
 * is unavailable: no unencrypted GPS files, logs, backups or network retries.
 * Never uploads after a session stops, expires or loses consent.
 */
internal class SafetyOfflineQueue(private val context: Context, private val owner: String,
    private val session: String) {
    data class Sample(val id: String, val atMs: Long, val latitude: Double,
        val longitude: Double, val accuracyMeters: Double, val batteryPercent: Int?,
        val charging: Boolean?, val transportMode: String, val modeConfidence: Int,
        val timezoneOffsetMinutes: Int) {
        fun payload(): Map<String,Any> = mutableMapOf<String,Any>(
            "id" to id,"sampledAtMs" to atMs,"latitude" to latitude,
            "longitude" to longitude,"accuracyMeters" to accuracyMeters,
            "transportMode" to transportMode,"modeConfidence" to modeConfidence,
            "timezoneOffsetMinutes" to timezoneOffsetMinutes).apply {
            if (batteryPercent != null && charging != null) {
                put("batteryPercent",batteryPercent);put("charging",charging)
            }
        }
    }
    companion object {
        private const val STORE="kmc_safety_queue_v4"
        private const val KEY="kmc_safety_offline_key_v4"
        const val MAX_SAMPLES=180
        const val MAX_AGE_MS=90*60*1000L
        /** Explicit Stop also purges queues left by interrupted or killed services. */
        fun clearAll(context: Context): Boolean =
            context.getSharedPreferences(STORE, Context.MODE_PRIVATE)
                .edit().clear().commit()
        private fun secret():SecretKey {
            val store=KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
            val existing=store.getKey(KEY,null) as? SecretKey
            if (existing!=null) return existing
            val keygen=KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore")
            keygen.init(KeyGenParameterSpec.Builder(KEY,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256).build())
            return keygen.generateKey()
        }
    }
    private val pref=context.getSharedPreferences(STORE,Context.MODE_PRIVATE)
    private val slot="queue_${owner.hashCode()}" // no raw owner UID in preference key
    private fun encrypt(clear: ByteArray):String {
        val cipher=Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE,secret())
        val joined=cipher.iv + cipher.doFinal(clear)
        return Base64.encodeToString(joined,Base64.NO_WRAP)
    }
    private fun decrypt(value:String):ByteArray {
        val blob=Base64.decode(value,Base64.NO_WRAP)
        require(blob.size>28)
        val cipher=Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE,secret(),GCMParameterSpec(128,blob.copyOfRange(0,12)))
        return cipher.doFinal(blob.copyOfRange(12,blob.size))
    }
    fun read(now:Long=System.currentTimeMillis()):List<Sample> {
        val encoded=pref.getString(slot,null) ?: return emptyList()
        return try {
            val root=JSONObject(String(decrypt(encoded),Charsets.UTF_8))
            if (root.optString("owner")!=owner || root.optString("session")!=session) {
                clear(); emptyList()
            } else {
                val arr=root.getJSONArray("samples")
                (0 until arr.length()).mapNotNull { i ->
                    val o=arr.optJSONObject(i) ?: return@mapNotNull null
                    val at=o.optLong("sampledAtMs",0)
                    if (at<=0 || at>now+10000 || now-at>MAX_AGE_MS) null else Sample(
                        o.getString("id"),at,o.getDouble("latitude"),o.getDouble("longitude"),
                        o.getDouble("accuracyMeters"),
                        if(o.has("batteryPercent"))o.getInt("batteryPercent") else null,
                        if(o.has("charging"))o.getBoolean("charging") else null,
                        o.optString("transportMode","unknown"),o.optInt("modeConfidence",0),
                        o.optInt("timezoneOffsetMinutes",0))
                }
            }
        } catch (_:Exception) {clear();emptyList()}
    }
    fun append(atMs:Long,latitude:Double,longitude:Double,accuracy:Double,
               battery:Int?,charging:Boolean?,mode:SafetyMotionRecognition.Mode):Boolean {
        if(!latitude.isFinite() || !longitude.isFinite() || accuracy !in 0.0..2500.0 ||
            atMs>System.currentTimeMillis()+10000 ||
            System.currentTimeMillis()-atMs>MAX_AGE_MS) return false
        val now=System.currentTimeMillis()
        val retained=read(now).filter { it.atMs<atMs }.takeLast(MAX_SAMPLES-1)
        val result=retained+Sample(UUID.randomUUID().toString(),atMs,latitude,longitude,
            accuracy,battery,charging,mode.value,mode.confidence,
            java.util.TimeZone.getDefault().getOffset(atMs)/60000)
        return save(result)
    }
    fun acknowledge(ids:Set<String>):Boolean=save(read().filterNot { it.id in ids })
    private fun save(rows:List<Sample>):Boolean = try {
        val arr=JSONArray()
        rows.takeLast(MAX_SAMPLES).forEach { row -> arr.put(JSONObject(row.payload())) }
        val root=JSONObject().put("owner",owner).put("session",session).put("samples",arr)
        pref.edit().putString(slot,encrypt(root.toString().toByteArray())).commit()
    }catch (_:Exception){false}
    fun clear() {pref.edit().remove(slot).commit()}
}
