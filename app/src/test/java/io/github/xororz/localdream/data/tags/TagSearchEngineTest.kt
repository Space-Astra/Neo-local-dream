package io.github.xororz.localdream.data.tags

import io.github.xororz.localdream.data.FuzzyMatcher
import io.github.xororz.localdream.data.TagEntry
import io.github.xororz.localdream.data.TagMatchType
import io.github.xororz.localdream.data.normalizeQuery
import io.github.xororz.localdream.data.normalizeTranslation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TagSearchEngineTest {
    private fun entry(
        english: String,
        translation: String? = null,
        category: Int = 0,
        postCount: Int = 0,
        aliases: List<String> = emptyList(),
    ) = TagEntry(
        english = english,
        translation = translation,
        category = category,
        postCount = postCount,
        aliases = aliases,
        normalizedEnglish = normalizeQuery(english),
        normalizedAliases = aliases.map(::normalizeQuery).filter { it.isNotEmpty() },
        normalizedTranslation = translation?.let(::normalizeTranslation),
    )

    private fun indexOf(vararg entries: TagEntry): TagDictionaryIndex = TagIndexBuilder.build(entries.toList())

    @Test
    fun suggestByEnglish_matchesEnglishNameAsPrefixAndFormatsSuggestion() {
        val index = indexOf(
            entry("masterpiece", translation = "杰作", category = 1, postCount = 12000),
        )

        val results = TagSearchEngine.suggestByEnglish(index, "mast", 12)

        assertEquals(1, results.size)
        val suggestion = results.single()
        assertEquals("masterpiece", suggestion.replacementTag)
        assertEquals("masterpiece", suggestion.primaryText)
        assertEquals("杰作", suggestion.secondaryText)
        assertEquals(TagMatchType.Prefix, suggestion.matchType)
        assertEquals(1, suggestion.category)
        assertEquals(12000, suggestion.postCount)
        assertEquals(
            FuzzyMatcher.score("mast".toCharArray(), "masterpiece") + TagSearchEngine.popularityBonus(12000),
            suggestion.score,
        )
    }

    @Test
    fun suggestByEnglish_matchesNormalizedAliasAndPrefersEnglishOnTie() {
        val aliasIndex = indexOf(
            entry("aqua", translation = "阿库娅", aliases = listOf("Aqua-Konosuba")),
        )
        val aliasResult = TagSearchEngine.suggestByEnglish(aliasIndex, "konosuba", 12).single()
        assertEquals("aqua", aliasResult.replacementTag)
        assertEquals("aqua", aliasResult.primaryText)
        assertEquals("aqua konosuba", aliasResult.secondaryText)
        assertEquals(TagMatchType.Alias, aliasResult.matchType)
        assertEquals(
            FuzzyMatcher.score("konosuba".toCharArray(), "aqua_konosuba"),
            aliasResult.score,
        )

        val tieIndex = indexOf(
            entry("alpha", translation = "甲", aliases = listOf("alpha")),
        )
        val tieResult = TagSearchEngine.suggestByEnglish(tieIndex, "alp", 12).single()
        assertEquals(TagMatchType.Prefix, tieResult.matchType)
        assertEquals("甲", tieResult.secondaryText)
    }

    @Test
    fun suggestByEnglish_ordersByScoreThenPopularityAndRespectsLimit() {
        val index = indexOf(
            entry("masterpiece", postCount = 10),
            entry("master", postCount = 10000),
            entry("mast", postCount = 1000),
        )

        val results = TagSearchEngine.suggestByEnglish(index, "mast", 12)
        val limited = TagSearchEngine.suggestByEnglish(index, "mast", 1)

        assertEquals(listOf("master", "mast", "masterpiece"), results.map { it.replacementTag })
        assertTrue(results[0].score > results[1].score)
        assertTrue(results[1].score > results[2].score)
        assertEquals(listOf("master"), limited.map { it.replacementTag })
    }

    @Test
    fun suggestByEnglish_returnsEmptyForBlankQueryOrNonPositiveLimit() {
        val index = indexOf(entry("masterpiece", translation = "杰作"))

        assertTrue(TagSearchEngine.suggestByEnglish(index, "", 12).isEmpty())
        assertTrue(TagSearchEngine.suggestByEnglish(index, "mast", 0).isEmpty())
        assertTrue(TagSearchEngine.suggestByEnglish(index, "mast", -3).isEmpty())
        assertTrue(TagSearchEngine.suggestByEnglish(index, "不存在", 12).isEmpty())
    }

    @Test
    fun suggestByTranslation_matchesNormalizedTranslationsAndOrdersByPopularity() {
        val index = indexOf(
            entry("cat_ear", translation = "猫耳", category = 2, postCount = 100),
            entry("cat_girl", translation = " 猫 娘 ", category = 3, postCount = 1000),
            entry("dog", translation = null),
        )

        val results = TagSearchEngine.suggestByTranslation(index, "猫", 12)
        val limited = TagSearchEngine.suggestByTranslation(index, "猫", 1)

        assertEquals(listOf("cat_girl", "cat_ear"), results.map { it.replacementTag })
        val first = results[0]
        assertEquals("cat_girl", first.primaryText)
        assertEquals(" 猫 娘 ", first.secondaryText)
        assertEquals(TagMatchType.Translation, first.matchType)
        assertEquals(3, first.category)
        assertEquals(1000, first.postCount)
        assertEquals(
            FuzzyMatcher.score("猫".toCharArray(), "猫娘") + TagSearchEngine.popularityBonus(1000),
            first.score,
        )
        assertEquals(16 + 9, first.score)
        assertEquals(16 + 4, results[1].score)
        assertEquals(listOf("cat_girl"), limited.map { it.replacementTag })
    }

    @Test
    fun suggestByTranslation_returnsEmptyForBlankQueryNonPositiveLimitOrNoMatch() {
        val index = indexOf(entry("cat", translation = "猫"))

        assertTrue(TagSearchEngine.suggestByTranslation(index, "", 12).isEmpty())
        assertTrue(TagSearchEngine.suggestByTranslation(index, "猫", 0).isEmpty())
        assertTrue(TagSearchEngine.suggestByTranslation(index, "猫", -1).isEmpty())
        assertTrue(TagSearchEngine.suggestByTranslation(index, "狗", 12).isEmpty())
    }

    @Test
    fun suggestByEnglish_appendsDamerauCorrectionWhenFuzzyHasNoHit() {
        val index = indexOf(
            entry("cat", translation = "猫", category = 7, postCount = 100),
        )

        val results = TagSearchEngine.suggestByEnglish(index, "cta", 12)

        assertEquals(1, results.size)
        val correction = results.single()
        assertEquals("cat", correction.replacementTag)
        assertEquals("cat", correction.primaryText)
        assertEquals("猫", correction.secondaryText)
        assertEquals(TagMatchType.Correction, correction.matchType)
        assertEquals(7, correction.category)
        assertEquals(100, correction.postCount)
        assertEquals(60 - 25 + 4, correction.score)
    }

    @Test
    fun suggestByEnglish_correctsAliasTyposAndUsesTranslationAsSecondary() {
        val index = indexOf(
            entry("bx", translation = "蔚蓝档案", aliases = listOf("Blue_Archive"), postCount = 50),
        )

        val results = TagSearchEngine.suggestByEnglish(index, "blue_archvie", 12)

        assertEquals(1, results.size)
        val correction = results.single()
        assertEquals("bx", correction.replacementTag)
        assertEquals("蔚蓝档案", correction.secondaryText)
        assertEquals(TagMatchType.Correction, correction.matchType)
        assertEquals(60 - 25, correction.score)
    }

    @Test
    fun suggestByEnglish_doesNotDuplicateFuzzyMatchedEntryAsCorrection() {
        val index = indexOf(
            entry("cat", translation = "猫", postCount = 10),
        )

        val results = TagSearchEngine.suggestByEnglish(index, "cat", 12)

        assertEquals(1, results.size)
        assertEquals(TagMatchType.Prefix, results.single().matchType)
    }

    @Test
    fun suggestByEnglish_correctionRejectsDistanceBeyondThresholdAndAcceptsWithinIt() {
        val shortIndex = indexOf(
            entry("abcd", translation = "甲", postCount = 0),
        )
        assertTrue(TagSearchEngine.suggestByEnglish(shortIndex, "adcb", 12).isEmpty())

        val longerIndex = indexOf(
            entry("abcde", translation = "乙", postCount = 0, aliases = listOf("alias")),
        )
        val corrected = TagSearchEngine.suggestByEnglish(longerIndex, "abced", 12)
        assertEquals(1, corrected.size)
        val correction = corrected.single()
        assertEquals("abcde", correction.replacementTag)
        assertEquals(TagMatchType.Correction, correction.matchType)
        assertEquals(60 - 25, correction.score)
    }

    @Test
    fun suggestByEnglish_doesNotSearchTranslationField() {
        val index = indexOf(
            entry("foo", translation = "masterpiece"),
        )

        val results = TagSearchEngine.suggestByEnglish(index, "masterpiece", 12)

        assertTrue(results.isEmpty())
        assertNull(results.firstOrNull())
    }

    @Test
    fun scoringRules_matchExistingThresholdsAndBonuses() {
        assertEquals(1, TagSearchEngine.correctionThreshold(1))
        assertEquals(1, TagSearchEngine.correctionThreshold(4))
        assertEquals(2, TagSearchEngine.correctionThreshold(5))
        assertEquals(2, TagSearchEngine.correctionThreshold(8))
        assertEquals(3, TagSearchEngine.correctionThreshold(9))
        assertEquals(3, TagSearchEngine.correctionThreshold(40))

        assertEquals(0, TagSearchEngine.popularityBonus(-1))
        assertEquals(0, TagSearchEngine.popularityBonus(0))
        assertEquals(0, TagSearchEngine.popularityBonus(99))
        assertEquals(4, TagSearchEngine.popularityBonus(100))
        assertEquals(4, TagSearchEngine.popularityBonus(999))
        assertEquals(9, TagSearchEngine.popularityBonus(1_000))
        assertEquals(15, TagSearchEngine.popularityBonus(10_000))
        assertEquals(22, TagSearchEngine.popularityBonus(100_000))
        assertEquals(30, TagSearchEngine.popularityBonus(1_000_000))
    }
}
