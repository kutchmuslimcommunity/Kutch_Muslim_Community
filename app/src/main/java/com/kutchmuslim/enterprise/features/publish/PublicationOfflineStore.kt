package com.kutchmuslim.enterprise.features.publish

import android.content.Context
import com.kutchmuslim.enterprise.core.database.PublicationLocalDatabase
import com.kutchmuslim.enterprise.features.shared.PublicRecord
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.distinctUntilChanged
import org.json.JSONObject
import org.json.JSONArray

internal data class PublicationQueued(val id: String, val payload: Map<String, Any>, val photo: ByteArray?, val attention: Boolean)
internal data class PublicationLocalView(val records: List<PublicRecord>, val queued: Boolean, val known: Boolean, val more: Boolean = false)

/** No clock/TTL. The same encrypted attempt and photo survive process death. */
internal object PublicationOfflineStore {
    val kinds = listOf("death", "job", "event")
    private fun obj(value: JSONObject): Map<String, Any> = value.keys().asSequence().associateWith { decode(value.get(it)) }
    private fun decode(value: Any): Any = when (value) {
        is JSONObject -> obj(value)
        is JSONArray -> (0 until value.length()).map { decode(value.get(it)) }
        else -> value
    }
    internal fun decodeRecord(bytes: ByteArray): PublicRecord {
        val fields = obj(JSONObject(String(bytes, Charsets.UTF_8)))
        return PublicRecord(fields.getValue("id") as String, fields)
    }
    internal fun encodeRecord(record: PublicRecord): ByteArray = PublicationDraftVault.canonical(record.fields + ("id" to record.id)).toString().toByteArray(Charsets.UTF_8)
    internal suspend fun queued(v: PublicationDraftVault, uid: String, kind: String, includePhoto: Boolean): PublicationQueued? {
        val marker = v.read(uid, kind, "queued") ?: return null
        val attempt = JSONObject(String(v.read(uid, kind, "attempt") ?: error("Missing queued attempt"), Charsets.UTF_8))
        check(String(marker, Charsets.UTF_8) == attempt.getString("requestId"))
        return PublicationQueued(attempt.getString("requestId"), obj(JSONObject(attempt.getString("payload"))),
            if (includePhoto) v.read(uid, kind, "photo") else null, v.read(uid, kind, "attention") != null)
    }
    internal suspend fun allQueued(v: PublicationDraftVault, uid: String, kind: String, includePhoto: Boolean = false): List<PublicationQueued> =
        v.outboxIds(uid,kind).map { id ->
            val raw = JSONObject(String(requireNotNull(v.outboxAttempt(uid,kind,id)),Charsets.UTF_8))
            check(raw.getString("requestId") == id)
            PublicationQueued(id,obj(JSONObject(raw.getString("payload"))),
                if (includePhoto) v.outboxAttachment(uid,kind,id) else null,v.outboxNeedsAttention(uid,kind,id))
        }
    internal suspend fun enqueueMultiple(v: PublicationDraftVault, uid: String, kind: String, snapshot: PublicationDraftSnapshot, payload: Map<String,Any>): String? =
        v.freezeMultiple(uid,kind,payload,snapshot.encode())
    suspend fun enqueue(context: Context, uid: String, kind: String, snapshot: PublicationDraftSnapshot, payload: Map<String, Any>): String? =
        PublicationDraftStore.access(context, uid) { v ->
            v.migrateQueued(uid,kind)
            enqueueMultiple(v, uid, kind, snapshot, payload)?.also { PublicationDraftStore.invalidateDraftWrites(uid,kind) }
        }
    internal suspend fun enqueue(v: PublicationDraftVault, uid: String, kind: String, snapshot: PublicationDraftSnapshot, payload: Map<String, Any>): String? {
        return v.queueRequest(uid, kind, payload, snapshot.encode())
    }
    suspend fun pendingIds(context: Context, uid: String, kind: String) = PublicationDraftStore.access(context,uid) { v ->
        v.migrateQueued(uid,kind)
        allQueued(v,uid,kind).filterNot { it.attention }.map { it.id }
    }
    suspend fun pending(context: Context, uid: String, kind: String, id: String, includePhoto: Boolean = true) =
        PublicationDraftStore.access(context, uid) { v ->
            v.migrateQueued(uid,kind)
            val raw = v.outboxAttempt(uid,kind,id) ?: return@access null
            val attempt = JSONObject(String(raw,Charsets.UTF_8))
            check(attempt.getString("requestId") == id)
            PublicationQueued(id,obj(JSONObject(attempt.getString("payload"))),
                if (includePhoto) v.outboxAttachment(uid,kind,id) else null,v.outboxNeedsAttention(uid,kind,id))
        }
    suspend fun attention(context: Context, uid: String, kind: String, id: String) = PublicationDraftStore.access(context, uid) { v ->
        v.flagOutbox(uid,kind,id)
    }
    internal suspend fun reconcile(v: PublicationDraftVault, uid: String, kind: String, records: List<PublicRecord>, token: String?) {
        if (token != null && v.outboxAttempt(uid,kind,token) != null) {
            v.finishMultiple(uid,kind,token,records.associate { it.id to encodeRecord(it) })
            return
        }
        val complete = token != null && queued(v, uid, kind, false)?.id == token
        v.replaceHistory(uid, kind, records.associate { it.id to encodeRecord(it) }, complete)
    }
    suspend fun reconcile(context: Context, uid: String, kind: String, records: List<PublicRecord>, token: String?, allowed: () -> Boolean) =
        PublicationDraftStore.access(context, uid) { v -> check(allowed()); reconcile(v, uid, kind, records, token) }
    suspend fun cursor(context: Context, uid: String, kind: String) = PublicationDraftStore.access(context,uid) { it.historyCursor(uid,kind) }
    internal suspend fun applyBatch(v: PublicationDraftVault, uid: String, kind: String, batch: PublicationHistoryBatch,
        queued: PublicationQueued?, acknowledgedId: String?): Boolean {
        val ack = acknowledgedId?.let { id ->
            if (batch.changes.containsKey(id)) batch.changes[id]
            else if (batch.replacement) null else v.historyRecord(uid,kind,id)?.let(::decodeRecord)
        }
        val complete = queued != null && ack != null && (queued.photo == null || ack.fields["imageAttached"] == true)
        if (batch.replacement || batch.changes.isNotEmpty() || batch.cursor != v.historyCursor(uid,kind) || complete) {
            val acceptedPhoto = if (complete && queued?.photo != null && ack != null && PublicationPhotoCache.eligible(ack))
                Triple(ack.id,requireNotNull(PublicationPhotoCache.revision(ack)),queued.photo) else null
            v.applyHistoryBatch(uid,kind,batch.replacement,batch.cursor,batch.changes.mapValues { (_,record)->record?.let(::encodeRecord) },
                if (complete) queued?.id else null,acceptedPhoto)
            // Delta refresh touches only affected photo versions. Reads also require the current history version.
            if (batch.replacement) PublicationPhotoCache.prune(v,uid,kind)
            else batch.changes.forEach { (id,record) ->
                v.prunePhotoVersions(uid,kind,id,record?.takeIf(PublicationPhotoCache::eligible)?.let(PublicationPhotoCache::revision))
            }
        }
        return queued == null || complete
    }
    suspend fun applyBatch(context: Context,uid: String,kind: String,batch: PublicationHistoryBatch,queued: PublicationQueued?,acknowledgedId: String?,allowed:()->Boolean) =
        PublicationDraftStore.access(context,uid) { v -> check(allowed()); applyBatch(v,uid,kind,batch,queued,acknowledgedId) }
    suspend fun view(context: Context, uid: String, kind: String, limit: Int = 20) = PublicationDraftStore.access(context, uid) { v -> view(v, uid, kind, limit) }
    internal suspend fun view(v: PublicationDraftVault, uid: String, kind: String, limit: Int = 20): PublicationLocalView {
        require(limit > 0)
        val pending = allQueued(v,uid,kind) + listOfNotNull(queued(v, uid, kind, false))
        val local = pending.map {
            val fields = (it.payload["fields"] as? Map<*, *>).orEmpty().entries.associate { entry -> entry.key.toString() to entry.value }
            PublicRecord("local-${it.id}", fields + mapOf("kind" to kind, "status" to if (it.attention) "NeedsAttention" else "QueuedOffline"))
        }
        val rows = if (local.size > limit) emptyList() else v.historyPage(uid,kind,limit-local.size+1).map(::decodeRecord)
        val combined = local + rows
        return PublicationLocalView(combined.take(limit), pending.isNotEmpty(), v.hasHistory(uid, kind),combined.size > limit)
    }
    fun observe(context: Context, uid: String, kind: String, limit: Int = 20) = PublicationLocalDatabase.getInstance(context).publications()
        .observeSlots(PublicationDraftVault.accountKey(uid), kind, "history:$kind").map { view(context, uid, kind, limit) }.distinctUntilChanged()
}
