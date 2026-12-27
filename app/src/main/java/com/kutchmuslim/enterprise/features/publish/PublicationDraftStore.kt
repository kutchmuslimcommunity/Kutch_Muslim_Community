package com.kutchmuslim.enterprise.features.publish

import android.content.Context
import android.net.Uri
import com.google.firebase.auth.FirebaseAuth
import com.kutchmuslim.enterprise.core.database.PublicationLocalDatabase
import com.kutchmuslim.enterprise.core.common.bilingual.BilingualText
import kotlinx.coroutines.*
import org.json.JSONObject
import java.io.ByteArrayOutputStream

internal data class PublicationDraftSnapshot(val fields: Map<String,String>, val translations: Map<String,BilingualText>, val consent: Boolean) {
    fun encode(): ByteArray = JSONObject().put("fields", JSONObject(fields)).put("bilingualFields",
        JSONObject(translations.mapValues { JSONObject(it.value.toPayload()) })).put("consent", consent).toString().toByteArray(Charsets.UTF_8)
    companion object {
        fun decode(bytes: ByteArray): PublicationDraftSnapshot {
            val raw = JSONObject(String(bytes, Charsets.UTF_8))
            val obj = raw.getJSONObject("fields")
            val fields = obj.keys().asSequence().associateWith { obj.getString(it) }
            val bilingual = raw.getJSONObject("bilingualFields")
            val map = bilingual.keys().asSequence().associateWith { key ->
                val b = bilingual.getJSONObject(key)
                BilingualText(b.getString("originalText"),b.getString("nameEn"),b.getString("nameGu"),b.getString("sourceLanguage"),b.getString("counterpartStatus"))
            }
            return PublicationDraftSnapshot(fields,map,raw.getBoolean("consent"))
        }
    }
}

/** Serial, app-owned IO: a screen leaving composition does not cancel already queued draft writes. */
internal object PublicationDraftStore {
    private val dispatcher = Dispatchers.IO.limitedParallelism(1)
    private val scope = CoroutineScope(SupervisorJob() + dispatcher)
    private val gate = kotlinx.coroutines.sync.Mutex()
    private var installed = false
    private val draftGenerations = java.util.concurrent.ConcurrentHashMap<String,Long>()
    private fun draftKey(uid: String, kind: String) = "$uid:$kind"
    internal fun invalidateDraftWrites(uid: String, kind: String) {
        draftGenerations.merge(draftKey(uid,kind),1L) { a,b -> a+b }
    }
    private fun vault(context: Context) = PublicationDraftVault(PublicationLocalDatabase.getInstance(context).publications())
    @Synchronized fun install(context: Context) {
        if (installed) return
        installed = true
        val app = context.applicationContext
        FirebaseAuth.getInstance().addAuthStateListener { auth ->
            val uid = auth.currentUser?.uid
            scope.launch {
                gate.lock()
                try { if (java.io.File(app.noBackupFilesDir,"kmc_publish_private.db").exists()) vault(app).retainOnly(uid) } catch (e: CancellationException) { throw e }
                catch (_: Exception) { android.util.Log.w("KMCPublish", "Private draft cleanup failed") }
                finally { gate.unlock() }
            }
        }
    }
    internal suspend fun <T> access(context: Context, uid: String, block: suspend (PublicationDraftVault)->T): T = withContext(dispatcher) {
        gate.lock()
        try {
            check(PublicationSyncWork.canAccess(uid)) { "Account changed or publication access revoked" }
            val lease = PublicationSyncWork.session()
            val result = block(vault(context.applicationContext))
            check(PublicationSyncWork.valid(uid,lease)) { "Account changed or publication access revoked" }
            result
        } finally { gate.unlock() }
    }
    internal suspend fun clearRevoked(context: Context,uid: String,allowed:()->Boolean) = withContext(dispatcher) {
        gate.lock()
        try { if (allowed() && PublicationRepository.isOwner(uid)) vault(context.applicationContext).retainOnly(null) }
        finally { gate.unlock() }
    }
    suspend fun load(context: Context, uid: String, kind: String) = access(context,uid) { v ->
        v.migrateQueued(uid,kind)
        invalidateDraftWrites(uid,kind)
        (v.frozenDraft(uid,kind) ?: v.read(uid,kind,"draft"))?.let { PublicationDraftSnapshot.decode(it) } to v.hasPhoto(uid,kind)
    }
    fun persist(context: Context, uid: String, kind: String, snapshot: PublicationDraftSnapshot, onFailure: ()->Unit) {
        val app = context.applicationContext
        val key = draftKey(uid,kind)
        val generation = draftGenerations[key] ?: 0L
        val lease = PublicationSyncWork.session()
        scope.launch {
            try { access(app,uid) {
                if (PublicationSyncWork.valid(uid,lease) && (draftGenerations[key] ?: 0L) == generation && !it.hasAttempt(uid,kind))
                    it.put(uid,kind,"draft",snapshot.encode())
            } }
            catch (e: CancellationException) { throw e }
            catch (_: Exception) { withContext(Dispatchers.Main) { if (PublicationRepository.isOwner(uid)) onFailure() } }
        }
    }
    suspend fun storePhoto(context: Context, uid: String, kind: String, uri: Uri) = access(context,uid) { v ->
        check(!v.hasAttempt(uid,kind)) { "Previous submission is unresolved" }
        val bytes = readPhoto(context,uri)
        v.put(uid,kind,"photo",bytes)
    }
    suspend fun readPhoto(context: Context, uri: Uri): ByteArray = withContext(dispatcher) {
        val out = ByteArrayOutputStream()
        context.contentResolver.openInputStream(uri)?.use { input ->
            val buffer = ByteArray(8192)
            while (true) { val n = input.read(buffer); if (n < 0) break; check(out.size()+n <= PublicationDraftVault.MAX_PHOTO); out.write(buffer,0,n) }
        } ?: error("Photo unavailable")
        out.toByteArray().also { check(PublicationDraftVault.isJpeg(it)) { "Invalid JPEG" } }
    }
    suspend fun photo(context: Context, uid: String, kind: String) = access(context,uid) { it.read(uid,kind,"photo") }
    suspend fun freeze(context: Context, uid: String, kind: String, snapshot: PublicationDraftSnapshot, payload: Map<String,Any>): String? = access(context,uid) { v ->
        val id = v.requestId(uid,kind,payload,snapshot.encode())
        if(id != null) v.put(uid,kind,"draft",snapshot.encode())
        id
    }
    suspend fun frozenDraft(context: Context, uid: String, kind: String) = access(context,uid) { v ->
        v.frozenDraft(uid,kind)?.let { PublicationDraftSnapshot.decode(it) }
    }
    suspend fun hasAttempt(context: Context, uid: String, kind: String) = access(context,uid) { it.hasAttempt(uid,kind) }
    suspend fun clear(context: Context, uid: String, kind: String) = access(context,uid) { it.clearKind(uid,kind) }
}
