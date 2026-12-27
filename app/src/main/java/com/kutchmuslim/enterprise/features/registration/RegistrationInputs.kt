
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
internal fun RegInput(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    keyboard: KeyboardType = KeyboardType.Text,
    digits: Int? = null
) {
    val invalid = label in InvalidLabels.current
    OutlinedTextField(
        value = value,
        onValueChange = { input ->
            onChange(
                if (digits == null) input.take(100)
                else registrationAsciiDigits(input, digits)
            )
        },
        label = {
            Text(
                label, color = if (invalid) ErrorRed else Ink,
                fontWeight = FontWeight.Medium
            )
        },
        isError = invalid,
        singleLine = true,
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(13.dp),
        keyboardOptions = KeyboardOptions(
            keyboardType = keyboard,
            imeAction = ImeAction.Next
        ),
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = Ink,
            unfocusedTextColor = Ink,
            errorTextColor = Ink,
            focusedLabelColor = Ink,
            unfocusedLabelColor = Ink,
            focusedBorderColor = Blue,
            unfocusedBorderColor = Border,
            errorBorderColor = ErrorRed,
            errorLabelColor = ErrorRed,
            focusedContainerColor = White,
            unfocusedContainerColor = White
        )
    )
}

internal fun formatDob(raw: String): String {
    val digits = raw.filter {
        it in '0'..'9'
    }.take(8)
    return buildString {
        digits.forEachIndexed { index, char ->
            if (index == 2 || index == 4) append('/')
            append(char)
        }
    }
}

internal class DobTransformation : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val digits = text.text.filter {
            it in '0'..'9'
        }.take(8)
        val shown = formatDob(digits)
        val offset = object : OffsetMapping {
            override fun originalToTransformed(offset: Int): Int {
                val pos = offset.coerceIn(0, digits.length)
                return when {
                    pos <= 2 -> pos
                    pos <= 4 -> pos + 1
                    else -> pos + 2
                }
            }
            override fun transformedToOriginal(offset: Int): Int {
                return when {
                    offset <= 2 -> offset
                    offset <= 5 -> offset - 1
                    else -> offset - 2
                }.coerceIn(0, digits.length)
            }
        }
        return TransformedText(
            AnnotatedString(shown), offset
        )
    }
}

@Composable
internal fun RegDobInput(
    value: String,
    language: String,
    onChange: (String) -> Unit,
    onPicker: () -> Unit
) {
    val label = kmcStringResource(LR.string.kmc_reg_dob)
    val invalid = label in InvalidLabels.current ||
            (value.length == 10 && parseDob(value) == null)
    OutlinedTextField(
        value = value.filter { it in '0'..'9' }.take(8),
        onValueChange = { onChange(formatDob(it)) },
        label = { Text(label, color = if (invalid) ErrorRed else Ink) },
        isError = invalid,
        placeholder = { Text("DD/MM/YYYY", color = Muted) },
        visualTransformation = remember { DobTransformation() },
        singleLine = true,
        trailingIcon = {
            IconButton(onClick = onPicker) {
                Text("📅", fontSize = 22.sp)
            }
        },
        supportingText = {
            Text(
                if (language == "gu")
                    "લખો અથવા તારીખ પસંદ કરો"
                else "Type or choose a date",
                fontSize = 11.sp, color = Muted
            )
        },
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.Number,
            imeAction = ImeAction.Next
        ),
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(13.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = Ink,
            unfocusedTextColor = Ink,
            errorTextColor = Ink,
            focusedLabelColor = Ink,
            unfocusedLabelColor = Ink,
            focusedBorderColor = Blue,
            unfocusedBorderColor = Border,
            errorBorderColor = ErrorRed,
            errorLabelColor = ErrorRed,
            focusedContainerColor = White,
            unfocusedContainerColor = White
        )
    )
    if (value.length == 10 && parseDob(value) == null) {
        Text(
            if (language == "gu") "માન્ય જન્મ તારીખ દાખલ કરો"
            else "Enter a valid date of birth",
            color = ErrorRed, fontSize = 12.sp
        )
    }
}

