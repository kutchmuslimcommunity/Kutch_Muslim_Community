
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


@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun RegSelect(
    label: String,
    items: List<RegOption>,
    selectedId: String,
    language: String,
    onChange: (String) -> Unit
) {
    val invalid = label in InvalidLabels.current
    var expanded by remember { mutableStateOf(false) }
    var search by remember { mutableStateOf("") }

    val selected = items.firstOrNull {
        it.id == selectedId
    }
    val visible = items.filter {
        search.isBlank() ||
                it.en.contains(search, true) ||
                it.gu.contains(search, true) ||
                it.id.contains(search, true)
    }.take(75)

    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = {
            expanded = !expanded
            if (!expanded) search = ""
        }
    ) {
        OutlinedTextField(
            value = selected?.label(language).orEmpty(),
            onValueChange = {},
            readOnly = true,
            isError = invalid,
            singleLine = true,
            label = {
                Text(
                    label,
                    fontWeight = FontWeight.Medium,
                    color = if (invalid) ErrorRed else Ink
                )
            },
            placeholder = {
                Text(
                    kmcStringResource(
                        LR.string.kmc_reg_choose
                    ),
                    color = Muted
                )
            },
            trailingIcon = {
                ExposedDropdownMenuDefaults.TrailingIcon(
                    expanded = expanded
                )
            },
            modifier = Modifier
                .fillMaxWidth()
                .menuAnchor(
                    ExposedDropdownMenuAnchorType.PrimaryNotEditable
                ),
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

        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = {
                expanded = false
                search = ""
            },
            modifier = Modifier
                .heightIn(max = 360.dp)
                .background(White)
        ) {
            if (items.size > 12) {
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    label = {
                        Text(
                            kmcStringResource(
                                LR.string.kmc_reg_search
                            ),
                            color = Ink
                        )
                    },
                    textStyle = TextStyle(color = Ink),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(8.dp)
                )
            }
            if (visible.isEmpty()) {
                DropdownMenuItem(
                    text = {
                        Text(
                            kmcStringResource(
                                LR.string.kmc_reg_no_match
                            ),
                            color = Muted
                        )
                    },
                    onClick = { expanded = false }
                )
            }
            visible.forEach { item ->
                DropdownMenuItem(
                    text = {
                        Text(
                            item.label(language),
                            color = Ink,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    onClick = {
                        onChange(item.id)
                        expanded = false
                        search = ""
                    }
                )
            }
        }
    }
}

@Composable
internal fun RegOther(
    form: RegForm,
    key: String,
    language: String,
    options: List<RegOption>
) {
    if (form.selected(key) != "Other") return

    val original = form.custom[key].orEmpty()
    RegInput(
        label = kmcStringResource(LR.string.kmc_reg_other),
        value = original,
        onChange = { entered ->
            val previous = form.custom[key].orEmpty()
            val existing = form.alternate[key].orEmpty()
            if (
                existing.isBlank() ||
                existing == BilingualNameSuggestion.guess(previous)
            ) {
                form.alternate[key] =
                    BilingualNameSuggestion.guess(entered)
            }
            form.custom[key] = entered
            if (entered.isNotBlank() &&
                key !in form.customLanguage
            ) {
                form.customLanguage[key] = language
            }
        }
    )
    RegInput(
        label = kmcStringResource(LR.string.kmc_reg_other_alt),
        value = form.alternate[key].orEmpty(),
        onChange = { form.alternate[key] = it }
    )

    val match = options.firstOrNull {
        it.id != "Other" && (
                RegistrationCatalog.normalized(it.en) ==
                        RegistrationCatalog.normalized(original) ||
                        RegistrationCatalog.normalized(it.gu) ==
                        RegistrationCatalog.normalized(original) ||
                        (key == "samaj" && it.en == "Kumbhar" &&
                                RegistrationCatalog.normalized(original) in
                                setOf("kumbar", "kumbhar", "કુંભાર"))
                )
    }
    Text(
        if (match != null && original.isNotBlank()) {
            kmcStringResource(
                LR.string.kmc_reg_other_match,
                match.label(language)
            )
        } else {
            kmcStringResource(LR.string.kmc_reg_other_note)
        },
        color = Muted, fontSize = 12.sp
    )
}

