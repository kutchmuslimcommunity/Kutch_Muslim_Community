package com.kutchmuslim.enterprise.features.profile

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.*

internal class DateMask : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val digits = text.text.filter {
            it in '0'..'9'
        }.take(8)

        val mapping = object : OffsetMapping {
            override fun originalToTransformed(offset: Int): Int {
                val pos = offset.coerceIn(0, digits.length)
                return when {
                    pos <= 2 -> pos
                    pos <= 4 -> pos + 1
                    else -> pos + 2
                }.coerceAtMost(dateFromDigits(digits).length)
            }

            override fun transformedToOriginal(offset: Int): Int =
                when {
                    offset <= 2 -> offset
                    offset <= 5 -> offset - 1
                    else -> offset - 2
                }.coerceIn(0, digits.length)
        }

        return TransformedText(
            AnnotatedString(dateFromDigits(digits)),
            mapping
        )
    }
}
