package io.github.xororz.localdream.data.tags

import io.github.xororz.localdream.data.TagEntry
import io.github.xororz.localdream.data.normalizeQuery
import io.github.xororz.localdream.data.normalizeTranslation
import io.github.xororz.localdream.data.parseCsvLine

internal object TagDictionaryParser {
    private const val DEFAULT_CAPACITY = 16

    fun isValidMainRow(cells: List<String>): Boolean {
        val english = cells.getOrNull(0)?.trim()?.removePrefix("\uFEFF").orEmpty()
        return english.isNotEmpty()
    }

    fun isValidTranslationRow(cells: List<String>): Boolean {
        if (cells.size < 2) return false
        val key = cells[0].trim().removePrefix("\uFEFF")
        if (key.isEmpty()) return false
        return extractTranslation(cells) != null
    }

    fun extractTranslation(cells: List<String>): String? {
        for (i in 1 until cells.size) {
            val raw = cells[i].trim().removePrefix("\uFEFF")
            if (raw.isEmpty()) continue
            if (raw.toIntOrNull() != null) continue
            if (raw.toDoubleOrNull() != null) continue
            return raw
        }
        return null
    }

    fun parseEntries(
        lines: Sequence<String>,
        translationMap: Map<String, String>,
        estimatedCount: Int = DEFAULT_CAPACITY,
    ): List<TagEntry> {
        val entries = ArrayList<TagEntry>(estimatedCount)
        val englishSet = HashSet<String>(estimatedCount * 2)

        lines.forEach { rawLine ->
            val line = rawLine.trim()
            if (line.isEmpty()) return@forEach
            val cells = parseCsvLine(line)
            if (cells.isEmpty()) return@forEach

            val english = cells.getOrNull(0)?.trim()?.removePrefix("\uFEFF").orEmpty()
            if (english.isEmpty()) return@forEach
            if (!englishSet.add(english)) return@forEach

            val category = cells.getOrNull(1)?.trim()?.toIntOrNull() ?: 0
            val postCount = cells.getOrNull(2)?.trim()?.toIntOrNull() ?: 0
            val aliases = cells.getOrNull(3)
                ?.split(',')
                ?.map { it.trim() }
                ?.filter { it.isNotEmpty() }
                .orEmpty()

            val translation = translationMap[english]
            entries += TagEntry(
                english = english,
                translation = translation,
                category = category,
                postCount = postCount,
                aliases = aliases,
                normalizedEnglish = normalizeQuery(english),
                normalizedAliases = aliases.map(::normalizeQuery)
                    .filter { it.isNotEmpty() },
                normalizedTranslation = translation?.let(::normalizeTranslation),
            )
        }
        return entries
    }

    fun parseTranslationMap(
        lines: Sequence<String>,
        estimatedCount: Int = DEFAULT_CAPACITY,
    ): Map<String, String> {
        val map = HashMap<String, String>(estimatedCount * 2)
        lines.forEach { rawLine ->
            val line = rawLine.trim()
            if (line.isEmpty()) return@forEach
            val cells = parseCsvLine(line)
            if (cells.size < 2) return@forEach
            val english = cells[0].trim().removePrefix("\uFEFF")
            if (english.isEmpty()) return@forEach
            val translation = extractTranslation(cells) ?: return@forEach
            map[english] = translation
        }
        return map
    }
}
