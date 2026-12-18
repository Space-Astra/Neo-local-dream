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

/** Architecture chip for the model list; each page only offers the ones it contains. */
enum class ModelArchFilter {
    ALL,
    SD15,
    SDXL,
    ANIMA,
}

@Immutable
data class ModelListFilterState(
    val query: String = "",
    val installFilter: ModelInstallFilter = ModelInstallFilter.ALL,
    val archFilter: ModelArchFilter = ModelArchFilter.ALL,
) {
    val isActive: Boolean
        get() = query.isNotBlank() ||
            installFilter != ModelInstallFilter.ALL ||
            archFilter != ModelArchFilter.ALL
}

/** True when [model] belongs to the architecture bucket selected by [filter]. */
fun modelMatchesArchFilter(model: Model, filter: ModelArchFilter): Boolean = when (filter) {
    ModelArchFilter.ALL -> true
    ModelArchFilter.SD15 -> !model.isSdxl && !model.isAnima && !model.isDit
    ModelArchFilter.SDXL -> model.isSdxl
    ModelArchFilter.ANIMA -> model.isAnima
}

/**
 * Architecture chips worth showing for [models]: ALL plus only the buckets
 * present on this page (a pure SD1.5 tab therefore shows no extra chips).
 */
fun architectureFilterOptions(models: List<Model>): List<ModelArchFilter> = buildList {
    add(ModelArchFilter.ALL)
    if (models.any { modelMatchesArchFilter(it, ModelArchFilter.SD15) }) {
        add(ModelArchFilter.SD15)
    }
    if (models.any { modelMatchesArchFilter(it, ModelArchFilter.SDXL) }) {
        add(ModelArchFilter.SDXL)
    }
    if (models.any { modelMatchesArchFilter(it, ModelArchFilter.ANIMA) }) {
        add(ModelArchFilter.ANIMA)
    }
}

/**
 * Pure filter applied per model page: case-insensitive substring match on name,
 * id or description, the install-status chip, and the architecture chip. Input
 * order (pinned-first sorting) is preserved.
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
        matchesQuery && matchesInstall && modelMatchesArchFilter(model, state.archFilter)
    }
}

/**
 * Small state holder for the model-list search box and filter chips. Keeps
 * query/filter mutation out of the screen and makes the filtering rules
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

    fun setArchFilter(filter: ModelArchFilter) {
        state = state.copy(archFilter = filter)
    }

    fun clear() {
        state = ModelListFilterState()
    }

    fun filtered(models: List<Model>): List<Model> = filterModels(models, state)

    /**
     * Page-aware filtering: falls back to ALL when the selected architecture
     * chip does not exist on this page (e.g. after switching tabs) without
     * rewriting the stored selection.
     */
    fun filteredForPage(models: List<Model>): List<Model> {
        val options = architectureFilterOptions(models)
        val effective = if (state.archFilter in options) state.archFilter else ModelArchFilter.ALL
        return filterModels(models, state.copy(archFilter = effective))
    }
}
