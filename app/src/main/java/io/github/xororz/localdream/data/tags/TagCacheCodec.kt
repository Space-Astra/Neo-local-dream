package io.github.xororz.localdream.data.tags

import io.github.xororz.localdream.data.CharBitmap
import io.github.xororz.localdream.data.TagEntry
import java.io.DataInput
import java.io.DataOutput

internal data class TagCacheMetadata(
    val mainSize: Long,
    val mainLastModified: Long,
    val translationSize: Long,
    val translationLastModified: Long,
)

// Plain holder (never compared), so the LongArray field doesn't drag in
// reference-based data-class equals/hashCode.
internal class CachedTagDictionary(
    val entries: List<TagEntry>,
    val englishBitmaps: LongArray,
)

internal object TagCacheCodec {
    private const val MAGIC = 0x54444333 // "TDC3"
    private const val VERSION = 3

    fun read(input: DataInput, current: TagCacheMetadata): CachedTagDictionary? {
        if (input.readInt() != MAGIC) return null
        if (input.readInt() != VERSION) return null
        val cached = TagCacheMetadata(
            mainSize = input.readLong(),
            mainLastModified = input.readLong(),
            translationSize = input.readLong(),
            translationLastModified = input.readLong(),
        )
        if (cached != current) return null
        val count = input.readInt()
        if (count < 0) return null
        val list = ArrayList<TagEntry>(count)
        repeat(count) {
            val english = input.readUTF()
            val translation = if (input.readBoolean()) input.readUTF() else null
            val category = input.readInt()
            val postCount = input.readInt()
            val aliasCount = input.readInt()
            val aliases =
                if (aliasCount == 0) {
                    emptyList()
                } else {
                    ArrayList<String>(aliasCount).also {
                        repeat(aliasCount) { _ -> it += input.readUTF() }
                    }
                }
            val normalizedEnglish = input.readUTF()
            val normalizedAliasCount = input.readInt()
            val normalizedAliases =
                if (normalizedAliasCount == 0) {
                    emptyList()
                } else {
                    ArrayList<String>(
                        normalizedAliasCount,
                    ).also {
                        repeat(normalizedAliasCount) { _ -> it += input.readUTF() }
                    }
                }
            val normalizedTranslation = if (input.readBoolean()) input.readUTF() else null
            list += TagEntry(
                english = english,
                translation = translation,
                category = category,
                postCount = postCount,
                aliases = aliases,
                normalizedEnglish = normalizedEnglish,
                normalizedAliases = normalizedAliases,
                normalizedTranslation = normalizedTranslation,
            )
        }
        val bitmaps = LongArray(count * CharBitmap.WORDS)
        for (k in bitmaps.indices) bitmaps[k] = input.readLong()
        return CachedTagDictionary(list, bitmaps)
    }

    fun write(
        output: DataOutput,
        metadata: TagCacheMetadata,
        entries: List<TagEntry>,
        englishBitmaps: LongArray,
    ) {
        output.writeInt(MAGIC)
        output.writeInt(VERSION)
        output.writeLong(metadata.mainSize)
        output.writeLong(metadata.mainLastModified)
        output.writeLong(metadata.translationSize)
        output.writeLong(metadata.translationLastModified)
        output.writeInt(entries.size)
        for (entry in entries) {
            output.writeUTF(entry.english)
            val translation = entry.translation
            if (translation != null) {
                output.writeBoolean(true)
                output.writeUTF(translation)
            } else {
                output.writeBoolean(false)
            }
            output.writeInt(entry.category)
            output.writeInt(entry.postCount)
            output.writeInt(entry.aliases.size)
            for (a in entry.aliases) output.writeUTF(a)
            output.writeUTF(entry.normalizedEnglish)
            output.writeInt(entry.normalizedAliases.size)
            for (a in entry.normalizedAliases) output.writeUTF(a)
            val normTr = entry.normalizedTranslation
            if (normTr != null) {
                output.writeBoolean(true)
                output.writeUTF(normTr)
            } else {
                output.writeBoolean(false)
            }
        }
        for (value in englishBitmaps) output.writeLong(value)
    }
}
