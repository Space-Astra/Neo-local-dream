package io.github.xororz.localdream.ui.components.prompttag

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import io.github.xororz.localdream.data.FuzzyMatcher

internal fun normalizeForHighlight(value: String): String = value.lowercase().replace(' ', '_').replace('-', '_')

/**
 * Contiguous inclusive ranges in [text] matched by [query], with spaces and
 * hyphens normalized to '_' on both sides before fuzzy matching. Returns an
 * empty list for a blank query or when the query is not a subsequence.
 */
internal fun highlightRanges(text: String, query: String?): List<IntRange> {
    if (query.isNullOrBlank()) return emptyList()
    val normQuery = normalizeForHighlight(query.trim())
    if (normQuery.isEmpty()) return emptyList()
    // normalizeForHighlight only swaps single chars (no trimming or collapsing),
    // so positions into normText line up one-to-one with text.
    val normText = normalizeForHighlight(text)
    val positions = FuzzyMatcher.positions(normQuery.toCharArray(), normText)
    if (positions == null || positions.isEmpty()) return emptyList()
    val ranges = mutableListOf<IntRange>()
    var idx = 0
    var p = 0
    while (idx < text.length) {
        if (p < positions.size && positions[p] == idx) {
            val start = idx
            while (p < positions.size && positions[p] == idx) {
                p++
                idx++
            }
            ranges += start..(idx - 1)
        } else {
            idx++
        }
    }
    return ranges
}

internal fun highlightMatches(text: String, query: String?, highlightColor: Color): AnnotatedString {
    val ranges = highlightRanges(text, query)
    if (ranges.isEmpty()) return AnnotatedString(text)
    val matchStyle = SpanStyle(fontWeight = FontWeight.Bold, color = highlightColor)
    return buildAnnotatedString {
        var last = 0
        for (range in ranges) {
            if (range.first > last) append(text.substring(last, range.first))
            withStyle(matchStyle) {
                append(text.substring(range.first, range.last + 1))
            }
            last = range.last + 1
        }
        if (last < text.length) append(text.substring(last))
    }
}
