package com.kutchmuslim.enterprise.features.shared

import android.content.Context
import android.os.SystemClock
import android.provider.Settings
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.kutchmuslim.enterprise.app.startup.OfflineHomeLeaseStore
import com.kutchmuslim.enterprise.features.jobs.JobsPhotoConnectivity
import com.kutchmuslim.enterprise.features.jobs.verifiedDirectoryMobile
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** Only explicit, server-returned directory phone fields; no private profile lookup.
 * Ciphertext is separate from sanitized Room pages. AAD binds account, feature and subject.
 * All disk/crypto operations other than revocation are called on Dispatchers.IO. */
internal object OfflineContactGrants {
    private val context get() = FirebaseApp.getInstance().applicationContext
    private val prefs by lazy { context.getSharedPreferences("kmc_offline_contact_grants_v1", Context.MODE_PRIVATE) }
    private const val ALIAS = "kmc_offline_contact_aes_v1"
    private val changes = MutableStateFlow(0L)
    val revision = changes.asStateFlow()
    private var active = FirebaseAuth.getInstance().currentUser?.uid
    private var generation = 0L
    private val revoked = mutableMapOf<String, Long>()
    private fun current(uid: String) = uid.isNotBlank() && FirebaseAuth.getInstance().currentUser?.uid == uid
    private fun boot() = runCatching { Settings.Global.getInt(context.contentResolver, "boot_count", -1) }.getOrDefault(-1)
    private fun account(uid: String) = DirectoryPhotoWork.hash("contact:$uid")
    private fun key(uid: String, feature: String, subject: String) = "$feature:${DirectoryPhotoWork.hash("${account(uid)}:$subject")}"
    init {
        FirebaseAuth.getInstance().addAuthStateListener { auth ->
            synchronized(this) { if (active != auth.currentUser?.uid) { clearAll(); active = auth.currentUser?.uid } }
        }
    }
    @Synchronized fun clearAll() {
        generation++
        prefs.edit().clear().commit()
        changes.value++
    }
    @Synchronized fun clearFeature(feature: String) {
        if (feature !in OfflineContactPolicy.features) return
        revoked[feature] = SystemClock.elapsedRealtime()
        val editor = prefs.edit()
        prefs.all.keys.filter { it.startsWith("$feature:") }.forEach { editor.remove(it) }
        editor.commit(); changes.value++
    }
    @Synchronized fun ticket(): Long = generation
    private fun secret(create: Boolean): SecretKey? {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        if (!create) return null
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").apply {
            init(KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256).build())
        }.generateKey()
    }
    private fun encrypt(k: String, value: String, secret: SecretKey): String {
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.ENCRYPT_MODE, secret); c.updateAAD(k.toByteArray(Charsets.UTF_8))
        return Base64.encodeToString(c.iv + c.doFinal(value.toByteArray(Charsets.UTF_8)), Base64.NO_WRAP)
    }
    private fun decrypt(k: String, blob: String, secret: SecretKey): List<String>? = runCatching {
        val bytes = Base64.decode(blob, Base64.NO_WRAP)
        require(bytes.size in 29..256)
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.DECRYPT_MODE, secret, GCMParameterSpec(128, bytes.copyOfRange(0, 12)))
        c.updateAAD(k.toByteArray(Charsets.UTF_8))
        String(c.doFinal(bytes.copyOfRange(12, bytes.size)), Charsets.UTF_8).split('|').takeIf { it.size == 4 }
    }.getOrNull()
    /** A missing/blank phone in a successful row is a negative grant, not permission to use an older number. */
    @Synchronized fun reconcile(uid: String, feature: String, rows: List<*>, ticket: Long, issued: Long) {
        if (feature !in OfflineContactPolicy.features || ticket != generation || !current(uid) || rows.size > 40) return
        val now = SystemClock.elapsedRealtime(); val bootCount = boot()
        if (issued <= (revoked[feature] ?: -1L) || now - issued !in 0..120_000L) return
        runCatching {
            val secret = secret(true) ?: return
            val owner = account(uid)
            if (prefs.getString("account", null) != owner) prefs.edit().clear().putString("account", owner).commit()
            val editor = prefs.edit()
            val wall = System.currentTimeMillis() - (now - issued)
            for (raw in rows) {
                val row = raw as? Map<*, *> ?: continue
                val subject = row["uid"] as? String ?: continue
                if (!OfflineContactPolicy.eligible(feature, subject) || row["type"] != feature) continue
                val k = key(uid, feature, subject)
                val old = prefs.getString(k, null)?.let { decrypt(k, it, secret) }
                if (bootCount >= 0 && old != null && old.getOrNull(2)?.toIntOrNull() == bootCount && (old.getOrNull(1)?.toLongOrNull() ?: -1L) > issued) continue
                val phone = verifiedDirectoryMobile(row["phone"] as? String).orEmpty()
                editor.putString(k, encrypt(k, "$wall|$issued|$bootCount|$phone", secret))
            }
            if (ticket == generation && current(uid)) { editor.commit(); changes.value++ }
        }
    }
    internal data class Grant(val phone: String)
    @Synchronized fun read(uid: String, feature: String, subject: String): Grant? = runCatching {
        if (!current(uid) || JobsPhotoConnectivity.hasNetwork() || !OfflineContactPolicy.eligible(feature, subject)) return null
        val owner = account(uid)
        if (prefs.getString("account", null) != owner) return null
        val k = key(uid, feature, subject)
        val blob = prefs.getString(k, null) ?: return null
        val secret = secret(false) ?: return null
        val fields = decrypt(k, blob, secret) ?: return null
        val phone = verifiedDirectoryMobile(fields[3]) ?: return null
        if (!OfflineContactPolicy.permits(OfflineHomeLeaseStore(context).hasGrant(uid),
                fields[0].toLongOrNull() ?: return null, fields[1].toLongOrNull() ?: return null)) return null
        Grant(phone).takeIf { current(uid) && !JobsPhotoConnectivity.hasNetwork() }
    }.getOrNull()
}
