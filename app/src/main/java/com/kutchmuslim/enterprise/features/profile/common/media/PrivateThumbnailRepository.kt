package com.kutchmuslim.enterprise.features.profile

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.storage.FirebaseStorage
import com.kutchmuslim.enterprise.features.shared.DirectoryPhotoWork
import com.kutchmuslim.enterprise.features.shared.OptionalCachePressure
import com.kutchmuslim.enterprise.features.shared.MemoryPressurePolicy
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/** Owner-only, short-lived memory thumbnails; no persistent photo cache. */
internal object PrivateThumbnailRepository {
    private const val FRESH_MS = 5L * 60 * 1000
    private data class Entry(val image: Bitmap, val savedAt: Long)
    private val thumbnails = object : LruCache<String, Entry>(12 * 1024) {
        override fun sizeOf(key: String, value: Entry) =
            (value.image.byteCount / 1024).coerceAtLeast(1)
    }
    private var activeUid: String? = null
    private var generation = 0L
    init {
        OptionalCachePressure.register("owner_bitmaps", MemoryPressurePolicy.CacheKind.BITMAP_KIB) { action ->
            synchronized(this) {
                val before = thumbnails.size()
                thumbnails.trimToSize(MemoryPressurePolicy.target(before, action))
                before to thumbnails.size()
            }
        }
    }

    private fun decodeThumbnail(bytes: ByteArray): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while (bounds.outWidth / sample > 1024 || bounds.outHeight / sample > 1024) {
            sample *= 2
        }
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size,
            BitmapFactory.Options().apply { inSampleSize = sample })
    }

    @Synchronized private fun scopeTo(uid: String?) {
        if (uid != activeUid) {
            thumbnails.evictAll()
            activeUid = uid
            generation++
        }
    }

    fun observe(uid: String, path: String, onChanged: (Bitmap?) -> Unit): () -> Unit {
        val auth = FirebaseAuth.getInstance()
        scopeTo(auth.currentUser?.uid)
        var active = true
        val observerScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        val requestGeneration = synchronized(this) { generation }
        val listener = FirebaseAuth.AuthStateListener { state ->
            scopeTo(state.currentUser?.uid)
            if (active && state.currentUser?.uid != uid) onChanged(null)
        }
        auth.addAuthStateListener(listener)
        val key = "$uid:$path"
        val cached = synchronized(this) { thumbnails.get(key) }
            ?.takeIf { System.currentTimeMillis() - it.savedAt in 0..FRESH_MS }
        if (cached != null && auth.currentUser?.uid == uid) {
            onChanged(cached.image)
        } else if ((SpecializedMediaPaths.photo(uid, path) || SpecializedMediaPaths.careerPhoto(uid, path)) && auth.currentUser?.uid == uid) {
            FirebaseStorage.getInstance().reference.child(path)
                .getBytes(6L * 1024 * 1024)
                .addOnSuccessListener { bytes ->
                    if (active && auth.currentUser?.uid == uid) {
                        observerScope.launch {
                            val started = android.os.SystemClock.elapsedRealtime()
                            val photo = DirectoryPhotoWork.decode { runCatching { decodeThumbnail(bytes) }.getOrNull() }
                            val accepted = synchronized(this@PrivateThumbnailRepository) {
                                if (!active || generation != requestGeneration || auth.currentUser?.uid != uid) false
                                else {
                                    if (photo != null) thumbnails.put(key, Entry(photo, System.currentTimeMillis()))
                                    true
                                }
                            }
                            if (accepted) {
                                if (photo != null) DirectoryPhotoWork.event("owner", "thumbnail_decode", started)
                                onChanged(photo)
                            }
                        }
                    }
                }
                .addOnFailureListener { if (active) onChanged(null) }
        } else onChanged(null)
        return {
            active = false
            observerScope.cancel()
            auth.removeAuthStateListener(listener)
            onChanged(null)
        }
    }
}
