package io.github.xororz.localdream.ui.screens.models

/**
 * Pure interaction facts derived from a model card's download and selection state.
 *
 * [isDisabledInSelection] drives the dimmed disabled palette while selecting,
 * [clickEnabled] and [longClickEnabled] gate the card's click and long-press actions.
 */
internal data class ModelCardInteraction(
    val isDisabledInSelection: Boolean,
    val clickEnabled: Boolean,
    val longClickEnabled: Boolean,
)

internal fun resolveModelCardInteraction(
    isDownloaded: Boolean,
    isSelectionMode: Boolean,
): ModelCardInteraction = ModelCardInteraction(
    isDisabledInSelection = !isDownloaded && isSelectionMode,
    clickEnabled = !isSelectionMode || isDownloaded,
    longClickEnabled = isDownloaded && !isSelectionMode,
)

/** Accelerator badge label shown on the card's top-end corner. */
internal fun modelAcceleratorLabel(runOnCpu: Boolean): String = if (runOnCpu) "CPU" else "NPU"

/** Resolution chip label: CPU models advertise their supported size range. */
internal fun modelResolutionLabel(runOnCpu: Boolean, generationSize: Int): String = if (runOnCpu) {
    "128~512"
} else {
    "$generationSize×$generationSize"
}

/** Which string resource the empty state should display. */
internal enum class ModelListEmptyMessage {
    FILTER_NO_MATCH,
    NO_CPU_MODELS,
    NO_NPU_MODELS,
    NO_DIT_MODELS,
}

internal fun resolveModelListEmptyMessage(filterActive: Boolean, page: Int): ModelListEmptyMessage = when {
    filterActive -> ModelListEmptyMessage.FILTER_NO_MATCH
    page == 0 -> ModelListEmptyMessage.NO_CPU_MODELS
    page == 1 -> ModelListEmptyMessage.NO_NPU_MODELS
    else -> ModelListEmptyMessage.NO_DIT_MODELS
}
