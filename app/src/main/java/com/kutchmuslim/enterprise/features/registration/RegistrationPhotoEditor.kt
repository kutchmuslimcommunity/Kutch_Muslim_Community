
package com.kutchmuslim.enterprise.features.registration

import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.graphics.Paint
import android.net.Uri
import android.os.Build
import android.widget.LinearLayout
import android.widget.NumberPicker
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.core.content.FileProvider
import com.kutchmuslim.enterprise.R
import com.kutchmuslim.enterprise.core.authentication.*
import com.kutchmuslim.enterprise.core.localization.LocalKmcLanguage
import com.kutchmuslim.enterprise.core.localization.kmcStringResource
import com.kutchmuslim.enterprise.core.localization.R as LR
import java.io.ByteArrayOutputStream
import java.io.File
import java.text.DateFormatSymbols
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch


internal fun decodePhoto(
    uri: Uri,
    context: Context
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
                val factor = 2200f / longest
                decoder.setTargetSize(
                    (info.size.width * factor).toInt()
                        .coerceAtLeast(1),
                    (info.size.height * factor).toInt()
                        .coerceAtLeast(1)
                )
            }
            decoder.allocator =
                ImageDecoder.ALLOCATOR_SOFTWARE
        }
    }
    return context.contentResolver
        .openInputStream(uri)?.use { stream ->
            val bytes = stream.readBytes()
            if (bytes.size > 20 * 1024 * 1024) return null
            val bounds = BitmapFactory.Options().apply {
                inJustDecodeBounds = true
            }
            BitmapFactory.decodeByteArray(
                bytes, 0, bytes.size, bounds
            )
            if (bounds.outWidth <= 0 ||
                bounds.outHeight <= 0
            ) return null
            var sample = 1
            while (maxOf(
                    bounds.outWidth, bounds.outHeight
                ) / sample > 2200) sample *= 2
            BitmapFactory.decodeByteArray(
                bytes, 0, bytes.size,
                BitmapFactory.Options().apply {
                    inSampleSize = sample
                }
            )
        }
}

internal fun decodeAvatar(bytes: ByteArray): Bitmap? =
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)

internal fun cropAvatar(
    bitmap: Bitmap,
    zoom: Float,
    pan: Offset,
    previewPx: Float
): ByteArray? {
    val outputSize = 900
    val output = Bitmap.createBitmap(
        outputSize, outputSize, Bitmap.Config.ARGB_8888
    )
    val base = maxOf(
        outputSize.toFloat() / bitmap.width,
        outputSize.toFloat() / bitmap.height
    )
    val scale = base * zoom
    val factor = outputSize / previewPx.coerceAtLeast(1f)
    val transform = Matrix().apply {
        setScale(scale, scale)
        postTranslate(
            (outputSize - bitmap.width * scale) / 2f +
                    pan.x * factor,
            (outputSize - bitmap.height * scale) / 2f +
                    pan.y * factor
        )
    }
    Canvas(output).drawBitmap(
        bitmap, transform,
        Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    )
    val stream = ByteArrayOutputStream()
    output.compress(Bitmap.CompressFormat.JPEG, 82, stream)
    return stream.toByteArray().takeIf {
        it.size < 10 * 1024 * 1024
    }
}

@Composable
internal fun RegPhotoEditor(
    bitmap: Bitmap,
    language: String,
    onCancel: () -> Unit,
    onSave: (ByteArray?) -> Unit
) {
    var zoom by remember(bitmap) {
        mutableFloatStateOf(1f)
    }
    var pan by remember(bitmap) {
        mutableStateOf(Offset.Zero)
    }
    val size = 260.dp
    val density = LocalDensity.current
    val previewPx = with(density) { size.toPx() }
    val base = maxOf(
        previewPx / bitmap.width,
        previewPx / bitmap.height
    )

    fun clamp(point: Offset, scale: Float): Offset {
        val maxX = (
                (bitmap.width * base * scale - previewPx) / 2f
                ).coerceAtLeast(0f)
        val maxY = (
                (bitmap.height * base * scale - previewPx) / 2f
                ).coerceAtLeast(0f)
        return Offset(
            point.x.coerceIn(-maxX, maxX),
            point.y.coerceIn(-maxY, maxY)
        )
    }

    Dialog(onDismissRequest = onCancel) {
        Surface(
            color = White,
            shape = RoundedCornerShape(24.dp)
        ) {
            Column(
                modifier = Modifier.padding(15.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    if (language == "gu") "પ્રોફાઇલ ફોટો ગોઠવો"
                    else "Adjust Profile Photo",
                    fontSize = 18.sp, color = Ink,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    if (language == "gu")
                        "ફોટો ખસેડો અથવા બે આંગળીઓથી મોટો-નાનો કરો"
                    else "Drag to position your face · Pinch to zoom",
                    color = Muted, fontSize = 12.sp,
                    textAlign = TextAlign.Center
                )
                Box(
                    modifier = Modifier
                        .size(size)
                        .clip(CircleShape)
                        .background(Color(0xFFE9ECF5))
                        .pointerInput(bitmap) {
                            detectTransformGestures {
                                    _, drag, pinch, _ ->
                                val next = (zoom * pinch)
                                    .coerceIn(1f, 5f)
                                pan = clamp(pan + drag, next)
                                zoom = next
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        bitmap = bitmap.asImageBitmap(),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                scaleX = zoom
                                scaleY = zoom
                                translationX = pan.x
                                translationY = pan.y
                            }
                    )
                }
                Slider(
                    value = zoom,
                    onValueChange = {
                        zoom = it
                        pan = clamp(pan, zoom)
                    },
                    valueRange = 1f..5f
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onCancel,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            if (language == "gu") "રદ કરો" else "Cancel",
                            color = Blue
                        )
                    }
                    Button(
                        onClick = {
                            onSave(cropAvatar(
                                bitmap, zoom, pan, previewPx
                            ))
                        },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Blue
                        )
                    ) {
                        Text(
                            if (language == "gu") "સાચવો" else "Save",
                            color = White
                        )
                    }
                }
            }
        }
    }
}

