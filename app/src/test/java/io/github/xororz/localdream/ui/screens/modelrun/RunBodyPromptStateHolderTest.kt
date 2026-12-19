package io.github.xororz.localdream.ui.screens.modelrun

import io.github.xororz.localdream.data.TagMatchType
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RunBodyPromptStateHolderTest {
    @Test
    fun embeddingSuggestions_returnsEmptyWhenNoNamesOrBlankQuery() {
        assertTrue(buildRunBodyEmbeddingSuggestions("cat", emptyList()).isEmpty())

        val names = listOf("cat_embedding")
        assertTrue(buildRunBodyEmbeddingSuggestions("", names).isEmpty())
        assertTrue(buildRunBodyEmbeddingSuggestions("   ", names).isEmpty())
        assertTrue(buildRunBodyEmbeddingSuggestions("dog", names).isEmpty())
    }

    @Test
    fun embeddingSuggestions_ranksPrefixMatchesBeforeContainsMatchesInNameOrder() {
        val names = listOf("anime_style", "style_anime", "ANIME_extra", "unrelated")
        val result = buildRunBodyEmbeddingSuggestions("anime", names)

        assertEquals(
            listOf("anime_style", "ANIME_extra", "style_anime"),
            result.map { it.replacementTag },
        )
        assertEquals("anime_style", result[0].primaryText)
        assertEquals("ANIME_extra", result[1].primaryText)
    }

    @Test
    fun embeddingSuggestions_normalizesCaseSpacesDashesAndTrimsQuery() {
        val names = listOf("Cat Style", "cat-mix", "other_cat")

        assertEquals(
            listOf("Cat Style"),
            buildRunBodyEmbeddingSuggestions("  CAT-style ", names).map { it.replacementTag },
        )
        assertEquals(
            listOf("Cat Style", "cat-mix", "other_cat"),
            buildRunBodyEmbeddingSuggestions("cat", names).map { it.replacementTag },
        )
    }

    @Test
    fun embeddingSuggestions_respectsLimitAndMapsEmbeddingSuggestionFields() {
        val names = listOf("a1", "a2", "a3", "a4", "a5", "a6")
        val result = buildRunBodyEmbeddingSuggestions("a", names, limit = 2)

        assertEquals(listOf("a1", "a2"), result.map { it.replacementTag })
        val suggestion = result.first()
        assertEquals("a1", suggestion.replacementTag)
        assertEquals("a1", suggestion.primaryText)
        assertNull(suggestion.secondaryText)
        assertEquals(TagMatchType.Embedding, suggestion.matchType)
        assertEquals(0, suggestion.category)
        assertEquals(0, suggestion.postCount)
        assertEquals(0, suggestion.score)
        assertEquals(5, buildRunBodyEmbeddingSuggestions("a", names).size)
    }

    @Test
    fun holder_refreshesNamesOnlyWhileEitherPromptFieldIsFocused() = runBlocking {
        var loads = 0
        var names = listOf("cat_embed", "cat_style")
        val holder = RunBodyPromptStateHolder(
            loadEmbeddingNames = {
                loads += 1
                names
            },
        )

        assertTrue(holder.embeddingNames.isEmpty())
        holder.refreshEmbeddingNamesIfFocused(promptFocused = false, negativePromptFocused = false)
        assertEquals(0, loads)
        assertTrue(holder.embeddingNames.isEmpty())

        holder.refreshEmbeddingNamesIfFocused(promptFocused = true, negativePromptFocused = false)
        assertEquals(1, loads)
        assertEquals(listOf("cat_embed", "cat_style"), holder.embeddingNames)
        assertEquals(
            listOf("cat_embed"),
            holder.embeddingSuggestionsFor("cat_e").map { it.replacementTag },
        )

        holder.refreshEmbeddingNamesIfFocused(promptFocused = false, negativePromptFocused = true)
        assertEquals(2, loads)

        names = listOf("cat_new")
        holder.refreshEmbeddingNamesIfFocused(promptFocused = false, negativePromptFocused = true)
        assertEquals(3, loads)
        assertEquals(listOf("cat_new"), holder.embeddingNames)
        assertEquals(
            listOf("cat_new"),
            holder.embeddingSuggestionsFor("cat_n").map { it.replacementTag },
        )
    }

    @Test
    fun holder_loadsOnceWhenBothFieldsFocusedAndSupportsManualSnapshot() = runBlocking {
        var loads = 0
        val holder = RunBodyPromptStateHolder(
            loadEmbeddingNames = {
                loads += 1
                emptyList()
            },
        )

        holder.refreshEmbeddingNamesIfFocused(promptFocused = true, negativePromptFocused = true)
        assertEquals(1, loads)

        holder.onEmbeddingNamesLoaded(listOf("manual_name"))
        assertEquals(listOf("manual_name"), holder.embeddingNames)
        assertEquals(
            listOf("manual_name"),
            holder.embeddingSuggestionsFor("man", limit = 1).map { it.replacementTag },
        )
    }
}
