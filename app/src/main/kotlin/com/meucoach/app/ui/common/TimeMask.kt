package com.meucoach.app.ui.common

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation

/**
 * Time input as raw digits (`HHmm`) with the colon only on screen.
 *
 * Keeping the separator out of the field value lets backspace and the caret
 * follow the digits naturally. Forms store four digits; [format] is display.
 */
internal object TimeMask {
    const val MAX_DIGITS = 4

    fun digits(input: String): String = input.filter { it.isDigit() }.take(MAX_DIGITS)

    fun format(digits: String): String = buildString {
        digits.take(MAX_DIGITS).forEachIndexed { index, char ->
            if (index == 2) append(':')
            append(char)
        }
    }

    fun originalToTransformed(offset: Int): Int = if (offset <= 2) offset else offset + 1

    fun transformedToOriginal(offset: Int): Int = (offset - if (offset > 2) 1 else 0).coerceAtLeast(0)
}

internal val TimeVisualTransformation = VisualTransformation { annotated ->
    val raw = annotated.text
    val digits = TimeMask.digits(raw)
    val formatted = AnnotatedString(TimeMask.format(digits))
    TransformedText(
        formatted,
        object : OffsetMapping {
            override fun originalToTransformed(offset: Int): Int {
                val digitsBefore = digitsBeforeOffset(raw, offset)
                return TimeMask.originalToTransformed(digitsBefore).coerceAtMost(formatted.length)
            }

            override fun transformedToOriginal(offset: Int): Int {
                val digitOffset = TimeMask.transformedToOriginal(offset).coerceIn(0, digits.length)
                if (raw.length == digits.length) return digitOffset
                return raw.indexOfNthDigit(digitOffset)
            }
        },
    )
}
