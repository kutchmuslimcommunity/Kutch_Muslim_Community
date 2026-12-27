package com.kutchmuslim.enterprise.features.registration

import android.content.res.Configuration
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.tooling.preview.Preview
import com.kutchmuslim.enterprise.core.localization.LocalKmcLanguage
import java.util.Locale

@Preview(name = "Registration • English", showBackground = true, widthDp = 360, heightDp = 720)
@Composable
private fun RegistrationEnglishPreview() = RegistrationPreview("en")

@Preview(name = "Registration • Gujarati", showBackground = true, widthDp = 360, heightDp = 720)
@Composable
private fun RegistrationGujaratiPreview() = RegistrationPreview("gu")

@Composable
private fun RegistrationPreview(language: String) {
    val context = LocalContext.current
    val localized = remember(context, language) {
        context.createConfigurationContext(
            Configuration(context.resources.configuration).apply {
                setLocale(Locale.forLanguageTag(language + "-u-nu-latn"))
            }
        )
    }
    val form = remember { RegForm() }
    val state = rememberRegistrationScreenState()
    val options: (String, String) -> List<RegOption> = { key, taluka ->
        RegistrationCatalog.category(key, taluka)
    }
    CompositionLocalProvider(LocalKmcLanguage provides language) {
        RegistrationUi(
            form = form,
            state = state,
            language = language,
            age = ageFromDob(form.dob),
            scroll = rememberScrollState(),
            keyboardOpen = false,
            localizedContext = localized,
            invalid = emptySet(),
            actions = RegistrationUiActions(
                onBack = {},
                onRegistered = {},
                onLanguageChange = {},
                onChoosePhoto = {},
                onCapturePhoto = {},
                onFetchRelative = { _, _ -> },
                onFetchDependent = { _, _ -> },
                onDependentRelationChanged = { _, _ -> },
                onDependentIdChanged = { _, _ -> },
                onSubmit = {},
                onFlash = { _, _ -> },
                options = options,
                displayChoice = { key, taluka ->
                    options(key, taluka).firstOrNull {
                        it.id == form.selected(key)
                    }?.label(language) ?: form.selected(key)
                },
                onBilingualTextChanged = { key, value ->
                    when (key) {
                        "name" -> form.name = value
                        "surname" -> form.surname = value
                        "fatherName" -> form.fatherName = value
                        "fatherSurname" -> form.fatherSurname = value
                        "motherName" -> form.motherName = value
                        "husbandName" -> form.husbandName = value
                        "husbandSurname" -> form.husbandSurname = value
                        "brotherName" -> form.brotherName = value
                    }
                },
                onBilingualCounterpartChanged = { _, _ -> }
            )
        )
    }
}
