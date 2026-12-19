package io.github.xororz.localdream.ui.screens.modelrun

import android.content.Context
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.github.xororz.localdream.data.ModelStorage
import io.github.xororz.localdream.data.TagMatchType
import io.github.xororz.localdream.data.TagSuggestion
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

const val RUN_BODY_EMBEDDING_SUGGESTION_LIMIT = 5

/**
 * Build embedding [TagSuggestion] rows for [query] from the imported
 * textual-inversion [embeddingNames]. Returns at most [limit] entries: prefix
 * matches first, then contains matches. Comparison normalizes spaces/dashes to
 * underscores so users typing either form match.
 */
fun buildRunBodyEmbeddingSuggestions(
    query: String,
    embeddingNames: List<String>,
    limit: Int = RUN_BODY_EMBEDDING_SUGGESTION_LIMIT,
): List<TagSuggestion> {
    if (embeddingNames.isEmpty()) return emptyList()
    val q = query.trim()
        .lowercase()
        .replace(' ', '_')
        .replace('-', '_')
    if (q.isEmpty()) return emptyList()
    val prefix = mutableListOf<TagSuggestion>()
    val contains = mutableListOf<TagSuggestion>()
    for (name in embeddingNames) {
        val normalized = name.lowercase().replace(' ', '_').replace('-', '_')
        val idx = normalized.indexOf(q)
        if (idx < 0) continue
        val suggestion = TagSuggestion(
            replacementTag = name,
            primaryText = name,
            secondaryText = null,
            matchType = TagMatchType.Embedding,
            category = 0,
            postCount = 0,
            score = 0,
        )
        if (idx == 0) prefix += suggestion else contains += suggestion
    }
    return (prefix + contains).take(limit)
}

/** Names (filename stems) of imported textual-inversion embeddings, sorted ignoring case. */
suspend fun loadRunBodyEmbeddingNames(context: Context): List<String> = withContext(Dispatchers.IO) {
    ModelStorage.embeddingsDir(context)
        .takeIf { it.isDirectory }
        ?.listFiles()
        ?.asSequence()
        ?.filter { it.isFile && it.extension.equals("safetensors", ignoreCase = true) }
        ?.map { it.nameWithoutExtension }
        ?.sortedBy { it.lowercase() }
        ?.toList()
        .orEmpty()
}

/**
 * Prompt-page support state: the embedding-name cache and suggestion ranking
 * used by both prompt field controllers. Embedding names are refreshed only
 * while a prompt field holds focus, so newly imported embeddings appear
 * without re-entering the screen.
 */
@Stable
class RunBodyPromptStateHolder(
    private val loadEmbeddingNames: suspend () -> List<String>,
) {
    var embeddingNames by mutableStateOf<List<String>>(emptyList())
        private set

    suspend fun refreshEmbeddingNamesIfFocused(
        promptFocused: Boolean,
        negativePromptFocused: Boolean,
    ) {
        if (!promptFocused && !negativePromptFocused) return
        embeddingNames = loadEmbeddingNames()
    }

    fun embeddingSuggestionsFor(
        query: String,
        limit: Int = RUN_BODY_EMBEDDING_SUGGESTION_LIMIT,
    ): List<TagSuggestion> = buildRunBodyEmbeddingSuggestions(query, embeddingNames, limit)

    fun onEmbeddingNamesLoaded(names: List<String>) {
        embeddingNames = names
    }
}
