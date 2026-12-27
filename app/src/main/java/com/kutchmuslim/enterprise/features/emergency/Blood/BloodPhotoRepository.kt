package com.kutchmuslim.enterprise.features.emergency.blood

import com.kutchmuslim.enterprise.features.shared.DirectoryPhotoWork
import android.graphics.Bitmap
import android.util.Log
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.functions.FirebaseFunctions
import com.google.firebase.functions.FirebaseFunctionsException
import com.kutchmuslim.enterprise.features.jobs.AuthorizedDirectoryPhotoMemory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import android.os.SystemClock
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull
import java.net.URL

internal object BloodPhotoRepository {
    data class Result(val urls: Map<String, List<String>>, val error: String? = null)
    private val id = Regex("^(census|legacy)_[a-f0-9]{24}$")
    private const val INLINE_PREFIX = "data:image/jpeg;base64,"
    private const val MAX_INLINE_BYTES = 256 * 1024
    private fun validInline(value: String) = value.startsWith(INLINE_PREFIX) &&
            value.length in (INLINE_PREFIX.length + 4)..(INLINE_PREFIX.length + ((MAX_INLINE_BYTES + 2) / 3) * 4)
    private fun valid(url: String) = validInline(url) || runCatching { URL(url).let { it.protocol == "https" && it.host == "storage.googleapis.com" } }.getOrDefault(false)
    fun isInline(value: String) = validInline(BloodPhotoReference.parse(value).transport)
    private val locks = Array(32) { Mutex() }
    private fun reference(value: String) = BloodPhotoReference.parse(value)
    fun cachedBitmap(viewer: String, uid: String, value: String): Bitmap? {
        val ref = reference(value)
        if (!ref.fresh()) return null
        return BloodPhotoMemory.cached(viewer, uid, value, BloodPhotoMemory.ticket(viewer))
    }
    suspend fun bitmap(uid: String, value: String): Bitmap? {
        val viewer = FirebaseAuth.getInstance().currentUser?.uid ?: return null
        val token = BloodPhotoMemory.ticket(viewer)
        val ref = reference(value)
        return locks[((uid + (ref.version ?: ref.transport)).hashCode() and Int.MAX_VALUE) % locks.size].withLock {
            if (!ref.fresh() || !BloodPhotoMemory.isCurrent(viewer, token)) return@withLock null
            BloodPhotoMemory.cached(viewer, uid, value, token)?.let { DirectoryPhotoWork.event("blood", "memory_hit"); return@withLock it }
            BloodPhotoDisk.read(viewer, uid, ref, token)?.let {
                if (BloodPhotoMemory.store(viewer, uid, value, token, it)) return@withLock it
            }
            val decoded = if (validInline(ref.transport)) {
                BloodPhotoMemory.decodeInline(ref.transport.removePrefix(INLINE_PREFIX))
            } else BloodPhotoMemory.obtain(viewer, uid, ref.transport, token)
            if (decoded == null || !ref.fresh() || !BloodPhotoMemory.store(viewer, uid, value, token, decoded)) return@withLock null
            BloodPhotoDisk.write(viewer, uid, ref, token, decoded)
            decoded.takeIf { ref.fresh() && BloodPhotoMemory.isCurrent(viewer, token) }
        }
    }
    private data class Entry(val urls: List<String>, val time: Long)
    // Both signed links and inline fallback bytes are bounded, account-scoped RAM only.
    private val memory = object : android.util.LruCache<String, Entry>(6 * 1024) {
        override fun sizeOf(key: String, value: Entry) =
            (value.urls.sumOf { it.length * 2 } / 1024).coerceAtLeast(1)
    }
    private var scopedViewer: String? = null
    private var epoch = 0L
    private val requestLock = Mutex()
    private val authListener = FirebaseAuth.AuthStateListener { auth -> scope(auth.currentUser?.uid) }
    init { FirebaseAuth.getInstance().addAuthStateListener(authListener) }
    private fun scope(viewer: String?) {
        if (scopedViewer != viewer) { memory.evictAll(); scopedViewer = viewer; epoch++ }
    }
    fun clear(revokeOffline: Boolean = true) {
        epoch++; memory.evictAll(); BloodPhotoMemory.clear()
        if (revokeOffline) com.kutchmuslim.enterprise.features.shared.OfflinePortraitGrants.clearFeature("blood")
    }
    fun cached(uids: List<String>): Map<String, List<String>> {
        val viewer = FirebaseAuth.getInstance().currentUser?.uid
        scope(viewer)
        if (viewer == null) return emptyMap()
        return uids.mapNotNull { uid -> memory.get(uid)?.takeIf {
            android.os.SystemClock.elapsedRealtime() - it.time in 0..(if (it.urls.isEmpty()) 10_000L else 90_000L)
        }?.let { entry ->
            val fresh = entry.urls.filter { url -> reference(url).fresh() }
            if (entry.urls.isNotEmpty() && fresh.isEmpty()) null else uid to fresh
        } }.toMap()
    }
    suspend fun load(uids: List<String>, force: Boolean = false, inline: Boolean = false): Result = requestLock.withLock {
        loadLocked(uids, force, inline)
    }
    suspend fun warmCovers(viewer: String, uids: List<String>) {
        if (FirebaseAuth.getInstance().currentUser?.uid != viewer) return
        val result = load(uids.take(15))
        for ((uid, urls) in result.urls) {
            if (FirebaseAuth.getInstance().currentUser?.uid != viewer) return
            urls.firstOrNull()?.let { bitmap(uid, it) }
        }
    }
    private suspend fun loadLocked(uids: List<String>, force: Boolean, inline: Boolean): Result {
        val viewer = FirebaseAuth.getInstance().currentUser?.uid ?: return Result(emptyMap(), "SIGN_IN")
        scope(viewer)
        val requestEpoch = epoch
        val ids = uids.filter(id::matches).distinct().take(15)
        val prior = if (force || inline) emptyMap() else cached(ids)
        val requested = ids.filterNot(prior::containsKey)
        if (requested.isEmpty()) return Result(prior)
        return try {
            val params = mutableMapOf<String, Any>("uids" to requested)
            if (inline && requested.size == 1) params["inline"] = true
            DirectoryPhotoWork.event("blood", if (inline) "inline_attempt" else "authorization_attempt")
            val issued = SystemClock.elapsedRealtime()
            val data = withTimeoutOrNull(35_000) { FirebaseFunctions.getInstance("asia-south1").getHttpsCallable("getBloodDirectoryPhotosV1").call(params).await().data as? Map<*, *> }
                ?: run { DirectoryPhotoWork.event("blood", "authorization_timeout_or_empty", issued); Log.w("KMCBloodPhoto", "BLOOD_PHOTO_TIMEOUT"); return Result(prior, "TIMEOUT") }
            if (FirebaseAuth.getInstance().currentUser?.uid != viewer || epoch != requestEpoch) return Result(emptyMap(), "SIGN_IN")
            val values = data["photos"] as? Map<*, *> ?: run {
                DirectoryPhotoWork.event("blood", "authorization_bad_response", issued)
                return Result(emptyMap(), "BAD_RESPONSE")
            }
            val versions = data["photoVersions"] as? Map<*, *>
            Log.i("KMCBloodPhoto", "BLOOD_PHOTO_RESPONSE requested=${requested.size} photoRows=${values.size} versionRows=${versions?.size ?: 0}")
            val issue = (data["issue"] as? String)?.takeIf { it == "BLOOD_PHOTO_TRANSPORT" }
            val diagnostics = data["diagnostics"] as? Map<*, *>
            if (diagnostics != null) Log.i("KMCBloodPhoto", "BLOOD_PHOTO_RESULT requested=${(diagnostics["requested"] as? Number)?.toInt()} returned=${(diagnostics["returned"] as? Number)?.toInt()} missing=${(diagnostics["missing"] as? Number)?.toInt()} notShared=${(diagnostics["notShared"] as? Number)?.toInt()} failed=${(diagnostics["failed"] as? Number)?.toInt()}")
            val fresh = requested.associateWith { uid ->
                val keys = versions?.get(uid) as? List<*>
                (values[uid] as? List<*>)?.mapIndexedNotNull { index, item ->
                    val transport = (item as? String)?.takeIf(::valid) ?: return@mapIndexedNotNull null
                    val version = (keys?.getOrNull(index) as? String)?.takeIf(BloodPhotoReference::validVersion) ?: run { Log.w("KMCBloodPhoto", "BLOOD_PHOTO_VERSION_MISSING"); return@mapIndexedNotNull null }
                    BloodPhotoReference.pack(transport, version, issued)
                }?.take(6).orEmpty()
            }
            DirectoryPhotoWork.authorizationSummary("blood", data["diagnostics"] as? Map<*, *>,
                requested.size, requested.count { (values[it] as? List<*>)?.isNotEmpty() == true },
                fresh.count { it.value.isNotEmpty() }, issued)
            if (!inline) fresh.forEach { (uid, urls) ->
                val keys = urls.map { BloodPhotoReference.parse(it).version }
                // Preserve the order; an unversioned image cannot unlock a disk file.
                com.kutchmuslim.enterprise.features.shared.OfflinePortraitGrants.reconcile(
                    "blood", viewer, uid, if (keys.all { it != null }) keys.filterNotNull() else emptyList(), issued)
            }
            fresh.forEach { (uid, urls) ->
                // Brief negative cache avoids repeated requests for an absent photo.
                // Single-image transport retries must not replace a cached gallery.
                if (!inline && (urls.isNotEmpty() || issue == null)) memory.put(uid, Entry(urls, android.os.SystemClock.elapsedRealtime()))
            }
            Result(prior + fresh, issue)
        } catch (e: CancellationException) { throw e }
        catch (e: Exception) {
            val code = (e as? FirebaseFunctionsException)?.code?.name ?: "READ_FAILED"
            DirectoryPhotoWork.event("blood", when (code) {
                "PERMISSION_DENIED" -> "authorization_denied"
                "UNAUTHENTICATED" -> "authorization_unauthenticated"
                "NOT_FOUND" -> "authorization_not_found"
                "UNAVAILABLE" -> "authorization_unavailable"
                else -> "authorization_error"
            })
            if (code in setOf("PERMISSION_DENIED", "UNAUTHENTICATED")) clear()
            Log.w("KMCBloodPhoto", "BLOOD_PHOTO_CALL_$code")
            Result(if (code in setOf("PERMISSION_DENIED", "UNAUTHENTICATED")) emptyMap() else prior, code)
        }
    }
}

/** Separate feature cache. A fresh server lease is required before cached content is used. */
internal object BloodPhotoMemory : AuthorizedDirectoryPhotoMemory("blood_bitmaps") {
    override val feature: String get() = "blood"
    override fun cacheKey(candidateUid: String, reference: String): String {
        val version = BloodPhotoReference.parse(reference).version
        return if (version != null) "$candidateUid:version:$version" else super.cacheKey(candidateUid, reference)
    }
    override fun freshness(reference: String): Long =
        if (BloodPhotoReference.parse(reference).version != null) 7L * 24 * 60 * 60 * 1000 else super.freshness(reference)
    private val diskScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var diskViewer = FirebaseAuth.getInstance().currentUser?.uid
    init {
        FirebaseAuth.getInstance().addAuthStateListener { auth ->
            val next = auth.currentUser?.uid
            if (diskViewer != next) {
                diskViewer = next
                diskScope.launch { BloodPhotoDisk.purge() }
            }
        }
    }
}

@Composable
internal fun BloodPhotoImage(uid: String, url: String, description: String, index: Int = 0): Boolean {
    if (com.kutchmuslim.enterprise.features.shared.OfflineDirectoryPortrait("blood", uid, index, description)) return true
    val viewer = FirebaseAuth.getInstance().currentUser?.uid ?: return false
    val ref = BloodPhotoReference.parse(url)
    var leaseActive by remember(viewer, url) { mutableStateOf(ref.fresh()) }
    LaunchedEffect(viewer, url) {
        delay(ref.remainingMs())
        leaseActive = false
    }
    if (!leaseActive || !ref.fresh()) return false
    return key(viewer, uid, ref.version ?: url) {
        val bitmap by produceState(BloodPhotoRepository.cachedBitmap(viewer, uid, url), url) {
            value = BloodPhotoRepository.cachedBitmap(viewer, uid, url)
            if (value != null) DirectoryPhotoWork.event("blood", "memory_hit")
            val first = value ?: BloodPhotoRepository.bitmap(uid, url)
            if (FirebaseAuth.getInstance().currentUser?.uid == viewer) value = first
            if (value == null && FirebaseAuth.getInstance().currentUser?.uid == viewer && !BloodPhotoRepository.isInline(url)) {
                val gallery = BloodPhotoRepository.load(listOf(uid), force = true, inline = true).urls[uid].orEmpty()
                // A missing object may change array ordering. Never substitute a different
                // version for the requested photo. Older backends use the original index.
                val fresh = if (ref.version != null) gallery.firstOrNull { BloodPhotoReference.parse(it).version == ref.version }
                    else gallery.getOrNull(index)
                val decoded = fresh?.let { BloodPhotoRepository.bitmap(uid, it) }
                if (FirebaseAuth.getInstance().currentUser?.uid == viewer) value = decoded
                if (decoded == null) Log.w("KMCBloodPhoto", "BLOOD_PHOTO_DECODE_OR_TRANSPORT_FAILED")
            }
        }
        val image = bitmap
        if (image != null && FirebaseAuth.getInstance().currentUser?.uid == viewer && ref.fresh()) {
            Image(image.asImageBitmap(), description, Modifier.fillMaxSize().then(com.kutchmuslim.enterprise.features.shared.renderedPortraitTag("blood")), contentScale = ContentScale.Crop)
            true
        } else false
    }
}
