package com.kutchmuslim.enterprise.features.profile

import androidx.compose.runtime.Composable
import com.kutchmuslim.enterprise.core.common.bilingual.BilingualText
import com.kutchmuslim.enterprise.features.registration.RegOption

/** Presentation only. The coordinator owns validation, draft state and persistence. */
@Composable
internal fun MainProfileTextFieldUi(
    key: String,
    title: String,
    value: String,
    editing: Boolean,
    language: String,
    profile: Map<String, Any?>,
    bilingualText: BilingualText?,
    numeric: Boolean,
    multiline: Boolean,
    limit: Int,
    onChange: (String) -> Unit,
    onCounterpartChange: (String) -> Unit
) {
    val spec = ProfileBilingualFields.mainSpec(key)
    when {
        editing && spec != null -> BilingualProfileInput(
            label = title, value = value,
            text = bilingualText ?: BilingualText.fromInput(value),
            language = language, multiline = multiline,
            maxLength = minOf(limit, spec.second),
            onOriginalChanged = onChange,
            onCounterpartChanged = onCounterpartChange
        )
        editing -> EditField(
            label = title, value = value, onChange = onChange,
            numeric = numeric, multiline = multiline, limit = limit
        )
        else -> MainProfileReadLine(
            title,
            if (spec == null) value
            else BilingualText.fromDocument(profile, key).display(language)
        )
    }
}

/** Dropdown and Other-field presentation share the existing standard Profile components. */
@Composable
internal fun MainProfileSelectFieldUi(
    title: String,
    otherTitle: String,
    selected: String,
    customOther: String,
    editing: Boolean,
    language: String,
    allowed: List<RegOption>,
    onSelected: (String) -> Unit,
    onCustomOther: (String) -> Unit
) {
    if (editing) {
        SelectField(title, selected, allowed, language, onSelected)
        if (selected == "Other") {
            EditField(otherTitle, customOther, onCustomOther)
        }
    } else {
        val displayed = allowed.firstOrNull { it.id == selected || it.en == selected }
            ?.label(language) ?: selected
        MainProfileReadLine(title, displayed)
    }
}
