package io.github.xororz.localdream.data.tags

import io.github.xororz.localdream.data.CharBitmap
import io.github.xororz.localdream.data.TagEntry

// Plain holder (never compared), so the LongArray fields don't drag in
// reference-based data-class equals/hashCode.
internal class TagDictionaryIndex(
    val entries: List<TagEntry>,
    val englishByHead: Map<Char, List<TagEntry>>,
    val aliasByHead: Map<Char, List<AliasRef>>,
    val translationEntries: List<TagEntry>,
    val englishBitmaps: LongArray,
    val translationBitmaps: LongArray,
)

internal data class AliasRef(val entry: TagEntry, val alias: String)

internal object TagIndexBuilder {
    // One presence bitmap per entry, covering the english name and every alias,
    // so the pre-filter can reject an entry for both fields at once.
    fun computeEnglishBitmaps(entries: List<TagEntry>): LongArray {
        val bitmaps = LongArray(entries.size * CharBitmap.WORDS)
        for (i in entries.indices) {
            val offset = i * CharBitmap.WORDS
            val entry = entries[i]
            CharBitmap.addInto(bitmaps, offset, entry.normalizedEnglish)
            for (alias in entry.normalizedAliases) CharBitmap.addInto(bitmaps, offset, alias)
        }
        return bitmaps
    }

    fun build(entries: List<TagEntry>): TagDictionaryIndex = build(entries, computeEnglishBitmaps(entries))

    fun build(entries: List<TagEntry>, englishBitmaps: LongArray): TagDictionaryIndex {
        // The head buckets are only consulted by the edit-distance correction
        // fallback; fuzzy matching itself scans the full entry list because a
        // query char may land anywhere in the target.
        val englishByHead = HashMap<Char, MutableList<TagEntry>>(64)
        val aliasByHead = HashMap<Char, MutableList<AliasRef>>(64)
        val translationEntries = ArrayList<TagEntry>(entries.size)

        for (entry in entries) {
            entry.normalizedEnglish.firstOrNull()?.let { head ->
                englishByHead.getOrPut(head) { mutableListOf() } += entry
            }
            for (alias in entry.normalizedAliases) {
                alias.firstOrNull()?.let { head ->
                    aliasByHead.getOrPut(head) { mutableListOf() } += AliasRef(entry, alias)
                }
            }
            if (!entry.normalizedTranslation.isNullOrEmpty()) {
                translationEntries += entry
            }
        }

        // Translation bitmaps are derived here rather than cached: the set is a
        // subset of all entries and recomputing them from the (already cached)
        // normalized translations costs only a couple of milliseconds.
        val translationBitmaps = LongArray(translationEntries.size * CharBitmap.WORDS)
        for (i in translationEntries.indices) {
            translationEntries[i].normalizedTranslation?.let { normalized ->
                CharBitmap.addInto(translationBitmaps, i * CharBitmap.WORDS, normalized)
            }
        }

        return TagDictionaryIndex(
            entries = entries,
            englishByHead = englishByHead,
            aliasByHead = aliasByHead,
            translationEntries = translationEntries,
            englishBitmaps = englishBitmaps,
            translationBitmaps = translationBitmaps,
        )
    }
}
