package com.kutchmuslim.enterprise.features.shared

import java.io.File

/** Upgrade the previous evictable cache lazily, only after the caller checks access.
 * Never discard the only valid copy if storage is full or migration fails. */
internal object PersistentPhotoFiles {
    fun promote(target: File, legacy: File, maxBytes: Long): File {
        if (target.isFile) return target
        if (!legacy.isFile || legacy.length() !in 1..maxBytes) return target
        return runCatching {
            target.parentFile?.mkdirs()
            if (legacy.renameTo(target)) target else legacy
        }.getOrDefault(legacy)
    }
}
