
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


@Composable
internal fun DateWheel(
    initialValue: String,
    gu: Boolean,
    onCancel: () -> Unit,
    onConfirm: (String) -> Unit
) {
    val initial = remember(initialValue) {
        parseDate(initialValue)
            ?: Calendar.getInstance()
    }

    var day by remember {
        mutableIntStateOf(
            initial.get(Calendar.DAY_OF_MONTH)
        )
    }
    var month by remember {
        mutableIntStateOf(
            initial.get(Calendar.MONTH) + 1
        )
    }
    var year by remember {
        mutableIntStateOf(
            initial.get(Calendar.YEAR)
        )
    }
    var invalid by remember {
        mutableStateOf(false)
    }

    val currentYear = remember {
        Calendar.getInstance().get(Calendar.YEAR)
    }

    val monthNames = remember(gu) {
        DateFormatSymbols(
            Locale.forLanguageTag(
                if (gu) "gu-IN-u-nu-latn" else "en-IN-u-nu-latn"
            )
        ).months.take(12).toTypedArray()
    }

    Dialog(onDismissRequest = onCancel) {
        Surface(
            color = White,
            shape = RoundedCornerShape(22.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    if (gu) "તારીખ પસંદ કરો"
                    else "Select Date",
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    color = Ink
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    listOf(
                        if (gu) "દિવસ" else "Day",
                        if (gu) "મહિનો" else "Month",
                        if (gu) "વર્ષ" else "Year"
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

                            fun wheel(
                                from: Int,
                                to: Int,
                                selected: Int,
                                names: Array<String>? = null,
                                changed: (Int) -> Unit
                            ): NumberPicker =
                                NumberPicker(context).apply {
                                    descendantFocusability =
                                        NumberPicker.FOCUS_BLOCK_DESCENDANTS
                                    minValue = from
                                    maxValue = to
                                    if (names != null) {
                                        displayedValues = names
                                    }
                                    value = selected.coerceIn(from, to)
                                    wrapSelectorWheel = true
                                    setOnValueChangedListener {
                                            _, _, next ->
                                        changed(next)
                                        invalid = false
                                    }
                                }

                            addView(
                                wheel(1, 31, day, changed = {
                                    day = it
                                }),
                                LinearLayout.LayoutParams(
                                    0, -1, 0.8f
                                )
                            )

                            addView(
                                wheel(
                                    1, 12, month, monthNames,
                                    changed = { month = it }
                                ),
                                LinearLayout.LayoutParams(
                                    0, -1, 1.5f
                                )
                            )

                            addView(
                                wheel(
                                    1900, currentYear, year,
                                    changed = { year = it }
                                ),
                                LinearLayout.LayoutParams(
                                    0, -1, 1.1f
                                )
                            )
                        }
                    },
                    update = { layout ->
                        (layout.getChildAt(0) as NumberPicker)
                            .value = day
                        (layout.getChildAt(1) as NumberPicker)
                            .value = month
                        (layout.getChildAt(2) as NumberPicker)
                            .value = year
                    }
                )

                if (invalid) {
                    Text(
                        if (gu) "માન્ય તારીખ પસંદ કરો"
                        else "Choose a valid date",
                        color = ErrorRed
                    )
                }

                Row(
                    horizontalArrangement =
                        Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onCancel,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            if (gu) "રદ કરો" else "Cancel"
                        )
                    }
                    Button(
                        onClick = {
                            val date = String.format(
                                Locale.ROOT,
                                "%02d/%02d/%04d",
                                day, month, year
                            )
                            if (parseDate(date) == null) {
                                invalid = true
                            } else {
                                onConfirm(date)
                            }
                        },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Blue
                        )
                    ) {
                        Text(
                            if (gu) "પસંદ કરો" else "Select",
                            color = White
                        )
                    }
                }
            }
        }
    }
}

