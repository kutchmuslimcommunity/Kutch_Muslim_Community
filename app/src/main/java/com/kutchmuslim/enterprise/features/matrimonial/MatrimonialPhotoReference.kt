package com.kutchmuslim.enterprise.features.matrimonial

import android.graphics.Bitmap
import com.kutchmuslim.enterprise.features.shared.DirectoryPhotoWork
import android.os.SystemClock
import android.util.Log
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** A temporary authorization and immutable object version are different things.
 * Only a newly authorized reference may unlock an existing cached thumbnail. */
internal object MatrimonialPhotoReference {
    private const val PREFIX = "kmcmatrimonial1:"
    private const val LEASE_MS = 110_000L
    private val versionPattern = Regex("^[a-f0-9]{64}$")
    data class Reference(val transport: String, val version: String?, val issued: Long?) {
        fun remainingMs(): Long = issued?.let { (LEASE_MS - (SystemClock.elapsedRealtime() - it)).coerceIn(0L, LEASE_MS) } ?: LEASE_MS
        fun fresh(): Boolean = transport.isNotBlank() && (issued?.let { it >= 0L && SystemClock.elapsedRealtime() - it in 0..LEASE_MS } ?: true)
    }
    fun validVersion(value: String): Boolean = versionPattern.matches(value)
    fun pack(transport: String, version: String?, issued: Long): String =
        if (version != null && validVersion(version)) "$PREFIX$version:$issued:$transport" else transport
    fun parse(reference: String): Reference {
        if (!reference.startsWith(PREFIX)) return Reference(reference, null, null)
        val pieces = reference.removePrefix(PREFIX).split(':', limit = 3)
        val version = pieces.getOrNull(0)?.takeIf(::validVersion)
        val time = pieces.getOrNull(1)?.toLongOrNull()
        return if (version == null || time == null || pieces.size != 3) Reference("", null, -1L)
        else Reference(pieces[2], version, time)
    }
}

/** Only 320px thumbnails, no URLs, contacts or authorization tokens persisted.
 * Persistent app-private files (excluded from backup); bounded per image, not by age.
 * A server-authorized version is mandatory before reading a file. */
internal object MatrimonialPhotoDisk {
    private const val MAX_FILE = 256L * 1024
    private val lock = Any()
    private fun hash(value: String): String = DirectoryPhotoWork.hash(value)
    private fun root(): File = File(FirebaseApp.getInstance().applicationContext.noBackupFilesDir, "matrimonial_thumbnails_v1")
    private fun legacyRoot(): File = File(FirebaseApp.getInstance().applicationContext.cacheDir, "matrimonial_thumbnails_v1")
    private fun folder(viewer: String): File = File(root(), hash(viewer))
    private fun file(viewer: String, candidateUid: String, version: String): File =
        File(folder(viewer), hash("$candidateUid:$version") + ".jpg")
    private fun authorized(viewer: String, reference: MatrimonialPhotoReference.Reference, token: Long): Boolean =
        reference.version != null && reference.fresh() && MatrimonialPhotoMemory.isCurrent(viewer, token)

    private fun migrate(viewer: String, item: File): File {
        val legacyFolder = File(legacyRoot(), hash(viewer))
        if (legacyFolder.isDirectory && !folder(viewer).exists()) {
            root().mkdirs()
            legacyFolder.renameTo(folder(viewer))
        }
        val legacy = File(legacyFolder, item.name)
        return com.kutchmuslim.enterprise.features.shared.PersistentPhotoFiles.promote(item, legacy, MAX_FILE)
    }
    private fun prune(viewer: String) {
        // Account isolation: remove other account folders, but never evict a granted image for age.
        val account = hash(viewer)
        for (base in listOf(root(), legacyRoot())) {
            base.listFiles()?.filter { it.name != account }?.forEach { it.deleteRecursively() }
        }
    }

    suspend fun read(viewer: String, candidateUid: String, reference: MatrimonialPhotoReference.Reference, token: Long): Bitmap? = DirectoryPhotoWork.decode {
        synchronized(lock) {
            if (!authorized(viewer, reference, token)) return@synchronized null
            runCatching {
                val item = migrate(viewer, file(viewer, candidateUid, reference.version!!))
                if (item.length() !in 4..MAX_FILE) {
                    item.delete()
                    return@runCatching null
                }
                val started = SystemClock.elapsedRealtime()
                val decoded = DirectoryPhotoWork.readThumbnail(item)
                if (decoded == null || decoded.width > 320 || decoded.height > 320) {
                    item.delete()
                    return@runCatching null
                }
                if (!authorized(viewer, reference, token)) return@runCatching null
                item.setLastModified(System.currentTimeMillis())
                Log.i("KMCMatrimonialPhoto", "MATRIMONIAL_PHOTO_DISK_HIT")
                DirectoryPhotoWork.event("matrimonial", "disk_hit", started)
                decoded
            }.getOrNull()
        }
    }

    suspend fun write(viewer: String, candidateUid: String, reference: MatrimonialPhotoReference.Reference, token: Long, bitmap: Bitmap) = withContext(Dispatchers.IO) {
        synchronized(lock) {
            if (!authorized(viewer, reference, token)) return@synchronized
            runCatching {
                val item = file(viewer, candidateUid, reference.version!!)
                item.parentFile?.mkdirs()
                val temp = File(item.parentFile, item.name + ".tmp")
                try {
                    val ok = temp.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 85, it) }
                    if (ok && temp.length() in 4..MAX_FILE && authorized(viewer, reference, token)) {
                        if (temp.renameTo(item)) File(File(legacyRoot(), hash(viewer)), item.name).delete()
                    }
                } finally { temp.delete() }
                prune(viewer)
            }.onFailure { Log.w("KMCMatrimonialPhoto", "MATRIMONIAL_PHOTO_DISK_WRITE_FAILED") }
            Unit
        }
    }

    suspend fun readOffline(viewer: String, subject: String, index: Int): Bitmap? = DirectoryPhotoWork.decode {
        synchronized(lock) {
            val grant = com.kutchmuslim.enterprise.features.shared.OfflinePortraitGrants.read("matrimonial", viewer, subject, index) ?: return@synchronized null
            runCatching {
                val item = migrate(viewer, file(viewer, subject, grant.version))
                if (item.length() !in 4..MAX_FILE) return@runCatching null
                val bitmap = DirectoryPhotoWork.readThumbnail(item) ?: return@runCatching null
                val current = com.kutchmuslim.enterprise.features.shared.OfflinePortraitGrants.read("matrimonial", viewer, subject, index)
                if (current?.version != grant.version) return@runCatching null
                DirectoryPhotoWork.event("matrimonial", "offline_disk_hit")
                bitmap
            }.getOrNull()
        }
    }

    suspend fun purge() = withContext(Dispatchers.IO) {
        com.kutchmuslim.enterprise.features.shared.OfflinePortraitGrants.clearFeature("matrimonial")
        synchronized(lock) { runCatching { root().deleteRecursively(); legacyRoot().deleteRecursively() }; Unit }
    }
}
