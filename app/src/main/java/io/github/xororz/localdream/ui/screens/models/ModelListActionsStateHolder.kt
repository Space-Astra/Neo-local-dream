package io.github.xororz.localdream.ui.screens.models

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.github.xororz.localdream.data.Model
import io.github.xororz.localdream.data.PinnedModels

/** Result of tapping a model card, resolved from the current screen mode. */
enum class ModelCardClickAction {
    NAVIGATE_REMOTE,
    NAVIGATE_LOCAL,
    SHOW_REMOTE_OFFLINE,
    SHOW_UNSUPPORTED_NPU,
    TOGGLE_SELECTION,
    REQUEST_DOWNLOAD,
}

/** Pinned-first model groups shown by the three tabs (CPU, NPU, DiT). */
data class ModelListBuckets(
    val cpuModels: List<Model>,
    val npuModels: List<Model>,
    val ditModels: List<Model>,
) {
    fun modelsForPage(page: Int): List<Model> = when (page) {
        0 -> cpuModels
        1 -> npuModels
        else -> ditModels
    }
}

/**
 * Partitions [models] into the CPU, NPU and DiT tabs, pinning entries first
 * within each tab in [pinnedIds] order.
 */
fun deriveModelListBuckets(models: List<Model>, pinnedIds: List<String>): ModelListBuckets = ModelListBuckets(
    cpuModels = PinnedModels.sort(models.filter { it.runOnCpu && !it.isDit }, pinnedIds),
    npuModels = PinnedModels.sort(models.filter { !it.runOnCpu && !it.isDit }, pinnedIds),
    ditModels = PinnedModels.sort(models.filter { it.isDit }, pinnedIds),
)

/** Clamps a saved tab index to the available pages. */
fun coerceInitialModelPage(savedPage: Int, pageCount: Int): Int = if (pageCount <= 0) 0 else savedPage.coerceIn(0, pageCount - 1)

/**
 * Decides what tapping [model] does. Remote mode takes precedence over local
 * device-support checks, matching the original inline click handler.
 */
fun resolveModelCardClick(
    model: Model,
    remoteActive: Boolean,
    remoteOnline: Boolean,
    deviceSupported: Boolean,
    isSelectionMode: Boolean,
): ModelCardClickAction = when {
    remoteActive -> if (remoteOnline) {
        ModelCardClickAction.NAVIGATE_REMOTE
    } else {
        ModelCardClickAction.SHOW_REMOTE_OFFLINE
    }

    !deviceSupported && !model.runOnCpu && !model.isCustom ->
        ModelCardClickAction.SHOW_UNSUPPORTED_NPU

    isSelectionMode -> ModelCardClickAction.TOGGLE_SELECTION

    !model.isDownloaded -> ModelCardClickAction.REQUEST_DOWNLOAD

    else -> ModelCardClickAction.NAVIGATE_LOCAL
}

/** Long-press enters selection mode only for installed local models. */
fun shouldEnterSelection(
    model: Model,
    remoteActive: Boolean,
    isSelectionMode: Boolean,
): Boolean = !remoteActive && model.isDownloaded && !isSelectionMode

/**
 * Small state holder for screen-level model-list actions that outlive a single
 * card recomposition (currently the pending download confirmation), paired with
 * the pure resolvers above so the branching rules stay unit-testable.
 */
class ModelListActionsStateHolder {
    var downloadConfirmModel by mutableStateOf<Model?>(null)
        private set

    fun requestDownloadConfirm(model: Model) {
        downloadConfirmModel = model
    }

    fun dismissDownloadConfirm() {
        downloadConfirmModel = null
    }

    /** Closes the dialog and returns the model whose download was confirmed. */
    fun consumeDownloadConfirm(): Model? {
        val model = downloadConfirmModel ?: return null
        downloadConfirmModel = null
        return model
    }
}
