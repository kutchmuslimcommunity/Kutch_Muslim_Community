package com.kutchmuslim.enterprise.features.publish

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.room.Room
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.kutchmuslim.enterprise.core.database.PublicationLocalDatabase
import com.kutchmuslim.enterprise.features.shared.PublicRecord
import kotlinx.coroutines.CancellationException

/** Debug-only, synthetic transport. Never touches the live publication database or Firebase. */
internal object PublicationLifecycleFixture {
    const val owner = "publish-lifecycle-fixture-owner"
    const val other = "publish-lifecycle-fixture-other"
    const val meta = "audit-meta"
    val photo = byteArrayOf(0xff.toByte(), 0xd8.toByte(), 12, 34, 0xff.toByte(), 0xd9.toByte())
    fun checked(run: String): String = java.util.UUID.fromString(run).toString().also { check(it == run) }
    fun name(run: String) = "publish-lifecycle-${checked(run)}.db"
    fun namespace(run: String) = "kmc.publish.lifecycle.${checked(run)}."
    fun work(run: String) = "kmc.publish.lifecycle.${checked(run)}"
    fun db(context: Context, run: String) = Room.databaseBuilder(context, PublicationLocalDatabase::class.java, name(run)).build()
    fun vault(db: PublicationLocalDatabase, run: String) = PublicationDraftVault(db.publications(), namespace(run))
    fun connected(context: Context): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        return cm.getNetworkCapabilities(cm.activeNetwork)?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
    }
    fun validated(context: Context): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        return cm.getNetworkCapabilities(cm.activeNetwork)?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true
    }
}

class PublicationLifecycleFixtureWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val run = inputData.getString("run") ?: return Result.failure()
        if (!PublicationLifecycleFixture.validated(applicationContext)) return Result.retry()
        val f = PublicationLifecycleFixture
        return try {
            f.checked(run)
            val db = f.db(applicationContext, run)
            try {
                val vault = f.vault(db, run)
                for (kind in PublicationOfflineStore.kinds) {
                    val id = String(requireNotNull(vault.read(f.owner,f.meta,"id:$kind")),Charsets.UTF_8)
                    val second = String(requireNotNull(vault.read(f.owner,f.meta,"second:$kind")),Charsets.UTF_8)
                    val ids = listOf(id,second)
                    val pending = PublicationOfflineStore.allQueued(vault,f.owner,kind,true).associateBy { it.id }
                    for ((index,token) in ids.withIndex()) {
                        val record = PublicRecord("fixture-server-$token",mapOf("kind" to kind,"title" to "Synthetic $kind",
                            "status" to if (kind == "job") "Approved" else "Pending","revision" to 1,"imageAttached" to (kind != "job")))
                        val queued = pending[token]
                        if (queued != null) {
                            if (kind != "job") check(queued.photo?.contentEquals(f.photo) == true)
                            check(PublicationOfflineStore.applyBatch(vault,f.owner,kind,
                                PublicationHistoryBatch(false,(index+1).toLong(),mapOf(record.id to record),false),queued,record.id))
                            if (kind != "job") check(PublicationPhotoCache.save(vault,f.owner,record,f.photo))
                        } else check(vault.historyRecord(f.owner,kind,record.id) != null)
                    }
                    check(PublicationOfflineStore.applyBatch(vault,f.owner,kind,PublicationHistoryBatch(false,3,mapOf("cached-$kind" to null),false),null,null))
                    check(PublicationOfflineStore.view(vault,f.owner,kind).records.map { it.id }.toSet() == ids.map { "fixture-server-$it" }.toSet())
                }
                vault.put(f.owner, f.meta, "delivered", byteArrayOf(1))
                Result.success()
            } finally { db.close() }
        } catch (e: CancellationException) { throw e }
        catch (_: Exception) { Result.failure() }
    }
}
