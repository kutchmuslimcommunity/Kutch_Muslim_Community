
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


@Composable
internal fun RegDobWheel(
    current: String,
    language: String,
    onDismiss: () -> Unit,
    onSelected: (String) -> Unit
) {
    val calendar = remember(current) {
        parseDob(current)
            ?: Calendar.getInstance().apply {
                add(Calendar.YEAR, -20)
            }
    }
    var day by remember(current) {
        mutableIntStateOf(calendar.get(Calendar.DAY_OF_MONTH))
    }
    var month by remember(current) {
        mutableIntStateOf(calendar.get(Calendar.MONTH) + 1)
    }
    var year by remember(current) {
        mutableIntStateOf(calendar.get(Calendar.YEAR))
    }
    var invalid by remember { mutableStateOf(false) }
    val currentYear = remember {
        Calendar.getInstance().get(Calendar.YEAR)
    }
    val monthLabels = remember(language) {
        DateFormatSymbols(
            Locale.forLanguageTag(
                if (language == "gu") "gu-IN-u-nu-latn" else "en-u-nu-latn"
            )
        ).months.take(12).toTypedArray()
    }

    Dialog(onDismissRequest = onDismiss) {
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
                    if (language == "gu") "જન્મ તારીખ પસંદ કરો"
                    else "Select Date of Birth",
                    color = Ink, fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    listOf(
                        if (language == "gu") "દિવસ" else "Day",
                        if (language == "gu") "મહિનો" else "Month",
                        if (language == "gu") "વર્ષ" else "Year"
                    ).forEach {
                        Text(it, color = Muted, fontSize = 12.sp)
                    }
                }
                AndroidView(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(170.dp),
                    factory = { context ->
                        LinearLayout(context).apply {
                            orientation = LinearLayout.HORIZONTAL

                            fun picker(
                                lower: Int,
                                upper: Int,
                                selected: Int,
                                names: Array<String>? = null,
                                callback: (Int) -> Unit
                            ): NumberPicker {
                                return NumberPicker(context).apply {
                                    descendantFocusability =
                                        NumberPicker.FOCUS_BLOCK_DESCENDANTS
                                    minValue = lower
                                    maxValue = upper
                                    if (names != null) displayedValues = names
                                    value = selected.coerceIn(lower, upper)
                                    wrapSelectorWheel = true
                                    // Android's native picker can inherit light text in dark mode.
                                    // Keep the white registration dialog's values dark and legible.
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                                        textColor = android.graphics.Color.rgb(8, 8, 8)
                                    }
                                    setOnValueChangedListener { _, _, next ->
                                        callback(next)
                                        invalid = false
                                    }
                                }
                            }
                            addView(
                                picker(1, 31, day) { day = it },
                                LinearLayout.LayoutParams(0, -1, 0.8f)
                            )
                            addView(
                                picker(1, 12, month, monthLabels) {
                                    month = it
                                },
                                LinearLayout.LayoutParams(0, -1, 1.5f)
                            )
                            addView(
                                picker(1900, currentYear, year) {
                                    year = it
                                },
                                LinearLayout.LayoutParams(0, -1, 1.1f)
                            )
                        }
                    },
                    update = { layout ->
                        (layout.getChildAt(0) as NumberPicker).value = day
                        (layout.getChildAt(1) as NumberPicker).value = month
                        (layout.getChildAt(2) as NumberPicker).value = year
                    }
                )
                if (invalid) {
                    Text(
                        if (language == "gu") "માન્ય તારીખ પસંદ કરો"
                        else "Select a valid date",
                        color = ErrorRed
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            if (language == "gu") "રદ કરો" else "Cancel",
                            color = Blue
                        )
                    }
                    Button(
                        onClick = {
                            val chosen = String.format(
                                Locale.ROOT,
                                "%02d/%02d/%04d",
                                day, month, year
                            )
                            if (parseDob(chosen) == null) {
                                invalid = true
                            } else {
                                onSelected(chosen)
                            }
                        },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Blue
                        )
                    ) {
                        Text(
                            if (language == "gu") "પસંદ કરો" else "Select",
                            color = White
                        )
                    }
                }
            }
        }
    }
}

