package io.github.xororz.localdream.ui.components.prompttag

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.withStyle

// Grey out the portion of the prompt past the CLIP token limit. The offset
// is a UTF-16 index from the backend; it may lag the latest keystroke, so
// the transformation clamps it to the current text length.
internal fun buildOverflowStyledText(
    text: AnnotatedString,
    overflowOffset: Int,
    overflowColor: Color,
): AnnotatedString? {
    if (overflowOffset !in 0 until text.length) return null
    return buildAnnotatedString {
        append(text.subSequence(0, overflowOffset))
        withStyle(SpanStyle(color = overflowColor)) {
            append(text.subSequence(overflowOffset, text.length))
        }
    }
}

internal fun overflowVisualTransformation(overflowOffset: Int, overflowColor: Color): VisualTransformation = VisualTransformation { text ->
    val styled = buildOverflowStyledText(text, overflowOffset, overflowColor)
    TransformedText(styled ?: text, OffsetMapping.Identity)
}
