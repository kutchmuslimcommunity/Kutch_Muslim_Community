package com.kutchmuslim.enterprise.features.members

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.functions.FirebaseFunctionsException
import com.kutchmuslim.enterprise.core.database.*
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONObject
import java.security.KeyStore
import java.security.MessageDigest
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** Dedicated encrypted Room rows. No expiry clock and no fallback to an unapproved collection. */
internal object LeadershipRepository {
    private val auth get() = FirebaseAuth.getInstance()
    private val dao get() = KmcDatabase.getInstance(FirebaseApp.getInstance().applicationContext).memberLeadershipDao()
    private val work = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val gate = Mutex()
    private const val ALIAS = "kmc_member_v3_aes"
    @Volatile private var generation = 0L
    @Volatile private var active = auth.currentUser?.uid.orEmpty()
    init { auth.addAuthStateListener { a ->
        val next = a.currentUser?.uid.orEmpty()
        if (active != next) { val old=active; active = next; generation++; work.launch { gate.withLock { dao.clearOtherAccounts(account(next)); photoDir(old).deleteRecursively() } } }
    } }
    fun revokeLocal() {
        generation++
        val uid=auth.currentUser?.uid.orEmpty()
        work.launch { gate.withLock { dao.clearAccount(account(uid)); dao.clearOtherAccounts(account(uid)); photoDir(uid).deleteRecursively() } }
    }
    private fun hash(s: String) = MessageDigest.getInstance("SHA-256").digest(s.toByteArray()).joinToString("") { "%02x".format(it.toInt() and 255) }
    private fun account(uid: String) = "member-v3:" + hash(uid)
    private fun key(uid: String, scope: LeadershipScope, cursor: String?) = "member-v3:" + hash(uid + ":" + JSONObject(scope.args(cursor)).toString())
    private fun current(uid: String, ticket: Long) = uid.isNotBlank() && auth.currentUser?.uid == uid && generation == ticket
    private fun secret(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        return ks.getKey(ALIAS,null) as? SecretKey ?: KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore").apply {
            init(KeyGenParameterSpec.Builder(ALIAS,KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).setKeySize(256).build())
        }.generateKey()
    }
    private fun encrypt(aad: String, text: String): String {
        val c=Cipher.getInstance("AES/GCM/NoPadding"); c.init(Cipher.ENCRYPT_MODE,secret()); c.updateAAD(aad.toByteArray())
        return Base64.encodeToString(c.iv+c.doFinal(text.toByteArray()),Base64.NO_WRAP)
    }
    private fun decrypt(aad: String, text: String): String {
        val b=Base64.decode(text,Base64.NO_WRAP); require(b.size>=28)
        val c=Cipher.getInstance("AES/GCM/NoPadding"); c.init(Cipher.DECRYPT_MODE,secret(),GCMParameterSpec(128,b.copyOfRange(0,12))); c.updateAAD(aad.toByteArray())
        return String(c.doFinal(b.copyOfRange(12,b.size)),Charsets.UTF_8)
    }
    private fun member(o: JSONObject) = LeadershipMember(o.getString("id"),o.getString("name"),o.optString("nameGu"),o.getString("role"),
        o.getString("samaj"),o.optInt("age",-1).takeIf { it in 0..126 },o.optString("taluka"),o.optString("cityVillage"),o.optBoolean("selfDeclared"),o.optString("photoVersion").takeUnless { it=="null" }.orEmpty())
    private fun photoDir(uid:String) = java.io.File(FirebaseApp.getInstance().applicationContext.noBackupFilesDir,"member-portraits/"+account(uid))
    suspend fun portrait(uid:String,scope:LeadershipScope,p:LeadershipMember,online:Boolean): android.graphics.Bitmap? = withContext(Dispatchers.IO) {
        val ticket=generation
        if(!current(uid,ticket)||!p.photoVersion.matches(Regex("[a-f0-9]{64}")))return@withContext null
        val k=hash(uid+":"+p.photoVersion);val file=java.io.File(photoDir(uid),k)
        val saved=gate.withLock { if(current(uid,ticket)&&file.isFile&&file.length()<=240000) runCatching { decrypt(k,file.readText()) }.getOrNull() else null }
        val encoded=saved ?: if(online) {
            val args=scope.args(null)+mapOf("operation" to "photo","id" to p.id,"version" to p.photoVersion)
            val response=LeadershipCallable.call(uid,args)
            val jpeg=response["jpeg"] as? String ?: return@withContext null
            if(response["version"]!=p.photoVersion||jpeg.length>160000)return@withContext null
            gate.withLock { if(!current(uid,ticket))return@withContext null;file.parentFile?.mkdirs();val tmp=java.io.File(file.parentFile,k+".tmp");tmp.writeText(encrypt(k,jpeg));if(!tmp.renameTo(file))tmp.delete() };jpeg
        } else return@withContext null
        if(!current(uid,ticket))return@withContext null
        val bytes=Base64.decode(encoded,Base64.NO_WRAP);if(bytes.size>120000)return@withContext null
        val opts=android.graphics.BitmapFactory.Options().apply { inSampleSize=2 }
        android.graphics.BitmapFactory.decodeByteArray(bytes,0,bytes.size,opts)
    }
    suspend fun saved(uid: String, scope: LeadershipScope, cursor: String?): LeadershipPage? = withContext(Dispatchers.IO) {
        val ticket=generation; if(!current(uid,ticket)) return@withContext null
        gate.withLock {
            if(!current(uid,ticket)) return@withLock null
            val k=key(uid,scope,cursor); val page=dao.page(k,account(uid)) ?: return@withLock null
            val rows=dao.rows(k).map { member(JSONObject(decrypt("$k:${it.position}",it.fieldsJson))) }
            if(!current(uid,ticket)) null else LeadershipPage(rows,page.nextCursor?.let { decrypt("$k:cursor",it) })
        }
    }
    suspend fun sync(uid: String, scope: LeadershipScope, cursor: String?) {
        val ticket=generation; check(current(uid,ticket))
        try {
            val raw=LeadershipCallable.call(uid,scope.args(cursor))
            val list=raw["members"] as? List<*> ?: error("MEMBER_INVALID_RESPONSE"); require(list.size<=20)
            withContext(Dispatchers.IO) { gate.withLock {
                check(current(uid,ticket)); dao.clearOtherAccounts(account(uid))
                val k=key(uid,scope,cursor)
                val rows=list.mapIndexed { i,rawRow ->
                    val r=rawRow as? Map<*,*> ?: error("MEMBER_INVALID_ROW")
                    val o=JSONObject(); listOf("id","name","nameGu","role","samaj","age","taluka","cityVillage","selfDeclared","photoVersion").forEach { f -> o.put(f,r[f] ?: JSONObject.NULL) }
                    val m=member(o); require(m.id.isNotBlank()&&m.name.isNotBlank()&&m.role in setOf("President","Vice President","Treasurer","Member"))
                    FlashDirectoryRow(k,i,hash(m.id),encrypt("$k:$i",o.toString()))
                }
                val next=(raw["cursor"] as? String)?.takeIf { it.isNotBlank()&&it!=cursor }
                check(current(uid,ticket)); dao.replace(FlashDirectoryPage(k,account(uid),next?.let { encrypt("$k:cursor",it) },System.currentTimeMillis()),rows)
            } }
        } catch (e: FirebaseFunctionsException) {
            if (e.code in setOf(FirebaseFunctionsException.Code.PERMISSION_DENIED)) {
                withContext(Dispatchers.IO) { gate.withLock { dao.clearAccount(account(uid)); photoDir(uid).deleteRecursively() } }
            }
            throw e
        }
    }
}
