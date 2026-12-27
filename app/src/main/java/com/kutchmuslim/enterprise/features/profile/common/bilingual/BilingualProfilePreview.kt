package com.kutchmuslim.enterprise.features.profile

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.kutchmuslim.enterprise.core.common.bilingual.BilingualText

/** Standalone Compose previews; no Firebase, backend state or network access. */
@Preview(name = "Profile bilingual — English entry", showBackground = true)
@Composable
internal fun ProfileBilingualEnglishPreview() {
    var value by remember { mutableStateOf("Javed Saiyad") }
    var draft by remember { mutableStateOf(BilingualText.fromInput(value).withSuggestion("જાવેદ સૈયદ")) }
    Surface(color = Bg) {
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            BilingualProfileInput(
                label = "Name", value = value, text = draft, language = "en",
                multiline = false, maxLength = 100,
                onOriginalChanged = { value = it; draft = BilingualText.fromInput(it) },
                onCounterpartChanged = { draft = draft.withManualCounterpart(it) }
            )
        }
    }
}

@Preview(name = "Profile bilingual — Gujarati entry", showBackground = true)
@Composable
internal fun ProfileBilingualGujaratiPreview() {
    var value by remember { mutableStateOf("મારો પરિચય") }
    var draft by remember { mutableStateOf(BilingualText.fromInput(value).withSuggestion("About me")) }
    Surface(color = Bg) {
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            BilingualProfileInput(
                label = "મારો પરિચય", value = value, text = draft, language = "gu",
                multiline = true, maxLength = 500,
                onOriginalChanged = { value = it; draft = BilingualText.fromInput(it) },
                onCounterpartChanged = { draft = draft.withManualCounterpart(it) }
            )
        }
    }
}
