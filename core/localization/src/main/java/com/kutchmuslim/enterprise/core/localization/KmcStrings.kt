package com.kutchmuslim.enterprise.core.localization

import android.content.res.Configuration
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import java.util.Locale

// Shared language state for every Compose screen.
val LocalKmcLanguage = compositionLocalOf { "en" }

@Composable
fun kmcStringResource(
    @StringRes id: Int,
    vararg formatArgs: Any
): String {

    val context = LocalContext.current
    val languageTag = LocalKmcLanguage.current

    // Recreate only a lightweight resource context,
    // never the Android Activity.
    val localizedContext = remember(context, languageTag) {

        val configuration = Configuration(
            context.resources.configuration
        )

        configuration.setLocale(
            Locale.forLanguageTag(languageTag + "-u-nu-latn")
        )

        context.createConfigurationContext(configuration)
    }

    return if (formatArgs.isEmpty()) {
        localizedContext.getString(id)
    } else {
        localizedContext.getString(id, *formatArgs)
    }
}