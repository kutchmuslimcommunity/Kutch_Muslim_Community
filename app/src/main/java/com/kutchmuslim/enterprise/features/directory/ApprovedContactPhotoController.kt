package com.kutchmuslim.enterprise.features.directory

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL

private val Ink = Color(0xFF17223B)
private val Muted = Color(0xFF44516B)
private val Blue = Color(0xFF3F51B5)

/** Separate short-lived signed-image IO, never executed inside presentation UI. */
internal object ApprovedContactPhotoRepository {
    suspend fun fetch(url: String): Bitmap? = withContext(Dispatchers.IO) {
        if (!url.startsWith("https://")) return@withContext null
        runCatching {
            val connection = (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 7000
                readTimeout = 10000
                instanceFollowRedirects = false
            }
            try {
                if (connection.responseCode != 200) error("Photo unavailable")
                val bytes = ByteArrayOutputStream()
                connection.inputStream.use { stream ->
                    val buffer = ByteArray(8192)
                    var count = 0
                    while (true) {
                        val length = stream.read(buffer)
                        if (length < 0) break
                        count += length
                        if (count > 6 * 1024 * 1024) error("Photo too large")
                        bytes.write(buffer, 0, length)
                    }
                }
                val raw = bytes.toByteArray()
                BitmapFactory.decodeByteArray(raw, 0, raw.size)
            } finally {
                connection.disconnect()
            }
        }.getOrNull()
    }
}

/** Image-state coordinator: UI only receives the bitmap/result. */
@Composable
internal fun SignedPhoto(photo: ApprovedPhoto) {
    var image by remember(photo.url) { mutableStateOf<Bitmap?>(null) }
    var failed by remember(photo.url) { mutableStateOf(false) }
    LaunchedEffect(photo.url) {
        image = ApprovedContactPhotoRepository.fetch(photo.url)
        failed = image == null
    }
    ApprovedContactPhotoUi(photo.title, image, failed)
}

@Composable
internal fun ApprovedContactPhotoUi(title: String, image: Bitmap?, failed: Boolean) {
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Text(title, color = Ink, fontWeight = FontWeight.SemiBold)
        when {
            image != null -> Image(
                bitmap = image.asImageBitmap(), contentDescription = title,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxWidth().heightIn(max = 280.dp)
            )
            failed -> Text("Photo unavailable", color = Muted)
            else -> CircularProgressIndicator(color = Blue)
        }
    }
}
