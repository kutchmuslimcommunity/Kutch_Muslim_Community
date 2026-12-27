package com.kutchmuslim.enterprise.features.religious

import android.content.Context
import android.net.ConnectivityManager
import com.kutchmuslim.enterprise.features.shared.PublicRecord
import com.kutchmuslim.enterprise.features.shared.OfflinePerf
import kotlinx.coroutines.CancellationException

internal data class InstitutionSnapshot(
    val rows: List<PublicRecord> = emptyList(), val loading: Boolean = true,
    val complete: Boolean = false, val cached: Boolean = false, val error: String? = null
)

/** Cache-first, then cursor traversal. Only replace a complete cached snapshot on complete success. */
internal class InstitutionDirectoryRepository(private val context: Context, private val uid: String) {
    private val cache = InstitutionDirectoryCache(context, uid)
    private fun current() = InstitutionSubmissionRepository.isCurrentMember(uid)
    private fun connected() = runCatching {
        (context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager).activeNetwork != null
    }.getOrDefault(true)

    suspend fun sync(category: String, force: Boolean, cachedReadOnly: Boolean = false, emit: (InstitutionSnapshot) -> Unit) {
        if (!current()) return
        if (cachedReadOnly) {
            val rows = cache.rows(category)
            if (current()) emit(InstitutionSnapshot(rows.orEmpty(), loading = false, complete = rows != null,
                cached = rows != null, error = if (rows == null) "INSTITUTION_OFFLINE_NO_CACHE" else null))
            return
        }
        val requestedAt = android.os.SystemClock.elapsedRealtime()
        val args = mapOf<String, Any>("category" to category)
        fun deliver(snapshot: InstitutionSnapshot, source: String, online: Boolean) {
            val started = android.os.SystemClock.elapsedRealtime()
            emit(snapshot)
            OfflinePerf.delivery("institutions", args, source, online, snapshot.rows.size,
                started - requestedAt, android.os.SystemClock.elapsedRealtime() - started)
        }
        if (!force && connected()) InstitutionDirectoryMemory.rows(uid, category)?.let {
            deliver(InstitutionSnapshot(it, loading = false, complete = true), "live_memory", true); return
        }
        val prior = cache.rows(category)
        if (!current()) return
        if (prior != null) {
            val online = connected()
            OfflinePerf.emit("institutions", args, online, prior.size)
            deliver(InstitutionSnapshot(prior, loading = true, complete = true, cached = true), "sanitized_cache", online)
        }
        if (!connected()) {
            emit(InstitutionSnapshot(prior.orEmpty(), loading = false, complete = prior != null, cached = prior != null,
                error = if (prior == null) "INSTITUTION_OFFLINE_NO_CACHE" else null))
            return
        }
        var partial = emptyList<PublicRecord>()
        try {
            val complete = collectInstitutionPages(
                fetch = { cursor -> InstitutionDirectoryFirebase.page(uid, category, cursor, force) },
                onProgress = { rows ->
                    partial = rows
                    if (prior == null && current()) emit(InstitutionSnapshot(rows, loading = true))
                }
            )
            if (!current()) return
            com.kutchmuslim.enterprise.features.shared.OfflinePerf.diagnostic(
                "institutions", mapOf("category" to category), "network", "success", complete.size)
            val persisted = cache.saveRows(category, complete)
            if (!current()) return
            if (persisted) InstitutionDirectoryMemory.putRows(uid, category, complete)
            else InstitutionDirectoryMemory.invalidate(uid)
            emit(InstitutionSnapshot(complete, loading = false, complete = true,
                error = if (persisted) null else "INSTITUTION_CACHE_WRITE"))
        } catch (e: CancellationException) { throw e }
        catch (e: Exception) {
            if (!current()) return
            com.kutchmuslim.enterprise.features.shared.OfflinePerf.diagnostic(
                "institutions", mapOf("category" to category), "network",
                com.kutchmuslim.enterprise.features.shared.OfflinePerf.failureType(e))
            if (InstitutionDirectoryFirebase.denied(e)) {
                InstitutionDirectoryMemory.invalidate(uid)
                emit(InstitutionSnapshot(loading = false, error = "INSTITUTION_ACCESS_DENIED"))
                cache.clear(category)
            } else {
                emit(InstitutionSnapshot(prior ?: partial, loading = false,
                    complete = prior != null, cached = prior != null, error = "INSTITUTION_DIRECTORY_READ"))
            }
        }
    }
    suspend fun totals(force: Boolean, cachedReadOnly: Boolean = false, emit: (List<Long>?, Boolean, Boolean) -> Unit) {
        if (!current()) return
        if (cachedReadOnly) {
            val counts = cache.totals()
            if (current()) emit(counts, counts == null, counts != null)
            return
        }
        if (!force && connected()) InstitutionDirectoryMemory.totals(uid)?.let { emit(it, false, false); return }
        val previous = cache.totals()
        if (!current()) return
        if (previous != null) emit(previous, false, true)
        if (!connected()) { emit(previous, previous == null, previous != null); return }
        try {
            val counts = InstitutionStatisticsRepository.fetch(uid, force)
            if (!current()) return
            val persisted = cache.saveTotals(counts)
            if (!current()) return
            if (persisted) InstitutionDirectoryMemory.putTotals(uid, counts)
            else InstitutionDirectoryMemory.invalidate(uid)
            emit(counts, !persisted, false)
        } catch (e: CancellationException) { throw e }
        catch (e: Exception) {
            if (!current()) return
            if (InstitutionDirectoryFirebase.denied(e)) { InstitutionDirectoryMemory.invalidate(uid); emit(null, true, false); cache.clear("totals") }
            else emit(previous, true, previous != null)
        }
    }
}
