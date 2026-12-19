package io.github.xororz.localdream.data.tags

import io.github.xororz.localdream.data.CharBitmap
import io.github.xororz.localdream.data.TagEntry
import io.github.xororz.localdream.data.normalizeQuery
import io.github.xororz.localdream.data.normalizeTranslation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class TagDictionaryIndexTest {
    private fun entry(
        english: String,
        translation: String? = null,
        aliases: List<String> = emptyList(),
    ) = TagEntry(
        english = english,
        translation = translation,
        category = 0,
        postCount = 0,
        aliases = aliases,
        normalizedEnglish = normalizeQuery(english),
        normalizedAliases = aliases.map(::normalizeQuery).filter { it.isNotEmpty() },
        normalizedTranslation = translation?.let(::normalizeTranslation),
    )

    @Test
    fun computeEnglishBitmaps_includesEnglishAndAliases() {
        val entries = listOf(
            entry("Alpha", aliases = listOf("Beta")),
            entry("Gamma"),
        )
        val bitmaps = TagIndexBuilder.computeEnglishBitmaps(entries)
        val beta = CharBitmap.of("beta")
        val gamma = CharBitmap.of("gamma")

        assertEquals(entries.size * CharBitmap.WORDS, bitmaps.size)
        assertTrue(CharBitmap.contains(bitmaps, 0, beta[0], beta[1]))
        assertFalse(CharBitmap.contains(bitmaps, 0, gamma[0], gamma[1]))
        assertTrue(CharBitmap.contains(bitmaps, CharBitmap.WORDS, gamma[0], gamma[1]))
    }

    @Test
    fun build_bucketsByHeadAndKeepsOnlyNonEmptyTranslations() {
        val entries = listOf(
            entry("Cat_Girl", translation = "猫娘", aliases = listOf("Neko")),
            entry("Dog", translation = "  "),
            entry("Alpha", aliases = listOf("Cat_Alias")),
        )

        val index = TagIndexBuilder.build(entries)

        assertSame(entries, index.entries)
        assertEquals("Cat_Girl", index.englishByHead['c']?.single()?.english)
        assertEquals("Dog", index.englishByHead['d']?.single()?.english)
        assertEquals("Alpha", index.englishByHead['a']?.single()?.english)
        assertNull(index.englishByHead['z'])

        val neko = index.aliasByHead['n']?.single()
        assertEquals("Cat_Girl", neko?.entry?.english)
        assertEquals("neko", neko?.alias)
        val catAlias = index.aliasByHead['c']?.single()
        assertEquals("Alpha", catAlias?.entry?.english)
        assertEquals("cat_alias", catAlias?.alias)

        assertEquals(listOf("Cat_Girl"), index.translationEntries.map { it.english })
        assertEquals(entries.size * CharBitmap.WORDS, index.englishBitmaps.size)
        assertEquals(CharBitmap.WORDS, index.translationBitmaps.size)

        val nekoQuery = CharBitmap.of("neko")
        assertTrue(CharBitmap.contains(index.englishBitmaps, 0, nekoQuery[0], nekoQuery[1]))
        val translationQuery = CharBitmap.of("猫娘")
        assertTrue(
            CharBitmap.contains(index.translationBitmaps, 0, translationQuery[0], translationQuery[1]),
        )
    }
}
