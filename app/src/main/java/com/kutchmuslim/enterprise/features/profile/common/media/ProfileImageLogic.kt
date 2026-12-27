package com.kutchmuslim.enterprise.features.profile

import android.content.Context
import android.graphics.*
import android.net.Uri
import android.os.Build
import android.util.AtomicFile
import androidx.compose.ui.geometry.Offset
import java.io.ByteArrayOutputStream
import java.io.File

internal fun photoCache(
    context: Context,
    uid: String,
    path: String = "member_profile_photos/$uid/profile.jpg"
): File = File(
    File(context.noBackupFilesDir, "owner_profile_photos"),
    if (path.endsWith("/profile.jpg")) "member_profile_${uid}.jpg" else "member_profile_${uid}_${path.substringAfterLast('/')}"
)

internal fun decodeImage(
    context: Context,
    uri: Uri
): Bitmap? {
    if (Build.VERSION.SDK_INT >= 28) {
        return ImageDecoder.decodeBitmap(
            ImageDecoder.createSource(
                context.contentResolver, uri
            )
        ) { decoder, info, _ ->
            val longest = maxOf(
                info.size.width, info.size.height
            )

            if (longest > 2200) {
                val ratio = 2200f / longest
                decoder.setTargetSize(
                    (info.size.width * ratio).toInt()
                        .coerceAtLeast(1),
                    (info.size.height * ratio).toInt()
                        .coerceAtLeast(1)
                )
            }
            decoder.allocator =
                ImageDecoder.ALLOCATOR_SOFTWARE
        }
    }

    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    val boundsStream = context.contentResolver.openInputStream(uri) ?: return null
    boundsStream.use { BitmapFactory.decodeStream(it, null, bounds) }
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
    var sample = 1
    while (maxOf(bounds.outWidth, bounds.outHeight) / sample > 2200) sample *= 2

    return context.contentResolver.openInputStream(uri)?.use { stream ->
        BitmapFactory.decodeStream(stream, null, BitmapFactory.Options().apply { inSampleSize = sample })
    }
}

internal fun cropImage(
    bitmap: Bitmap,
    zoom: Float,
    pan: Offset,
    previewPx: Float
): ByteArray {
    val size = 850
    val scale = maxOf(
        size.toFloat() / bitmap.width,
        size.toFloat() / bitmap.height
    ) * zoom

    val factor = size /
            previewPx.coerceAtLeast(1f)

    val result = Bitmap.createBitmap(
        size, size, Bitmap.Config.ARGB_8888
    )

    val matrix = Matrix().apply {
        setScale(scale, scale)
        postTranslate(
            (size - bitmap.width * scale) / 2f +
                    pan.x * factor,
            (size - bitmap.height * scale) / 2f +
                    pan.y * factor
        )
    }

    Canvas(result).drawBitmap(
        bitmap,
        matrix,
        Paint(
            Paint.ANTI_ALIAS_FLAG or
                    Paint.FILTER_BITMAP_FLAG
        )
    )

    val output = ByteArrayOutputStream()
    result.compress(
        Bitmap.CompressFormat.JPEG,
        82,
        output
    )
    result.recycle()
    return output.toByteArray()
}


private const val PHOTO_CACHE_TTL_MS = 5 * 60 * 1000L
internal data class CachedProfilePhoto(val bitmap: Bitmap, val fresh: Boolean, val savedAt: Long)

internal fun decodeProfileThumbnail(bytes: ByteArray): Bitmap? {
    if (bytes.isEmpty() || bytes.size > 6 * 1024 * 1024) return null
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
    var sample = 1
    while (maxOf(bounds.outWidth, bounds.outHeight) / sample > 512) sample *= 2
    return BitmapFactory.decodeByteArray(bytes, 0, bytes.size,
        BitmapFactory.Options().apply { inSampleSize = sample })
}

@Synchronized
internal fun readProfilePhotoCache(context: Context, uid: String, path: String = "member_profile_photos/$uid/profile.jpg"): CachedProfilePhoto? {
    val target = photoCache(context, uid, path)
    val file = com.kutchmuslim.enterprise.features.shared.PersistentPhotoFiles.promote(target, File(context.cacheDir, target.name), 6L * 1024 * 1024)
    if (!file.isFile || file.length() !in 1L..(6L * 1024 * 1024)) return null
    val age = System.currentTimeMillis() - file.lastModified()
    val bitmap = decodeProfileThumbnail(AtomicFile(file).readFully()) ?: return null
    return CachedProfilePhoto(bitmap, age in 0L until PHOTO_CACHE_TTL_MS, file.lastModified())
}

@Synchronized
internal fun writeProfilePhotoCache(context: Context, uid: String, bytes: ByteArray,
                                   notNewerThan: Long = Long.MAX_VALUE,
                                   path: String = "member_profile_photos/$uid/profile.jpg",
                                   stillCurrent: () -> Boolean = { true }) {
    if (bytes.isEmpty() || bytes.size > 6 * 1024 * 1024) return
    val file = photoCache(context, uid, path)
    val legacy = File(context.cacheDir, file.name)
    if (!stillCurrent() || maxOf(file.lastModified(), legacy.lastModified()) > notNewerThan) return
    file.parentFile?.mkdirs()
    val atomic = AtomicFile(file)
    val stream = atomic.startWrite()
    try { stream.write(bytes); atomic.finishWrite(stream) }
    catch (e: Exception) { atomic.failWrite(stream); throw e }
    // Retain only the latest cached version for this owner (not cloud objects).
    val prefix = "member_profile_${uid}_photo_"
    File(context.cacheDir, file.name).delete()
    listOf(file.parentFile, context.cacheDir).forEach { folder ->
        folder?.listFiles()?.filter { it.name.startsWith(prefix) && it != file && it.name.endsWith(".jpg") }?.forEach { AtomicFile(it).delete() }
    }
}

/** Pointer is accepted only within the signed-in owner's photo directory. */
internal fun primaryProfilePhotoPath(uid: String, stored: String): String {
    val prefix = "member_profile_photos/$uid/"
    val filename = stored.removePrefix(prefix)
    return if (stored.startsWith(prefix) && Regex("photo_[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}\\.jpg").matches(filename)) stored else prefix + "profile.jpg"
}

/** Keep the encrypted callable request below its 180k JSON size limit. IO only. */
internal fun boundedProfilePhoto(bytes: ByteArray): ByteArray? {
    if (bytes.isEmpty() || bytes.size > 6 * 1024 * 1024) return null
    if (bytes.size <= 120000) return bytes
    val original = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return null
    try {
        for (size in listOf(850, 640, 480, 320)) {
            val scale = minOf(1f, size.toFloat() / maxOf(original.width, original.height))
            val bitmap = if (scale == 1f) original else Bitmap.createScaledBitmap(original,
                (original.width * scale).toInt().coerceAtLeast(1), (original.height * scale).toInt().coerceAtLeast(1), true)
            try {
                for (quality in listOf(80, 70, 60)) {
                    val output = ByteArrayOutputStream()
                    if (bitmap.compress(Bitmap.CompressFormat.JPEG, quality, output) && output.size() <= 120000) return output.toByteArray()
                }
            } finally { if (bitmap !== original) bitmap.recycle() }
        }
    } finally { original.recycle() }
    return null
}
