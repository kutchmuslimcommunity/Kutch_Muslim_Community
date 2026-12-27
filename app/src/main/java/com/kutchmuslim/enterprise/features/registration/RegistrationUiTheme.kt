package com.kutchmuslim.enterprise.features.registration

import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color

/** Registration-only design tokens (UI layer). */
internal val Blue = Color(0xFF3F51B5)
internal val Ink = Color(0xFF080808)
internal val Muted = Color(0xFF222222)
internal val CanvasBg = Color(0xFFF2F6FF)
internal val Border = Color(0xFFDDE3F2)
internal val ErrorRed = Color(0xFF7B1113)
internal val White = Color.White
internal val Green = Color(0xFF176A4C)

internal val InvalidLabels = compositionLocalOf {
    emptySet<String>()
}


