package io.github.xororz.localdream.data.tags

import io.github.xororz.localdream.data.TagMatchType
import io.github.xororz.localdream.data.TagSuggestion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TagPromptEditorTest {
    private fun suggestion(
        replacementTag: String,
        matchType: TagMatchType = TagMatchType.Prefix,
    ) = TagSuggestion(
        replacementTag = replacementTag,
        primaryText = replacementTag,
        secondaryText = null,
        matchType = matchType,
        category = 0,
        postCount = 0,
        score = 0,
    )

    @Test
    fun extractActiveTag_findsCommaDelimitedTokenUpToCaret() {
        val context = TagPromptEditor.extractActiveTag("masterpiece, blue_archive", 17)

        assertEquals("blue", context?.token)
        assertEquals(13, context?.trimmedStart)
        assertEquals(17, context?.trimmedEnd)
        assertEquals(25, context?.segmentEnd)
    }

    @Test
    fun extractActiveTag_trimsLeadingAndTrailingWhitespaceAndRejectsEmptySelections() {
        val leading = TagPromptEditor.extractActiveTag("  alpha, beta", 7)
        assertEquals("alpha", leading?.token)
        assertEquals(2, leading?.trimmedStart)
        assertEquals(7, leading?.trimmedEnd)
        assertEquals(7, leading?.segmentEnd)

        val trailing = TagPromptEditor.extractActiveTag("alpha  , beta", 7)
        assertEquals("alpha", trailing?.token)
        assertEquals(0, trailing?.trimmedStart)
        assertEquals(7, trailing?.trimmedEnd)

        assertNull(TagPromptEditor.extractActiveTag("alpha", 0))
        assertNull(TagPromptEditor.extractActiveTag("alpha", -1))
        assertNull(TagPromptEditor.extractActiveTag("alpha", 6))
        assertNull(TagPromptEditor.extractActiveTag("a,   ", 5))
        assertNull(TagPromptEditor.extractActiveTag("", 0))
    }

    @Test
    fun applySuggestion_replacesActiveSegmentEscapesTagAndKeepsComma() {
        val result = TagPromptEditor.applySuggestion(
            "blue, mast, tag",
            10,
            suggestion("masterpiece_(art)"),
        )

        val expected = "blue, masterpiece \\(art\\), tag"
        assertEquals(expected, result.first)
        assertEquals("blue, masterpiece \\(art\\)".length, result.second)
        assertEquals(expected.indexOf(", tag"), result.second)
    }

    @Test
    fun applySuggestion_appendsSeparatorAtEndAndLeavesEmbeddingsVerbatim() {
        val appended = TagPromptEditor.applySuggestion("mast", 4, suggestion("masterpiece_(art)"))
        assertEquals("masterpiece \\(art\\), ", appended.first)
        assertEquals(appended.first.length, appended.second)

        val embedded = TagPromptEditor.applySuggestion(
            "foo, emb",
            8,
            suggestion("my_embed_(v1)", TagMatchType.Embedding),
        )
        assertEquals("foo, my_embed_(v1), ", embedded.first)
        assertEquals(embedded.first.length, embedded.second)

        assertEquals("" to 0, TagPromptEditor.applySuggestion("", 0, suggestion("cat")))
    }

    @Test
    fun parseWeightedTag_handlesShorthandExplicitAndEscapedParentheses() {
        assertEquals("masterpiece" to 1.0, TagPromptEditor.parseWeightedTag("  masterpiece  "))
        assertEquals("masterpiece" to 1.1, TagPromptEditor.parseWeightedTag("(masterpiece)"))
        assertEquals("masterpiece" to 1.2, TagPromptEditor.parseWeightedTag("((masterpiece))"))
        assertEquals("masterpiece" to 0.9, TagPromptEditor.parseWeightedTag("[masterpiece]"))
        assertEquals("masterpiece" to 0.8, TagPromptEditor.parseWeightedTag("[[masterpiece]]"))
        assertEquals("masterpiece" to 1.5, TagPromptEditor.parseWeightedTag("(masterpiece:1.5)"))
        assertEquals("masterpiece" to 1.6, TagPromptEditor.parseWeightedTag("((masterpiece:1.5))"))
        assertEquals("masterpiece" to 0.9, TagPromptEditor.parseWeightedTag("[(masterpiece:1.0)]"))
        assertEquals("masterpiece" to -0.5, TagPromptEditor.parseWeightedTag("(masterpiece:-0.5)"))
        assertEquals(
            "tag \\(art\\)" to 1.1,
            TagPromptEditor.parseWeightedTag("(tag \\(art\\))"),
        )
        assertEquals(
            "\\(masterpiece\\)" to 1.0,
            TagPromptEditor.parseWeightedTag("\\(masterpiece\\)"),
        )
    }

    @Test
    fun adjustActiveTagWeight_normalizesShorthandAndDropsWrapperAtOne() {
        val bareToExplicit = TagPromptEditor.adjustActiveTagWeight("masterpiece", 4, 0.1)
        assertEquals("(masterpiece:1.1)" to 17, bareToExplicit)

        val shorthand = TagPromptEditor.adjustActiveTagWeight("(masterpiece)", 5, 0.1)
        assertEquals("(masterpiece:1.2)" to 17, shorthand)

        val nestedBrackets = TagPromptEditor.adjustActiveTagWeight("[[masterpiece]]", 5, 0.1)
        assertEquals("(masterpiece:0.9)" to 17, nestedBrackets)

        val decrementedToNeutral = TagPromptEditor.adjustActiveTagWeight("(masterpiece:1.1)", 3, -0.1)
        assertEquals("masterpiece" to 11, decrementedToNeutral)

        val withSuffix = TagPromptEditor.adjustActiveTagWeight("(masterpiece:1.1), cat", 3, -0.1)
        assertEquals("masterpiece, cat" to 11, withSuffix)
    }

    @Test
    fun adjustActiveTagWeight_keepsCaretRelativeToTagOrLaterSlotAndFallsBackToPreviousTag() {
        val caretAfterTag = TagPromptEditor.adjustActiveTagWeight("masterpiece  , cat", 12, 0.1)
        assertEquals("(masterpiece:1.1)  , cat" to 18, caretAfterTag)

        val caretInEmptySlot = TagPromptEditor.adjustActiveTagWeight("masterpiece, ", 13, 0.1)
        assertEquals("(masterpiece:1.1), " to 19, caretInEmptySlot)

        assertNull(TagPromptEditor.adjustActiveTagWeight("", 0, 0.1))
        assertNull(TagPromptEditor.adjustActiveTagWeight(" , ", 1, 0.1))
        assertNull(TagPromptEditor.adjustActiveTagWeight("tag", 4, 0.1))
    }

    @Test
    fun clearActiveTag_removesWholeTagWithOneAdjacentCommaAndMovesCaret() {
        assertEquals("alpha, gamma" to 5, TagPromptEditor.clearActiveTag("alpha, beta, gamma", 8))
        assertEquals("beta" to 0, TagPromptEditor.clearActiveTag("alpha, beta", 2))
        assertEquals("alpha" to 5, TagPromptEditor.clearActiveTag("alpha, beta", 9))
        assertEquals("" to 0, TagPromptEditor.clearActiveTag("alpha", 3))
        assertEquals("a, c" to 1, TagPromptEditor.clearActiveTag("a,  beta , c", 6))
    }

    @Test
    fun clearActiveTag_collapsesEmptySlotsWithoutDeletingPreviousTag() {
        assertEquals("alpha, beta" to 11, TagPromptEditor.clearActiveTag("alpha, beta, ", 13))
        assertEquals("alpha" to 5, TagPromptEditor.clearActiveTag("alpha, ", 7))
        assertEquals("alpha, beta" to 5, TagPromptEditor.clearActiveTag("alpha, , beta", 6))
        assertEquals("alpha" to 0, TagPromptEditor.clearActiveTag(", alpha", 0))

        assertNull(TagPromptEditor.clearActiveTag("alpha", -1))
        assertNull(TagPromptEditor.clearActiveTag("alpha", 6))
        assertNull(TagPromptEditor.clearActiveTag("   ", 1))
        assertNull(TagPromptEditor.clearActiveTag("", 0))
    }

    @Test
    fun appendTagAfterActive_insertsSlotAtSegmentEndAndUpdatesCaret() {
        assertEquals("beta, " to 6, TagPromptEditor.appendTagAfterActive("beta", 2))
        assertEquals(
            "alpha, beta, , gamma" to 13,
            TagPromptEditor.appendTagAfterActive("alpha, beta, gamma", 8),
        )
        assertNull(TagPromptEditor.appendTagAfterActive("alpha,   ", 8))
        assertNull(TagPromptEditor.appendTagAfterActive("", 0))
    }
}
