package com.kutchmuslim.enterprise.features.publish

import android.content.Context
import androidx.work.*
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.functions.FirebaseFunctionsException
import com.google.firebase.storage.StorageException
import com.kutchmuslim.enterprise.features.shared.PublicRecord
import kotlinx.coroutines.CancellationException
import java.util.concurrent.TimeUnit

/** Owner-only, revision-keyed encrypted JPEG cache. No elapsed-time expiry. */
internal object PublicationPhotoCache {
    internal fun revision(record: PublicRecord): Long? = (record.fields["revision"] as? Number)?.toLong()?.takeIf { it > 0 }
    internal fun eligible(record: PublicRecord) = record.fields["imageAttached"] == true && revision(record) != null &&
        record.id.matches(Regex("[A-Za-z0-9_-]{1,128}")) && record.text("kind") in listOf("death","event")
    private fun versionMatches(current: PublicRecord?, record: PublicRecord) = current != null && eligible(current) &&
        current.id == record.id && current.text("kind") == record.text("kind") && revision(current) == revision(record)
    internal suspend fun cached(v: PublicationDraftVault,uid: String,record: PublicRecord): ByteArray? {
        if (!eligible(record)) return null
        val kind = record.text("kind")
        val current = v.historyRecord(uid,kind,record.id)?.let(PublicationOfflineStore::decodeRecord)
        if (!versionMatches(current,record)) return null
        return v.publishedPhoto(uid,kind,record.id,requireNotNull(revision(record)))
    }
    suspend fun read(context: Context,uid: String,record: PublicRecord): ByteArray? {
        val lease = PublicationSyncWork.session()
        if (!PublicationSyncWork.valid(uid,lease)) return null
        val bytes = PublicationDraftStore.access(context,uid) { v -> cached(v,uid,record) }
        return bytes.takeIf { PublicationSyncWork.valid(uid,lease) }
    }
    internal suspend fun save(v: PublicationDraftVault,uid: String,record: PublicRecord,photo: ByteArray): Boolean {
        if (!eligible(record)) return false
        val kind = record.text("kind")
        val current = v.historyRecord(uid,kind,record.id)?.let(PublicationOfflineStore::decodeRecord)
        if (!versionMatches(current,record)) return false
        v.putPublishedPhoto(uid,kind,record.id,requireNotNull(revision(record)),photo)
        return true
    }
    internal suspend fun prune(v: PublicationDraftVault,uid: String,kind: String) {
        val eligible = v.history(uid,kind).map(PublicationOfflineStore::decodeRecord).filter(::eligible)
        v.prunePublishedPhotos(uid,kind,eligible.map { it.id to requireNotNull(revision(it)) }.toSet())
    }
    fun request(context: Context,uid: String,kind: String) {
        if (kind == "job" || !PublicationRepository.isOwner(uid)) return
        val account = PublicationDraftVault.accountKey(uid)
        val work = OneTimeWorkRequestBuilder<PublicationPhotoWorker>()
            .setInputData(workDataOf("account" to account,"kind" to kind))
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL,30,TimeUnit.SECONDS).build()
        WorkManager.getInstance(context).enqueueUniqueWork("kmc.publish.photos.$account.$kind",ExistingWorkPolicy.KEEP,work)
    }
}

class PublicationPhotoWorker(context: Context,params: WorkerParameters) : CoroutineWorker(context,params) {
    override suspend fun doWork(): Result {
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return Result.success()
        val kind = inputData.getString("kind") ?: return Result.failure()
        if (kind !in listOf("death","event") || PublicationDraftVault.accountKey(uid) != inputData.getString("account")) return Result.success()
        val lease = PublicationSyncWork.session()
        fun allowed() = PublicationSyncWork.valid(uid,lease)
        return try {
            // Verify server-side active member status before any new photo download.
            PublicationSyncTransport.authorizePhotos(uid,kind,::allowed)
            val candidates = PublicationDraftStore.access(applicationContext,uid) { v ->
                check(allowed()); PublicationPhotoCache.prune(v,uid,kind)
                v.history(uid,kind).map(PublicationOfflineStore::decodeRecord).filter { record ->
                    PublicationPhotoCache.eligible(record) && !v.hasPublishedPhoto(uid,kind,record.id,requireNotNull(PublicationPhotoCache.revision(record))) &&
                        !v.photoUnavailable(uid,kind,record.id,requireNotNull(PublicationPhotoCache.revision(record)))
                }
            }
            // Bounded download work per run. Permanent errors are isolated by record revision.
            for (record in candidates.take(6)) {
                if (!allowed()) return Result.success()
                try {
                    val bytes = PublicationSyncTransport.downloadPhoto(uid,record.id,::allowed)
                    PublicationDraftStore.access(applicationContext,uid) { v -> check(allowed()); PublicationPhotoCache.save(v,uid,record,bytes) }
                } catch (e: StorageException) {
                    if (e.errorCode !in setOf(StorageException.ERROR_OBJECT_NOT_FOUND,StorageException.ERROR_NOT_AUTHORIZED)) throw e
                    PublicationDraftStore.access(applicationContext,uid) { v ->
                        check(allowed()); v.markPhotoUnavailable(uid,kind,record.id,requireNotNull(PublicationPhotoCache.revision(record)))
                    }
                }
            }
            if (candidates.size > 6) Result.retry() else Result.success()
        } catch(e: CancellationException) { throw e }
        catch(e: Exception) {
            if (!allowed()) return Result.success()
            if (e is FirebaseFunctionsException && e.code == FirebaseFunctionsException.Code.PERMISSION_DENIED && e.message == "Active member required.") {
                PublicationSyncWork.revoke(applicationContext,uid,lease)
                Result.failure()
            } else if (PublicationSyncTransport.requiresAttention(e)) Result.failure() else Result.retry()
        }
    }
}
