package io.github.xororz.localdream.ui.screens.models

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.github.xororz.localdream.data.Model

/** Install-status chip on the model list. */
enum class ModelInstallFilter {
    ALL,
    INSTALLED,
    DOWNLOADABLE,
}

@Immutable
data class ModelListFilterState(
    val query: String = "",
    val installFilter: ModelInstallFilter = ModelInstallFilter.ALL,
) {
    val isActive: Boolean get() = query.isNotBlank() || installFilter != ModelInstallFilter.ALL
}

/**
 * Pure filter applied per model page: case-insensitive substring match on name,
 * id or description, plus the install-status chip. Input order (pinned-first
 * sorting) is preserved.
 */
fun filterModels(models: List<Model>, state: ModelListFilterState): List<Model> {
    val query = state.query.trim().lowercase()
    return models.filter { model ->
        val matchesQuery = query.isEmpty() ||
            model.name.lowercase().contains(query) ||
            model.id.lowercase().contains(query) ||
            model.description.lowercase().contains(query)
        val matchesInstall = when (state.installFilter) {
            ModelInstallFilter.ALL -> true
            ModelInstallFilter.INSTALLED -> model.isDownloaded
            ModelInstallFilter.DOWNLOADABLE -> !model.isDownloaded
        }
        matchesQuery && matchesInstall
    }
}

/**
 * Small state holder for the model-list search box and install-status chips.
 * Keeps query/filter mutation out of the screen and makes the filtering rule
 * unit-testable.
 */
class ModelListFilterStateHolder(initial: ModelListFilterState = ModelListFilterState()) {
    var state by mutableStateOf(initial)
        private set

    fun setQuery(value: String) {
        state = state.copy(query = value)
    }

    fun setInstallFilter(filter: ModelInstallFilter) {
        state = state.copy(installFilter = filter)
    }

    fun clear() {
        state = ModelListFilterState()
    }

    fun filtered(models: List<Model>): List<Model> = filterModels(models, state)
}
