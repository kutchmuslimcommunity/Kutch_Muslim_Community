package com.kutchmuslim.enterprise.features.jobs

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.kutchmuslim.enterprise.features.shared.DirectoryPhotoWork
import com.kutchmuslim.enterprise.features.shared.OptionalCachePressure
import com.kutchmuslim.enterprise.features.shared.MemoryPressurePolicy
import android.os.SystemClock
import android.util.LruCache
import android.util.Base64
import android.util.Log
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlin.coroutines.resume
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL

/** Only signed, short-lived server-authorized photo links; in-memory thumbnails only. */
private val inlinePhotoSlots = Semaphore(2)

internal open class AuthorizedDirectoryPhotoMemory(private val pressureName: String) {
    protected open val feature: String get() = "legacy"
    private companion object {
        const val MAX_BYTES = 6 * 1024 * 1024
        const val MAX_BITMAP_PX = 320
        const val FRESH_MS = 115_000L
    }
    private data class Entry(val bitmap: Bitmap, val updated: Long)
    private val thumbnails = object : LruCache<String, Entry>(8 * 1024) {
        override fun sizeOf(key: String, value: Entry) =
            (value.bitmap.byteCount / 1024).coerceAtLeast(1)
    }
    init {
        if (DirectoryPhotoWork.lowMemoryDevice()) thumbnails.resize(4 * 1024)
        OptionalCachePressure.register(pressureName, MemoryPressurePolicy.CacheKind.BITMAP_KIB) { action ->
            synchronized(this) {
                val before = thumbnails.size()
                thumbnails.trimToSize(MemoryPressurePolicy.target(before, action))
                before to thumbnails.size()
            }
        }
    }
    private var viewerUid: String? = null
    private var epoch = 0L

    init {
        FirebaseAuth.getInstance().addAuthStateListener { auth ->
            synchronized(this) {
                if (viewerUid != null && viewerUid != auth.currentUser?.uid) clear()
            }
        }
    }

    private fun validUrl(url: String): Boolean = runCatching {
        val parsed = URL(url)
        parsed.protocol == "https" && parsed.host == "storage.googleapis.com"
    }.getOrDefault(false)

    @Synchronized fun clear() {
        thumbnails.evictAll()
        viewerUid = null
        epoch++
    }

    @Synchronized fun ticket(viewer: String): Long {
        if (viewerUid != viewer) {
            clear()
            viewerUid = viewer
        }
        return epoch
    }

    // Exact authorization reference: a new signed URL must not inherit an older
    // authorization, and inline entries are invalidated on every explicit refresh.
    protected open fun cacheKey(candidateUid: String, reference: String) = "$candidateUid:$reference"
    protected open fun freshness(reference: String): Long = FRESH_MS

    @Synchronized protected fun invalidateKeepingContent(viewer: String) {
        if (viewerUid != viewer || FirebaseAuth.getInstance().currentUser?.uid != viewer) {
            clear()
            return
        }
        epoch++
        thumbnails.snapshot().keys.filterNot { it.contains(":version:") }.forEach { thumbnails.remove(it) }
    }

    @Synchronized fun isCurrent(viewer: String, token: Long): Boolean =
        viewer.isNotBlank() && viewerUid == viewer && token == epoch &&
            FirebaseAuth.getInstance().currentUser?.uid == viewer

    // Compatibility for older Matrimonial source; never bypass viewer checks.
    suspend fun obtain(candidateUid: String, signedUrl: String): Bitmap? {
        val viewer = FirebaseAuth.getInstance().currentUser?.uid.orEmpty()
        if (viewer.isBlank()) return null
        return obtain(viewer, candidateUid, signedUrl, ticket(viewer))
    }

    @Synchronized fun cached(viewer: String, candidateUid: String, reference: String, token: Long): Bitmap? {
        if (viewer.isBlank() || viewerUid != viewer || token != epoch || reference.isBlank() ||
            FirebaseAuth.getInstance().currentUser?.uid != viewer) return null
        val started = SystemClock.elapsedRealtimeNanos()
        val key = cacheKey(candidateUid, reference)
        val entry = thumbnails.get(key) ?: return null
        if (SystemClock.elapsedRealtime() - entry.updated !in 0..freshness(reference)) {
            thumbnails.remove(key)
            return null
        }
        DirectoryPhotoWork.lookupHit(feature, started)
        return entry.bitmap
    }

    @Synchronized fun store(viewer: String, candidateUid: String, reference: String, token: Long, bitmap: Bitmap): Boolean {
        if (viewer.isBlank() || viewerUid != viewer || token != epoch || reference.isBlank() ||
            FirebaseAuth.getInstance().currentUser?.uid != viewer) return false
        thumbnails.put(cacheKey(candidateUid, reference), Entry(bitmap, SystemClock.elapsedRealtime()))
        return true
    }

    suspend fun decodeInline(encoded: String): Bitmap? = DirectoryPhotoWork.decode {
        val started = SystemClock.elapsedRealtime()
        runCatching {
            val bytes = Base64.decode(encoded, Base64.DEFAULT)
            if (bytes.size !in 4..MAX_BYTES) return@runCatching null
            decode(bytes)?.also { DirectoryPhotoWork.event(feature, "inline_decode", started) }
        }.getOrNull()
    }

    private fun decode(bytes: ByteArray): Bitmap? {
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
        if (options.outWidth <= 0 || options.outHeight <= 0) return null
        var sample = 1
        while (options.outWidth / sample > MAX_BITMAP_PX || options.outHeight / sample > MAX_BITMAP_PX) sample *= 2
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.RGB_565
        })
    }

    suspend fun obtain(viewer: String, candidateUid: String, signedUrl: String, token: Long): Bitmap? = DirectoryPhotoWork.transport {
        if (!isCurrent(viewer, token) || !validUrl(signedUrl)) return@transport null
        cached(viewer, candidateUid, signedUrl, token)?.let { DirectoryPhotoWork.event(feature, "memory_hit"); return@transport it }

        if (feature == "jobs" && !JobsPhotoConnectivity.hasNetwork()) {
            DirectoryPhotoWork.event("jobs", "bitmap_transport_skipped_offline")
            return@transport null
        }
        val started = SystemClock.elapsedRealtime()
        DirectoryPhotoWork.event(feature, "signed_attempt")
        val result = runCatching {
            val connection = URL(signedUrl).openConnection() as HttpURLConnection
            connection.connectTimeout = 4_000
            connection.readTimeout = 5_000
            connection.instanceFollowRedirects = false
            try {
                if (connection.responseCode != HttpURLConnection.HTTP_OK) {
                    Log.w("KMCJobPhoto", "Signed photo download HTTP ${connection.responseCode}")
                    return@runCatching null
                }
                if (connection.contentLengthLong > MAX_BYTES) return@runCatching null
                val bytes = connection.inputStream.use { stream ->
                    val out = ByteArrayOutputStream()
                    val buffer = ByteArray(16 * 1024)
                    var size = 0
                    while (true) {
                        val read = stream.read(buffer)
                        if (read < 0) break
                        size += read
                        if (size > MAX_BYTES) return@runCatching null
                        out.write(buffer, 0, read)
                    }
                    out.toByteArray()
                }
                DirectoryPhotoWork.decode { decode(bytes) }
            } finally {
                connection.disconnect()
            }
        }.getOrElse { if (it is CancellationException) throw it; null }
        if (result != null && store(viewer, candidateUid, signedUrl, token, result)) {
            DirectoryPhotoWork.event(feature, "signed_success", started)
            result
        } else null
    }
}

// Separate feature caches: visiting/refreshing Jobs must not invalidate a
// Matrimonial photo that is being decoded, and vice versa. The existing
// CandidatePhotoMemory API is retained for older Matrimonial clients.
internal object CandidatePhotoMemory : AuthorizedDirectoryPhotoMemory("legacy_bitmaps")
internal object JobsPhotoMemory : AuthorizedDirectoryPhotoMemory("jobs_bitmaps") {
    override val feature: String get() = "jobs"
    override fun cacheKey(candidateUid: String, reference: String): String {
        val version = JobPhotoReference.parse(reference).version
        return if (version != null) "$candidateUid:version:$version" else super.cacheKey(candidateUid, reference)
    }
    override fun freshness(reference: String): Long =
        if (JobPhotoReference.parse(reference).version != null) 7L * 24 * 60 * 60 * 1000 else super.freshness(reference)
    fun resetAuthorization(viewer: String) = invalidateKeepingContent(viewer)
    private val diskScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var diskViewer = FirebaseAuth.getInstance().currentUser?.uid
    init {
        FirebaseAuth.getInstance().addAuthStateListener { auth ->
            val next = auth.currentUser?.uid
            if (diskViewer != next) {
                diskViewer = next
                purgeDisk()
            }
        }
    }
    fun purgeDisk() { diskScope.launch { JobPhotoDisk.purge() } }
}

// Fixed number of locks; same image/card/profile requests share one download.
private val photoLocks = Array(32) { Mutex() }

private suspend fun loadAuthorizedJobBitmap(
    viewer: String, candidateUid: String, signedUrl: String, token: Long
): Bitmap? = photoLocks[(candidateUid.hashCode() and Int.MAX_VALUE) % photoLocks.size].withLock {
    val reference = JobPhotoReference.parse(signedUrl)
    if (!JobsPhotoMemory.isCurrent(viewer, token) || !reference.fresh()) return@withLock null
    JobsPhotoMemory.cached(viewer, candidateUid, signedUrl, token)?.let { DirectoryPhotoWork.event("jobs", "memory_hit"); return@withLock it }
    JobPhotoDisk.read(viewer, candidateUid, reference, token)?.let {
        if (JobsPhotoMemory.store(viewer, candidateUid, signedUrl, token, it)) return@withLock it
    }
    if (!JobsPhotoConnectivity.hasNetwork()) {
        DirectoryPhotoWork.event("jobs", "bitmap_transport_skipped_offline")
        return@withLock null
    }
    if (reference.transport != JobCandidatePhotoRepository.INLINE_FALLBACK) {
        JobsPhotoMemory.obtain(viewer, candidateUid, reference.transport, token)?.let { bitmap ->
            if (!reference.fresh() || !JobsPhotoMemory.store(viewer, candidateUid, signedUrl, token, bitmap)) return@withLock null
            JobPhotoDisk.write(viewer, candidateUid, reference, token, bitmap)
            return@withLock bitmap
        }
    }
    if (!JobsPhotoMemory.isCurrent(viewer, token) || !reference.fresh()) return@withLock null
    inlinePhotoSlots.withPermit {
        if (!JobsPhotoMemory.isCurrent(viewer, token) || !reference.fresh()) return@withPermit null
        JobsPhotoMemory.cached(viewer, candidateUid, signedUrl, token)?.let { return@withPermit it }
        if (!JobsPhotoConnectivity.hasNetwork()) {
            DirectoryPhotoWork.event("jobs", "inline_skipped_offline")
            return@withPermit null
        }
        DirectoryPhotoWork.event("jobs", "inline_attempt")
        val image = withTimeoutOrNull(34_000L) {
            suspendCancellableCoroutine<JobCandidatePhotoRepository.InlineImage?> { continuation ->
                JobCandidatePhotoRepository.loadImage(candidateUid) { response ->
                    if (continuation.isActive) continuation.resume(response)
                }
            }
        }
        // Never label newly changed image bytes with an older Storage generation.
        if (reference.version != null && image?.version != reference.version) return@withPermit null
        val decoded = image?.encoded?.let { JobsPhotoMemory.decodeInline(it) }
        if (decoded == null) {
            Log.w("KMCJobPhoto", if (image == null) "JOBS_PHOTO_INLINE_EMPTY_OR_TIMEOUT" else "JOBS_PHOTO_DECODE_FAILED")
            null
        } else if (reference.fresh() && JobsPhotoMemory.store(viewer, candidateUid, signedUrl, token, decoded)) {
            JobPhotoDisk.write(viewer, candidateUid, reference, token, decoded)
            decoded
        } else null
    }
}

// Warm only a few authorized images, never an entire directory. Card rendering
// uses the same lock and cache, so prefetch does not duplicate a visible request.
internal suspend fun prewarmJobPhoto(viewer: String, candidateUid: String, reference: String, token: Long) {
    if (reference.isNotBlank() && FirebaseAuth.getInstance().currentUser?.uid == viewer) {
        loadAuthorizedJobBitmap(viewer, candidateUid, reference, token)
    }
}

@Composable
internal fun CandidatePhotoImage(candidateUid: String, signedUrl: String, description: String): Boolean {
    if (com.kutchmuslim.enterprise.features.shared.OfflineDirectoryPortrait("jobs", candidateUid, 0, description)) return true
    val viewer = FirebaseAuth.getInstance().currentUser?.uid.orEmpty()
    val token = JobsPhotoMemory.ticket(viewer)
    val reference = JobPhotoReference.parse(signedUrl)
    val result by key(viewer, candidateUid, signedUrl, token) {
        produceState<Bitmap?>(initialValue = if (reference.fresh()) JobsPhotoMemory.cached(viewer, candidateUid, signedUrl, token) else null) {
            if (viewer.isBlank() || signedUrl.isBlank() || !reference.fresh()) return@produceState
            if (value == null) value = loadAuthorizedJobBitmap(viewer, candidateUid, signedUrl, token)
            else DirectoryPhotoWork.event("jobs", "memory_hit")
            reference.issued?.let { issued ->
                delay((issued + 110_000L - SystemClock.elapsedRealtime()).coerceAtLeast(0L))
                value = null
            }
        }
    }
    val bitmap = result ?: return false
    if (!JobsPhotoMemory.isCurrent(viewer, token) || !reference.fresh()) return false
    Image(
        bitmap = bitmap.asImageBitmap(),
        contentDescription = description,
        contentScale = ContentScale.Crop,
        modifier = Modifier.fillMaxSize().then(com.kutchmuslim.enterprise.features.shared.renderedPortraitTag("jobs"))
    )
    return true
}
