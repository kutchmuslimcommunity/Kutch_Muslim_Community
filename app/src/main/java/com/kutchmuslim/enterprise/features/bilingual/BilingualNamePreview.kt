package com.kutchmuslim.enterprise.features.bilingual

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.kutchmuslim.enterprise.core.common.bilingual.BilingualText

/** Safe design previews: no account, network, repository or live member data. */
@Composable
@Preview(name = "Bilingual name — English entry", showBackground = true, widthDp = 360)
private fun EnglishToGujaratiPreview() {
    MaterialTheme {
        Column(Modifier.padding(14.dp)) {
            BilingualNameInput(
                label = "First Name",
                value = "Javed",
                draft = BilingualText.fromInput("Javed").withSuggestion("જાવેદ"),
                language = "en",
                onOriginalChanged = {},
                onCounterpartChanged = {}
            )
        }
    }
}

@Composable
@Preview(name = "Bilingual name — Gujarati entry", showBackground = true, widthDp = 360)
private fun GujaratiToEnglishPreview() {
    MaterialTheme {
        Column(Modifier.padding(14.dp)) {
            BilingualNameInput(
                label = "નામ",
                value = "ભુજ",
                draft = BilingualText.fromInput("ભુજ").withSuggestion("Bhuj"),
                language = "gu",
                onOriginalChanged = {},
                onCounterpartChanged = {}
            )
        }
    }
}
