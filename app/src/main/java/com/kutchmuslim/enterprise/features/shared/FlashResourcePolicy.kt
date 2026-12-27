package com.kutchmuslim.enterprise.features.shared

import android.app.ActivityManager
import android.content.Context
import android.net.ConnectivityManager
import com.google.firebase.FirebaseApp
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

/** Shared bounded foreground read and image work; never applies to urgent writes or auth. */
internal object FlashResourcePolicy {
    private val context get() = FirebaseApp.getInstance().applicationContext
    private val lowMemory by lazy {
        val manager = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        manager.isLowRamDevice || manager.memoryClass <= 128
    }
    private val trimmers = java.util.concurrent.CopyOnWriteArrayList<() -> Unit>()
    fun registerTrimmer(trim: () -> Unit) { trimmers.add(trim) }
    fun trimImages() { trimmers.forEach { it() } }
    val thumbnailKiB: Int get() = if (lowMemory) 4 * 1024 else 8 * 1024
    private val directorySlots by lazy { Semaphore(if (lowMemory) 2 else 4) }
    private val imageSlots by lazy { Semaphore(if (lowMemory) 1 else 3) }
    suspend fun <T> directory(block: suspend () -> T): T = directorySlots.withPermit { block() }
    suspend fun <T> image(block: suspend () -> T): T = imageSlots.withPermit { block() }
    fun hasNetwork(context: Context): Boolean = runCatching {
        // A captive/unvalidated network is not proof of internet, but may recover.
        // Do not reject an actual request solely on validation status.
        val manager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        manager.activeNetwork != null
    }.getOrDefault(true)
}
