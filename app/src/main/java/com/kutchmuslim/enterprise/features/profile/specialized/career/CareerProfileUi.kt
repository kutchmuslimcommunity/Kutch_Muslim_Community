package com.kutchmuslim.enterprise.features.profile

import androidx.compose.runtime.Composable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

@Composable
internal fun MemberProfileController.CareerProfileUi(onBrowse: ((String) -> Unit)?) {
    MaterialTheme(colorScheme = lightColorScheme(
        primary = Blue, onPrimary = White, surface = White, onSurface = Color(0xFF111827),
        onSurfaceVariant = Color(0xFF1F2937), background = Bg, onBackground = Color(0xFF111827),
        outline = Color(0xFF9CA3AF), error = Color(0xFFDC2626)
    )) { SpecializedProfilePageUi("career") { } }
}
