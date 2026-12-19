package io.github.xororz.localdream.data.tags

import io.github.xororz.localdream.data.TagEntry
import io.github.xororz.localdream.data.normalizeQuery
import io.github.xororz.localdream.data.normalizeTranslation
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.EOFException
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class TagCacheCodecTest {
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

    private fun encode(
        metadata: TagCacheMetadata,
        entries: List<TagEntry>,
        bitmaps: LongArray,
    ): ByteArray {
        val bytes = ByteArrayOutputStream()
        DataOutputStream(bytes).use { output ->
            TagCacheCodec.write(output, metadata, entries, bitmaps)
        }
        return bytes.toByteArray()
    }

    private fun decode(
        bytes: ByteArray,
        metadata: TagCacheMetadata,
    ): CachedTagDictionary? = DataInputStream(ByteArrayInputStream(bytes)).use { input ->
        TagCacheCodec.read(input, metadata)
    }

    @Test
    fun writeAndRead_roundTripsEntriesAndBitmaps() {
        val entries = listOf(
            entry(
                "masterpiece",
                translation = "杰作",
                category = 5,
                postCount = 12000,
                aliases = listOf("best_quality", "masterpiece"),
            ),
            entry("plain"),
            entry("emoji_tag", translation = "表情 🙂", category = -1, postCount = -5, aliases = listOf("a")),
        )
        val metadata = TagCacheMetadata(
            mainSize = 123L,
            mainLastModified = 456L,
            translationSize = 0L,
            translationLastModified = 0L,
        )
        val bitmaps = TagIndexBuilder.computeEnglishBitmaps(entries)

        val decoded = decode(encode(metadata, entries, bitmaps), metadata)

        assertNotNull(decoded)
        assertEquals(entries, decoded!!.entries)
        assertArrayEquals(bitmaps, decoded.englishBitmaps)
    }

    @Test
    fun write_keepsExistingMagicAndVersionForOnDiskCompatibility() {
        val metadata = TagCacheMetadata(1L, 2L, 3L, 4L)
        val bytes = encode(metadata, emptyList(), LongArray(0))

        val header = DataInputStream(ByteArrayInputStream(bytes)).use { input ->
            input.readInt() to input.readInt()
        }

        assertEquals(0x54444333, header.first)
        assertEquals(3, header.second)
    }

    @Test
    fun writeAndRead_supportsEmptyDictionary() {
        val metadata = TagCacheMetadata(0L, 0L, 0L, 0L)
        val bytes = encode(metadata, emptyList(), LongArray(0))

        val decoded = decode(bytes, metadata)

        assertNotNull(decoded)
        assertTrue(decoded!!.entries.isEmpty())
        assertTrue(decoded.englishBitmaps.isEmpty())
    }

    @Test
    fun read_returnsNullOnMagicVersionOrMetadataMismatch() {
        val metadata = TagCacheMetadata(10L, 20L, 30L, 40L)
        val bitmaps = LongArray(2) { it.toLong() }
        val entries = listOf(entry("alpha", translation = "甲"))
        val valid = encode(metadata, entries, bitmaps)

        val badMagic = valid.copyOf().also { it[0] = 0 }
        val badVersion = valid.copyOf().also { it[7] = 2 }
        assertNull(decode(badMagic, metadata))
        assertNull(decode(badVersion, metadata))

        val mismatchedMetadata = listOf(
            metadata.copy(mainSize = 11L),
            metadata.copy(mainLastModified = 21L),
            metadata.copy(translationSize = 31L),
            metadata.copy(translationLastModified = 41L),
        )
        for (current in mismatchedMetadata) {
            assertNull(decode(valid, current))
        }
    }

    @Test
    fun read_returnsNullForNegativeCount() {
        val metadata = TagCacheMetadata(1L, 2L, 3L, 4L)
        val bytes = ByteArrayOutputStream().also { out ->
            DataOutputStream(out).use { data ->
                data.writeInt(0x54444333)
                data.writeInt(3)
                data.writeLong(metadata.mainSize)
                data.writeLong(metadata.mainLastModified)
                data.writeLong(metadata.translationSize)
                data.writeLong(metadata.translationLastModified)
                data.writeInt(-1)
            }
        }.toByteArray()

        assertNull(decode(bytes, metadata))
    }

    @Test
    fun read_throwsOnTruncatedPayloadForRepositoryCorruptionFallback() {
        val metadata = TagCacheMetadata(10L, 20L, 30L, 40L)
        val entries = listOf(entry("alpha", translation = "甲", aliases = listOf("a")))
        val bitmaps = TagIndexBuilder.computeEnglishBitmaps(entries)
        val valid = encode(metadata, entries, bitmaps)
        val truncated = valid.copyOf(valid.size - Long.SIZE_BYTES)

        assertThrows(EOFException::class.java) {
            decode(truncated, metadata)
        }
    }
}
