package io.github.xororz.localdream.ui.components.prompttag

import io.github.xororz.localdream.data.TagMatchType
import io.github.xororz.localdream.data.TagSuggestion
import java.util.Locale
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

class PromptTagSuggestionTextTest {
    private lateinit var originalLocale: Locale

    @Before
    fun setUp() {
        originalLocale = Locale.getDefault()
        Locale.setDefault(Locale.US)
    }

    @After
    fun tearDown() {
        Locale.setDefault(originalLocale)
    }

    private fun suggestion(primary: String, matchType: TagMatchType) = TagSuggestion(
        replacementTag = primary,
        primaryText = primary,
        secondaryText = null,
        matchType = matchType,
        category = 0,
        postCount = 0,
        score = 0,
    )

    @Test
    fun displayPrimaryText_keepsEmbeddingTextVerbatim() {
        assertEquals("blue hair", displayPrimaryText(suggestion("blue hair", TagMatchType.Embedding)))
    }

    @Test
    fun displayPrimaryText_convertsUnderscoresForNonEmbeddingMatches() {
        assertEquals("blue hair", displayPrimaryText(suggestion("blue_hair", TagMatchType.Prefix)))
        assertEquals("blue hair", displayPrimaryText(suggestion("blue_hair", TagMatchType.Alias)))
        assertEquals("blue_hair", displayPrimaryText(suggestion("blue\\_hair", TagMatchType.Translation)))
    }

    @Test
    fun formatPostCount_bucketsByMagnitude() {
        assertEquals("0", formatPostCount(0))
        assertEquals("999", formatPostCount(999))
        assertEquals("1.0k", formatPostCount(1_000))
        assertEquals("1.2k", formatPostCount(1_200))
        assertEquals("9.4k", formatPostCount(9_400))
        assertEquals("10k", formatPostCount(10_000))
        assertEquals("999k", formatPostCount(999_999))
        assertEquals("1.0M", formatPostCount(1_000_000))
        assertEquals("2.5M", formatPostCount(2_500_000))
    }
}
