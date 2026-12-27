package com.kutchmuslim.enterprise.features.shared

import android.app.ActivityManager
import android.content.Context
import android.graphics.Bitmap
import com.google.firebase.FirebaseApp
import android.graphics.BitmapFactory
import android.os.SystemClock
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.File
import java.security.MessageDigest

/** Shared resource limits, NOT a shared authorization or cache namespace. */
internal object DirectoryPhotoWork {
    private val downloadSlots = Semaphore(2)
    private val decodeSlots = Semaphore(2)
    private const val HEX = "0123456789abcdef"

    // Reduce only decoded RAM cache capacity on constrained devices. No change to
    // thumbnail dimensions, disk retention, authorization leases, or concurrency.
    fun lowMemoryDevice(): Boolean = runCatching {
        val manager = FirebaseApp.getInstance().applicationContext
            .getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        manager.isLowRamDevice || manager.memoryClass <= 128
    }.getOrDefault(false)

    fun lookupHit(feature: String, startedNanos: Long) {
        val elapsed = ((SystemClock.elapsedRealtimeNanos() - startedNanos) / 1_000L).coerceAtLeast(0L)
        Log.i("KMCPhotoPerf", "feature=$feature metric=memory_lookup_us value=$elapsed")
    }

    // Only fixed status names and aggregate counts; no response contents or member identifiers.
    fun authorizationSummary(feature: String, diagnostics: Map<*, *>?, requested: Int,
                             returned: Int, accepted: Int, started: Long) {
        fun count(key: String): Int = (diagnostics?.get(key) as? Number)?.toInt()?.takeIf { it in 0..1000 } ?: -1
        val elapsed = (SystemClock.elapsedRealtime() - started).coerceAtLeast(0L)
        val serverReturned = count("returned")
        val missing = count("missing")
        val notShared = count("notShared")
        val failed = count("failed")
        Log.i("KMCPhotoPerf", "feature=$feature auth_summary requested=$requested returned=$returned accepted=$accepted server_returned=$serverReturned missing=$missing not_shared=$notShared failed=$failed elapsed_ms=$elapsed")
    }

    suspend fun <T> transport(block: suspend () -> T): T = withContext(Dispatchers.IO) {
        downloadSlots.withPermit { block() }
    }

    suspend fun <T> decode(block: () -> T): T = withContext(Dispatchers.IO) {
        decodeSlots.withPermit { block() }
    }

    // Same SHA-256 filenames as previous versions; avoids Formatter allocation per byte.
    fun hash(value: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(value.toByteArray(Charsets.UTF_8))
        return buildString(digest.size * 2) {
            for (byte in digest) {
                val n = byte.toInt() and 255
                append(HEX[n ushr 4]); append(HEX[n and 15])
            }
        }
    }

    // Disk files should already be thumbnails. Reject unexpected dimensions before allocation.
    fun readThumbnail(file: File): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        if (bounds.outWidth !in 1..320 || bounds.outHeight !in 1..320) return null
        return BitmapFactory.decodeFile(file.absolutePath)
    }

    fun event(feature: String, stage: String, started: Long? = null) {
        val elapsed = started?.let { (SystemClock.elapsedRealtime() - it).coerceAtLeast(0) } ?: 0L
        // Aggregate technical events only: never emit IDs, paths, URLs, or image bytes.
        Log.i("KMCPhotoPerf", "feature=$feature stage=$stage elapsed_ms=$elapsed")
    }
}
