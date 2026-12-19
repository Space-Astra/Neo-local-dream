package io.github.xororz.localdream.ui.components.prompttag

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PromptTagHighlightTest {
    @Test
    fun normalizeForHighlight_lowercasesAndFoldsSeparators() {
        assertEquals("blue_hair", normalizeForHighlight("Blue Hair"))
        assertEquals("blue_hair", normalizeForHighlight("Blue-Hair"))
        assertEquals("a__b", normalizeForHighlight("A  B"))
        assertEquals("中文_tag", normalizeForHighlight("中文 Tag"))
    }

    @Test
    fun highlightRanges_returnsEmptyForNullOrBlankQuery() {
        assertTrue(highlightRanges("blue hair", null).isEmpty())
        assertTrue(highlightRanges("blue hair", "").isEmpty())
        assertTrue(highlightRanges("blue hair", "   ").isEmpty())
    }

    @Test
    fun highlightRanges_matchesNormalizedQueryAcrossSeparators() {
        // Both sides normalize to "blue_hair" / "blue_hair_girl", so the space
        // in the query matches the hyphen/underscore separator as one span.
        assertEquals(
            listOf(0..8),
            highlightRanges("Blue-Hair girl", "blue hair"),
        )
    }

    @Test
    fun highlightRanges_mergesAdjacentMatchesIntoSingleRange() {
        assertEquals(listOf(0..4), highlightRanges("underwater", "under"))
        assertEquals(listOf(0..3), highlightRanges("blue", "BLUE"))
    }

    @Test
    fun highlightRanges_keepsScatteredFuzzyMatchesSeparated() {
        // "uw" fuzzy-matches u(0), w(5) in "underwater".
        assertEquals(listOf(0..0, 5..5), highlightRanges("underwater", "uw"))
    }

    @Test
    fun highlightRanges_returnsEmptyWhenQueryDoesNotMatch() {
        assertTrue(highlightRanges("blue hair", "zzz").isEmpty())
        assertTrue(highlightRanges("", "blue").isEmpty())
    }
}
