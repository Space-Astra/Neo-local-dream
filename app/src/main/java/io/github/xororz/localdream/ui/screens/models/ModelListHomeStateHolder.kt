package io.github.xororz.localdream.ui.screens.models

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** Number of model-list pages: CPU, NPU and DiT. */
internal const val MODEL_LIST_TAB_COUNT = 3

/**
 * Screen-level model-list home state that is not already owned by a dedicated
 * holder: first-launch help visibility and the persisted initial page.
 */
@Stable
internal class ModelListHomeStateHolder(
    private val isFirstLaunch: Boolean = false,
    savedPage: Int = 0,
) {
    var showHelpDialog by mutableStateOf(false)
        private set

    /** Number of pages the pager should expose for the three model tabs. */
    val pageCount: Int = MODEL_LIST_TAB_COUNT

    /** Saved page clamped to the model tabs for the initial pager state. */
    val initialPage: Int = coerceInitialModelPage(savedPage, MODEL_LIST_TAB_COUNT)

    private var firstLaunchPending = isFirstLaunch

    /**
     * Shows the first-launch help once and returns true when the caller should
     * persist that the first launch has been handled.
     */
    fun consumeFirstLaunch(): Boolean {
        if (!firstLaunchPending) return false
        firstLaunchPending = false
        showHelpDialog = true
        return true
    }

    fun requestHelp() {
        showHelpDialog = true
    }

    fun dismissHelp() {
        showHelpDialog = false
    }
}

/** Pinned-state change requested by the selection-mode pin action. */
internal data class ModelListPinChange(
    val modelIds: List<String>,
    val pin: Boolean,
)

/** Plans whether the current selection should be pinned or unpinned. */
internal fun planSelectedPinChange(selection: ModelSelectionStateHolder): ModelListPinChange = ModelListPinChange(
    modelIds = selection.selectedModels.map { it.id },
    pin = !selection.allSelectedPinned,
)

/**
 * Applies the selection-mode pin action through the supplied persistence
 * callbacks, then leaves selection mode with the freshly persisted order.
 */
internal fun toggleSelectedPins(
    selection: ModelSelectionStateHolder,
    pin: (List<String>) -> Unit,
    unpin: (List<String>) -> Unit,
    readPinned: () -> List<String>,
) {
    val change = planSelectedPinChange(selection)
    if (change.pin) {
        pin(change.modelIds)
    } else {
        unpin(change.modelIds)
    }
    selection.finishPinToggle(readPinned())
}
