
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
internal fun RegSection(
    title: String,
    description: String,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        Text(
            title, color = Ink, fontSize = 17.sp,
            fontWeight = FontWeight.Bold
        )
        Text(
            description, color = Muted,
            fontSize = 13.sp, lineHeight = 19.sp
        )
        content()
    }
}

@Composable
internal fun RegLookup(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    onFetch: () -> Unit,
    loading: Boolean
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        RegInput(
            label = label,
            value = value,
            onChange = onChange,
            modifier = Modifier.weight(1f),
            keyboard = KeyboardType.Number,
            digits = 8
        )
        OutlinedButton(
            onClick = onFetch,
            enabled = !loading && value.length == 8,
            modifier = Modifier.height(54.dp),
            contentPadding = PaddingValues(horizontal = 9.dp),
            shape = RoundedCornerShape(12.dp)
        ) {
            if (loading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp
                )
            } else {
                Text(
                    kmcStringResource(LR.string.kmc_reg_fetch),
                    color = Blue, fontSize = 12.sp
                )
            }
        }
    }
}

@Composable
internal fun ReviewHeading(
    language: String,
    english: String,
    gujarati: String
) {
    Surface(
        color = Color(0xFFEAF0FF),
        shape = RoundedCornerShape(10.dp)
    ) {
        Text(
            if (language == "gu") gujarati else english,
            color = Blue, fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp)
        )
    }
}

@Composable
internal fun ReviewItem(
    title: String,
    value: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            title, color = Muted, fontSize = 12.sp,
            modifier = Modifier.weight(1f)
        )
        Text(
            value.ifBlank { "—" }, color = Ink,
            fontSize = 13.sp, fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(1.3f)
        )
    }
}

internal fun newCatalogOption(
    form: RegForm,
    key: String,
    language: String,
    scope: String
): NewRegistrationOption? {
    if (form.selected(key) != "Other") return null

    val primary = form.custom[key].orEmpty().trim()
    if (primary.isBlank()) return null
    val alternate = form.alternate[key].orEmpty().trim()
    val sourceLanguage = form.customLanguage[key] ?: language
    val gujarati = primary.any {
        it in '\u0A80'..'\u0AFF'
    }

    return NewRegistrationOption(
        originalText = primary,
        nameEn = if (gujarati)
            alternate.ifBlank { primary } else primary,
        nameGu = if (gujarati)
            primary else alternate.ifBlank { primary },
        sourceLanguage = sourceLanguage,
        scope = scope
    )
}

