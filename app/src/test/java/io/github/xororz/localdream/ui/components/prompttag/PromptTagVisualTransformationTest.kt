package io.github.xororz.localdream.ui.components.prompttag

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.OffsetMapping
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

class PromptTagVisualTransformationTest {
    private val overflowColor = Color(0xFF123456)

    @Test
    fun buildOverflowStyledText_stylesSuffixFromOverflowOffset() {
        val styled = buildOverflowStyledText(AnnotatedString("abcdef"), 3, overflowColor)!!
        assertEquals("abcdef", styled.text)
        assertEquals(1, styled.spanStyles.size)
        val span = styled.spanStyles.single()
        assertEquals(3, span.start)
        assertEquals(6, span.end)
        assertEquals(overflowColor, span.item.color)
    }

    @Test
    fun buildOverflowStyledText_returnsNullWhenNoOverflow() {
        assertNull(buildOverflowStyledText(AnnotatedString("abc"), -1, overflowColor))
        assertNull(buildOverflowStyledText(AnnotatedString("abc"), 3, overflowColor))
        assertNull(buildOverflowStyledText(AnnotatedString("abc"), 10, overflowColor))
        assertNull(buildOverflowStyledText(AnnotatedString(""), 0, overflowColor))
    }

    @Test
    fun overflowVisualTransformation_keepsIdentityMappingAndOriginalTextWhenNoOverflow() {
        val text = AnnotatedString("abc")
        val result = overflowVisualTransformation(-1, overflowColor).filter(text)
        assertSame(text, result.text)
        assertEquals(OffsetMapping.Identity, result.offsetMapping)
    }

    @Test
    fun overflowVisualTransformation_stylesTextPastOffset() {
        val result = overflowVisualTransformation(1, overflowColor).filter(AnnotatedString("abc"))
        assertEquals("abc", result.text.text)
        val span = result.text.spanStyles.single()
        assertEquals(1, span.start)
        assertEquals(3, span.end)
        assertEquals(overflowColor, span.item.color)
        assertEquals(OffsetMapping.Identity, result.offsetMapping)
    }
}
