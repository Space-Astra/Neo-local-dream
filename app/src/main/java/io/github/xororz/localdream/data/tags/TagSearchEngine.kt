package io.github.xororz.localdream.data.tags

import io.github.xororz.localdream.data.CharBitmap
import io.github.xororz.localdream.data.FuzzyMatcher
import io.github.xororz.localdream.data.TagEntry
import io.github.xororz.localdream.data.TagMatchType
import io.github.xororz.localdream.data.TagSuggestion
import io.github.xororz.localdream.data.TopKLongs
import io.github.xororz.localdream.data.damerauLevenshtein
import io.github.xororz.localdream.data.tagUnderscoresToSpaces
import kotlin.math.abs

internal object TagSearchEngine {
    // Edit-distance corrections are a fallback below genuine fuzzy hits but
    // above sparse, heavily-gapped ones, so an obvious typo fix still surfaces.
    private const val CORRECTION_BASE = 60
    private const val CORRECTION_DISTANCE_PENALTY = 25

    fun suggestByTranslation(
        data: TagDictionaryIndex,
        normalizedQuery: String,
        limit: Int,
    ): List<TagSuggestion> {
        if (normalizedQuery.isEmpty() || limit <= 0) return emptyList()
        val pattern = normalizedQuery.toCharArray()
        val queryBitmap = CharBitmap.of(normalizedQuery)
        val q0 = queryBitmap[0]
        val q1 = queryBitmap[1]

        val entries = data.translationEntries
        val bitmaps = data.translationBitmaps
        val topK = TopKLongs(limit)
        for (i in entries.indices) {
            if (!CharBitmap.contains(bitmaps, i * CharBitmap.WORDS, q0, q1)) continue
            val normalized = entries[i].normalizedTranslation ?: continue
            val fuzzyScore = FuzzyMatcher.score(pattern, normalized)
            if (fuzzyScore == FuzzyMatcher.NO_MATCH) continue
            topK.offer(fuzzyScore + popularityBonus(entries[i].postCount), i)
        }

        val results = ArrayList<TagSuggestion>(limit)
        topK.forEach { score, index ->
            val entry = entries[index]
            results += TagSuggestion(
                replacementTag = entry.english,
                primaryText = entry.english,
                secondaryText = entry.translation,
                matchType = TagMatchType.Translation,
                category = entry.category,
                postCount = entry.postCount,
                score = score,
            )
        }

        return results
            .sortedWith(compareByDescending<TagSuggestion> { it.score }.thenByDescending { it.postCount })
            .take(limit)
    }

    fun suggestByEnglish(
        data: TagDictionaryIndex,
        normalizedQuery: String,
        limit: Int,
    ): List<TagSuggestion> {
        if (normalizedQuery.isEmpty() || limit <= 0) return emptyList()
        val pattern = normalizedQuery.toCharArray()
        val queryBitmap = CharBitmap.of(normalizedQuery)
        val q0 = queryBitmap[0]
        val q1 = queryBitmap[1]

        // The bitmap pre-filter rejects entries that cannot contain every query
        // char before the O(len) subsequence scan; the bounded top-K heap keeps
        // only the best [limit] so short queries don't build thousands of rows.
        val entries = data.entries
        val bitmaps = data.englishBitmaps
        val topK = TopKLongs(limit)
        for (i in entries.indices) {
            if (!CharBitmap.contains(bitmaps, i * CharBitmap.WORDS, q0, q1)) continue
            val entry = entries[i]
            var best = FuzzyMatcher.score(pattern, entry.normalizedEnglish)
            for (alias in entry.normalizedAliases) {
                val aliasScore = FuzzyMatcher.score(pattern, alias)
                if (aliasScore > best) best = aliasScore
            }
            if (best == FuzzyMatcher.NO_MATCH) continue
            topK.offer(best + popularityBonus(entry.postCount), i)
        }

        val results = ArrayList<TagSuggestion>(limit + limit)
        val matched = HashSet<String>()
        topK.forEach { score, index ->
            val entry = entries[index]
            results += buildEnglishSuggestion(entry, pattern, score)
            matched += entry.english
        }

        // Subsequence matching cannot catch transposed/substituted letters, so
        // when fuzzy hits are scarce we top up with edit-distance corrections.
        if (results.size < limit) {
            appendCorrections(data, normalizedQuery, matched, results)
        }

        return results
            .sortedWith(compareByDescending<TagSuggestion> { it.score }.thenByDescending { it.postCount })
            .take(limit)
    }

    // Re-derives which field (name vs alias) drove the score for one of the few
    // top-K survivors, to label the row and choose its secondary text.
    private fun buildEnglishSuggestion(entry: TagEntry, pattern: CharArray, score: Int): TagSuggestion {
        val englishScore = FuzzyMatcher.score(pattern, entry.normalizedEnglish)
        var aliasScore = FuzzyMatcher.NO_MATCH
        var aliasValue: String? = null
        for (alias in entry.normalizedAliases) {
            val candidateScore = FuzzyMatcher.score(pattern, alias)
            if (candidateScore > aliasScore) {
                aliasScore = candidateScore
                aliasValue = alias
            }
        }
        return if (englishScore >= aliasScore) {
            buildSuggestion(entry, TagMatchType.Prefix, score)
        } else {
            buildSuggestion(entry, TagMatchType.Alias, score, aliasValue)
        }
    }

    private fun appendCorrections(
        data: TagDictionaryIndex,
        normalizedQuery: String,
        matched: Set<String>,
        out: MutableList<TagSuggestion>,
    ) {
        val head = normalizedQuery.first()
        val threshold = correctionThreshold(normalizedQuery.length)
        val candidates = HashSet<TagEntry>()
        candidates += data.englishByHead[head].orEmpty()
        for (ref in data.aliasByHead[head].orEmpty()) candidates += ref.entry

        for (entry in candidates) {
            if (entry.english in matched) continue

            val englishDistance =
                if (abs(entry.normalizedEnglish.length - normalizedQuery.length) <= threshold &&
                    entry.normalizedEnglish.firstOrNull() == head
                ) {
                    damerauLevenshtein(normalizedQuery, entry.normalizedEnglish, threshold)
                } else {
                    threshold + 1
                }
            var bestDistance = englishDistance
            var matchedAlias: String? = null

            if (bestDistance > threshold) {
                for (aliasValue in entry.normalizedAliases) {
                    if (abs(aliasValue.length - normalizedQuery.length) > threshold) continue
                    if (aliasValue.firstOrNull() != head) continue
                    val aliasDistance = damerauLevenshtein(normalizedQuery, aliasValue, threshold)
                    if (aliasDistance < bestDistance) {
                        bestDistance = aliasDistance
                        matchedAlias = aliasValue
                    }
                }
            }

            if (bestDistance <= threshold) {
                out += buildSuggestion(
                    entry,
                    TagMatchType.Correction,
                    CORRECTION_BASE - bestDistance * CORRECTION_DISTANCE_PENALTY + popularityBonus(entry.postCount),
                    matchedAlias,
                )
            }
        }
    }

    private fun buildSuggestion(
        entry: TagEntry,
        matchType: TagMatchType,
        score: Int,
        aliasValue: String? = null,
    ): TagSuggestion {
        val secondary = when (matchType) {
            TagMatchType.Alias -> aliasValue?.let(::tagUnderscoresToSpaces)
            else -> entry.translation
        }
        return TagSuggestion(
            replacementTag = entry.english,
            primaryText = entry.english,
            secondaryText = secondary,
            matchType = matchType,
            category = entry.category,
            postCount = entry.postCount,
            score = score,
        )
    }

    // Popularity bonus stays on the same scale as fuzzy scores: it breaks ties
    // between similar-quality matches without letting a popular tag outrank a
    // clearly better match on a less popular one.
    fun popularityBonus(postCount: Int): Int = when {
        postCount >= 1_000_000 -> 30
        postCount >= 100_000 -> 22
        postCount >= 10_000 -> 15
        postCount >= 1_000 -> 9
        postCount >= 100 -> 4
        else -> 0
    }

    fun correctionThreshold(length: Int): Int = when {
        length <= 4 -> 1
        length <= 8 -> 2
        else -> 3
    }
}
