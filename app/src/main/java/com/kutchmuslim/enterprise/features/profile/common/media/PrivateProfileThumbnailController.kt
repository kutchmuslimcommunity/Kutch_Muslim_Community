package com.kutchmuslim.enterprise.features.profile

import android.graphics.Bitmap
import androidx.compose.runtime.*

/** UI state only. Firebase dependency is isolated in PrivateThumbnailRepository. */
@Composable
internal fun PrivateProfileThumbnail(uid: String, path: String, gu: Boolean) {
    var bitmap by remember(uid, path) { mutableStateOf<Bitmap?>(null) }
    var expanded by remember(uid, path) { mutableStateOf(false) }
    DisposableEffect(uid, path) {
        val dispose = PrivateThumbnailRepository.observe(uid, path) { value ->
            bitmap = value
            if (value == null) expanded = false
        }
        onDispose { dispose() }
    }
    PrivateProfileThumbnailUi(bitmap, expanded, gu,
        onOpen = { expanded = true }, onClose = { expanded = false })
}
