package io.github.xororz.localdream.data.tags

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TagDictionaryParserTest {
    @Test
    fun isValidMainRow_requiresNonBlankEnglishOutsideBom() {
        assertTrue(TagDictionaryParser.isValidMainRow(listOf("masterpiece", "1")))
        assertTrue(TagDictionaryParser.isValidMainRow(listOf("\uFEFFmasterpiece", "1")))
        assertFalse(TagDictionaryParser.isValidMainRow(emptyList()))
        assertFalse(TagDictionaryParser.isValidMainRow(listOf("")))
        assertFalse(TagDictionaryParser.isValidMainRow(listOf("   ")))
        assertFalse(TagDictionaryParser.isValidMainRow(listOf("\uFEFF ")))
    }

    @Test
    fun isValidTranslationRow_requiresKeyAndTextValue() {
        assertTrue(TagDictionaryParser.isValidTranslationRow(listOf("masterpiece", "杰作")))
        assertTrue(TagDictionaryParser.isValidTranslationRow(listOf("\uFEFFmasterpiece", "杰作")))
        assertFalse(TagDictionaryParser.isValidTranslationRow(listOf("masterpiece")))
        assertFalse(TagDictionaryParser.isValidTranslationRow(listOf("  ", "杰作")))
        assertFalse(TagDictionaryParser.isValidTranslationRow(listOf("masterpiece", "1", "2.5", " ")))
        assertFalse(TagDictionaryParser.isValidTranslationRow(listOf("masterpiece", "1", "1e3")))
    }

    @Test
    fun extractTranslation_skipsEmptyBomNumericAndReturnsFirstText() {
        assertNull(TagDictionaryParser.extractTranslation(emptyList()))
        assertNull(TagDictionaryParser.extractTranslation(listOf("english", "1", "-2", "3.5", " ", "\uFEFF")))
        assertEquals(
            "猫耳",
            TagDictionaryParser.extractTranslation(listOf("english", "\uFEFF猫耳 ", "fallback")),
        )
        assertEquals(
            "狗",
            TagDictionaryParser.extractTranslation(listOf("猫", "12", "狗")),
        )
        assertEquals(
            "1.2.3",
            TagDictionaryParser.extractTranslation(listOf("english", "1.2.3")),
        )
    }

    @Test
    fun parseTranslationMap_usesCsvQuotesSkipsInvalidAndLastDuplicateWins() {
        val map = TagDictionaryParser.parseTranslationMap(
            sequenceOf(
                "",
                "  masterpiece , 杰作 , 1 ",
                "masterpiece,佳作",
                "\uFEFFalias,\"猫, 耳\"",
                "numeric_first, 42, 译文",
                "broken",
                " ,忽略",
            ),
        )

        assertEquals(3, map.size)
        assertEquals("佳作", map["masterpiece"])
        assertEquals("猫, 耳", map["alias"])
        assertEquals("译文", map["numeric_first"])
    }

    @Test
    fun parseEntries_stripsBomTrimsFieldsDedupesAndNormalizesAliases() {
        val lines = listOf(
            "\uFEFFMasterpiece, 5, 12000, \"Best Quality, masterpiece\", ignored",
            "Masterpiece, 9, 99, duplicate",
            "Blue_Archive, bad, nope, Blue Archive, Extra",
            "  ,1,2,alias",
            "",
            "One_Piece, 2, 100, \" luffy , , straw-hat \" ",
            "Plain",
        )

        val entries = TagDictionaryParser.parseEntries(
            lines.asSequence(),
            mapOf("Masterpiece" to "杰作", "Blue_Archive" to "另一个"),
            estimatedCount = lines.size,
        )

        assertEquals(listOf("Masterpiece", "Blue_Archive", "One_Piece", "Plain"), entries.map { it.english })

        val masterpiece = entries[0]
        assertEquals("杰作", masterpiece.translation)
        assertEquals(5, masterpiece.category)
        assertEquals(12000, masterpiece.postCount)
        assertEquals(listOf("Best Quality", "masterpiece"), masterpiece.aliases)
        assertEquals("masterpiece", masterpiece.normalizedEnglish)
        assertEquals(listOf("best_quality", "masterpiece"), masterpiece.normalizedAliases)
        assertEquals("杰作", masterpiece.normalizedTranslation)

        val blueArchive = entries[1]
        assertEquals("另一个", blueArchive.translation)
        assertEquals(0, blueArchive.category)
        assertEquals(0, blueArchive.postCount)
        assertEquals(listOf("Blue Archive"), blueArchive.aliases)
        assertEquals("blue_archive", blueArchive.normalizedEnglish)
        assertEquals(listOf("blue_archive"), blueArchive.normalizedAliases)
        assertEquals("另一个", blueArchive.normalizedTranslation)
        assertFalse(blueArchive.aliases.contains("Extra"))

        val onePiece = entries[2]
        assertNull(onePiece.translation)
        assertEquals(listOf("luffy", "straw-hat"), onePiece.aliases)
        assertEquals(listOf("luffy", "straw_hat"), onePiece.normalizedAliases)

        val plain = entries[3]
        assertNull(plain.translation)
        assertEquals(0, plain.category)
        assertEquals(0, plain.postCount)
        assertTrue(plain.aliases.isEmpty())
        assertTrue(plain.normalizedAliases.isEmpty())
    }
}
