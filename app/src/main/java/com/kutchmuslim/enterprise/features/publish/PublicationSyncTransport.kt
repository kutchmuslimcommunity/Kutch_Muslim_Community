package com.kutchmuslim.enterprise.features.publish

import com.google.firebase.functions.FirebaseFunctions
import com.google.firebase.functions.FirebaseFunctionsException
import com.google.firebase.storage.FirebaseStorage
import com.google.firebase.storage.StorageMetadata
import com.kutchmuslim.enterprise.features.shared.PublicRecord
import kotlinx.coroutines.tasks.await

internal class PublicationAttachmentAttentionException : IllegalStateException("Photo attachment requires attention")
internal class PublicationHistoryLimitException : IllegalStateException("History exceeds reconciliation budget")

internal data class PublicationHistoryBatch(val replacement: Boolean,val cursor: Long?,
    val changes: Map<String,PublicRecord?>,val more: Boolean)

internal object PublicationSyncTransport {
    private val functions get() = FirebaseFunctions.getInstance("asia-south1")
    private fun checkOwner(uid: String) { check(PublicationRepository.isOwner(uid)) { "Account changed" } }
    private suspend fun call(uid: String, name: String, payload: Map<String, Any>, allowed: () -> Boolean): Map<*, *> {
        check(allowed()); checkOwner(uid)
        val response = functions.getHttpsCallable(name).call(payload + ("expectedOwnerUid" to uid)).await()
        check(allowed()); checkOwner(uid)
        return response.data as? Map<*, *> ?: error("Invalid publication response")
    }
    suspend fun submit(uid: String, queued: PublicationQueued, allowed: () -> Boolean): String {
        val answer = call(uid, "submitCommunityPublicationV2", queued.payload + ("requestId" to queued.id), allowed)
        val id = answer["id"] as? String ?: error("Missing submission ID")
        check(id.isNotBlank() && answer["status"] in setOf("Pending", "Approved", "Rejected"))
        if (queued.photo != null && answer["attachmentConfirmed"] != true) {
            // Never rewrite an already reviewed attachment on a retry.
            if (answer["status"] != "Pending") throw PublicationAttachmentAttentionException()
            val path = answer["photoPath"] as? String ?: error("Missing photo path")
            check(path == "community_publication_photos/$uid/draft_$id.jpg")
            check(allowed()); checkOwner(uid)
            FirebaseStorage.getInstance().reference.child(path).putBytes(queued.photo,
                StorageMetadata.Builder().setContentType("image/jpeg").build()).await()
            call(uid, "attachCommunityPublicationPhotoV2", mapOf("id" to id, "attachmentRequestId" to queued.id), allowed)
        }
        return id
    }
    /** Current server API has document-ID cursors, not revision deltas. Replace only a complete bounded scan. */
    suspend fun history(uid: String, kind: String, allowed: () -> Boolean): List<PublicRecord> {
        val rows = linkedMapOf<String, PublicRecord>()
        var cursor: String? = null
        repeat(20) {
            val args = mutableMapOf<String, Any>("kind" to kind, "limit" to 25)
            cursor?.let { args["cursor"] = it }
            val page = call(uid, "listMyCommunitySubmissionsV2", args, allowed)
            val records = page["records"] as? List<*> ?: error("Invalid history page")
            for (entry in records) {
                val raw = entry as? Map<*, *> ?: error("Invalid history record")
                val fields = raw.entries.associate { (key, value) -> (key as String) to value }
                val id = fields["id"] as? String ?: error("Invalid record ID")
                check(fields["kind"] == kind && id.isNotBlank() && id !in rows)
                rows[id] = PublicRecord(id, fields)
            }
            val next = page["cursor"] as? String
            if (next.isNullOrBlank()) return rows.values.toList()
            check(next != cursor); cursor = next
        }
        throw PublicationHistoryLimitException()
    }
    private fun record(raw: Map<*,*>, kind: String): PublicRecord {
        val fields = raw.entries.associate { (k,v) -> (k as String) to v }
        val id = fields["id"] as? String ?: error("Invalid record ID")
        check(fields["kind"] == kind && id.matches(Regex("[A-Za-z0-9_-]{1,128}")))
        return PublicRecord(id,fields)
    }
    private fun cursor(value: Any?): Long {
        val n = value as? Number ?: error("Invalid sync cursor")
        return n.toLong().also { check(it in 0..999999999999999L && n.toDouble() == it.toDouble()) }
    }
    suspend fun historyBatch(uid: String, kind: String, prior: Long?, allowed: ()->Boolean): PublicationHistoryBatch {
        val mode = try { call(uid,"listMyCommunitySubmissionsV2",mapOf("kind" to kind,"syncMode" to "head"),allowed) }
            catch(e: FirebaseFunctionsException) {
                // Pre-journal callable rejects the new argument; authorization failures never fall back.
                if (e.code == FirebaseFunctionsException.Code.INVALID_ARGUMENT && e.message == "Invalid submission listing.") mapOf("available" to false) else throw e
            }
        if (mode["available"] != true) return PublicationHistoryBatch(true,null,history(uid,kind,allowed).associateBy { it.id },false)
        val head = cursor(mode["head"])
        val bootstrap = prior == null || prior > head
        var at = if (bootstrap) head else requireNotNull(prior)
        val changes = linkedMapOf<String,PublicRecord?>()
        if (bootstrap) history(uid,kind,allowed).forEach { changes[it.id] = it }
        // At most 4 pages per worker invocation; continuation uses durable cursor and retry.
        repeat(4) {
            val response = call(uid,"listMyCommunitySubmissionsV2",mapOf("kind" to kind,"syncMode" to "delta","after" to at,"limit" to 25),allowed)
            check(response["available"] == true)
            val list = response["changes"] as? List<*> ?: error("Invalid journal page")
            check(list.size <= 25)
            for (item in list) {
                val event = item as? Map<*,*> ?: error("Invalid journal event")
                check(cursor(event["sequence"]) == at+1); at++
                val id = event["id"] as? String ?: error("Invalid event identity")
                check(id.matches(Regex("[A-Za-z0-9_-]{1,128}")))
                val raw = event["record"]
                changes[id] = if (raw == null) null else record(raw as? Map<*,*> ?: error("Invalid event record"),kind).also { check(it.id == id) }
            }
            check(cursor(response["cursor"]) == at)
            val more = response["more"] as? Boolean ?: error("Invalid continuation")
            if (!more) return PublicationHistoryBatch(bootstrap,at,changes,false)
            check(list.isNotEmpty())
        }
        return PublicationHistoryBatch(bootstrap,at,changes,true)
    }
    suspend fun authorizePhotos(uid: String,kind: String,allowed:()->Boolean) {
        call(uid,"listMyCommunitySubmissionsV2",mapOf("kind" to kind,"limit" to 1),allowed)
    }
    suspend fun downloadPhoto(uid: String,id: String, allowed: ()->Boolean): ByteArray {
        check(id.matches(Regex("[A-Za-z0-9_-]{1,128}"))); check(allowed()); checkOwner(uid)
        val bytes = FirebaseStorage.getInstance().reference.child("community_publication_photos/$uid/draft_$id.jpg")
            .getBytes(PublicationDraftVault.MAX_PHOTO.toLong()).await()
        check(allowed()); checkOwner(uid); check(PublicationDraftVault.isJpeg(bytes)); return bytes
    }
    fun requiresAttention(e: Exception): Boolean = e is PublicationAttachmentAttentionException || e is PublicationHistoryLimitException || e is FirebaseFunctionsException && e.code in setOf(
        FirebaseFunctionsException.Code.INVALID_ARGUMENT, FirebaseFunctionsException.Code.FAILED_PRECONDITION,
        FirebaseFunctionsException.Code.PERMISSION_DENIED, FirebaseFunctionsException.Code.UNAUTHENTICATED,
        FirebaseFunctionsException.Code.ALREADY_EXISTS, FirebaseFunctionsException.Code.NOT_FOUND)
}
