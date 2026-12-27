
package com.kutchmuslim.enterprise.core.designsystem

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightColors = lightColorScheme(
    primary = Color(0xFF2456A6),
    onPrimary = Color.White,
    secondary = Color(0xFF58677D),
    background = Color(0xFFF8FAFC),
    onBackground = Color(0xFF172033),
    surface = Color.White,
    onSurface = Color(0xFF172033)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFA9C7FF),
    onPrimary = Color(0xFF102F60),
    secondary = Color(0xFFBCC8DD),
    background = Color(0xFF111827),
    onBackground = Color(0xFFF1F5F9),
    surface = Color(0xFF1F2937),
    onSurface = Color(0xFFF1F5F9)
)

@Composable
fun KutchTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        content = content
    )
}
