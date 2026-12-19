package io.github.xororz.localdream.ui.components.prompttag

import io.github.xororz.localdream.data.TagMatchType
import io.github.xororz.localdream.data.TagSuggestion
import io.github.xororz.localdream.data.tagUnderscoresToSpaces

// Embedding names round-trip into the prompt verbatim; spaces would break
// the lookup in PromptProcessor (it keys on the lowercase filename stem).
internal fun displayPrimaryText(suggestion: TagSuggestion): String = if (suggestion.matchType == TagMatchType.Embedding) {
    suggestion.primaryText
} else {
    tagUnderscoresToSpaces(suggestion.primaryText)
}

internal fun formatPostCount(n: Int): String = when {
    n >= 1_000_000 -> "%.1fM".format(n / 1_000_000.0)
    n >= 10_000 -> "${n / 1_000}k"
    n >= 1_000 -> "%.1fk".format(n / 1_000.0)
    else -> n.toString()
}
