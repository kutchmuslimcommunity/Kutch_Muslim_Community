
package com.kutchmuslim.enterprise.features.profile

import android.content.Context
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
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
import com.kutchmuslim.enterprise.core.localization.LocalKmcLanguage
import com.kutchmuslim.enterprise.features.registration.RegOption
import com.kutchmuslim.enterprise.features.registration.RegistrationCatalog
import java.io.ByteArrayOutputStream
import java.io.File
import java.text.DateFormatSymbols
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext


@Composable
internal fun PhotoCropDialog(
    bitmap: Bitmap,
    gu: Boolean,
    onCancel: () -> Unit,
    onSave: (ByteArray) -> Unit
) {
    var zoom by remember(bitmap) {
        mutableFloatStateOf(1f)
    }
    var pan by remember(bitmap) {
        mutableStateOf(Offset.Zero)
    }

    val scope = rememberCoroutineScope()
    var processing by remember(bitmap) { mutableStateOf(false) }
    var cropFailed by remember(bitmap) { mutableStateOf(false) }
    val preview = 250.dp
    val density = LocalDensity.current
    val pixels = with(density) { preview.toPx() }

    val base = maxOf(
        pixels / bitmap.width,
        pixels / bitmap.height
    )

    fun clamp(pos: Offset, scale: Float): Offset {
        val x = (
                (bitmap.width * base * scale - pixels) / 2f
                ).coerceAtLeast(0f)
        val y = (
                (bitmap.height * base * scale - pixels) / 2f
                ).coerceAtLeast(0f)

        return Offset(
            pos.x.coerceIn(-x, x),
            pos.y.coerceIn(-y, y)
        )
    }

    Dialog(onDismissRequest = { if (!processing) onCancel() }) {
        Surface(
            color = White,
            shape = RoundedCornerShape(22.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    if (gu) "ફોટો ગોઠવો"
                    else "Adjust Profile Photo",
                    color = Ink,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )

                Box(
                    modifier = Modifier
                        .size(preview)
                        .clip(CircleShape)
                        .background(Color(0xFFE7ECF5))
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
                        modifier = Modifier.fillMaxSize()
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

                if (cropFailed) Text(if (gu) "ફોટો તૈયાર થયો નથી. ફરી પ્રયાસ કરો." else "Could not prepare photo. Retry.", color = MaterialTheme.colorScheme.error)
                Row(
                    horizontalArrangement =
                        Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onCancel,
                        enabled = !processing,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            if (gu) "રદ કરો" else "Cancel"
                        )
                    }

                    Button(
                        onClick = {
                            processing = true
                            cropFailed = false
                            val selectedZoom = zoom
                            val selectedPan = pan
                            scope.launch {
                                try {
                                    val bytes = withContext(Dispatchers.Default) {
                                        cropImage(bitmap, selectedZoom, selectedPan, pixels)
                                    }
                                    if (bytes.isNotEmpty()) onSave(bytes) else cropFailed = true
                                } catch (e: CancellationException) { throw e }
                                catch (_: Exception) { cropFailed = true }
                                finally { processing = false }
                            }
                        },
                        enabled = !processing,
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Blue
                        )
                    ) {
                        Text(
                            if (processing) (if (gu) "તૈયાર થઈ રહ્યું છે…" else "Preparing…") else (if (gu) "સાચવો" else "Save"),
                            color = White
                        )
                    }
                }
            }
        }
    }
}
