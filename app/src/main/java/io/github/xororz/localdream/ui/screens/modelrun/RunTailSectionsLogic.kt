package io.github.xororz.localdream.ui.screens.modelrun

import androidx.compose.runtime.Immutable
import io.github.xororz.localdream.ui.screens.GenerationParameters

/** Expanded top-bar title/description text resolved from the selected model. */
@Immutable
internal data class RunTailHeaderContent(
    val title: String,
    val description: String,
)

/** Model name/description with the run screen's legacy fallbacks when no catalog entry exists. */
internal fun resolveRunTailHeaderContent(
    modelName: String?,
    modelDescription: String?,
): RunTailHeaderContent = RunTailHeaderContent(
    title = modelName ?: "Running Model",
    description = modelDescription ?: "",
)

/** Top-bar tab labels in pager order (prompt, result, history). */
internal fun runTailTabLabels(
    promptLabel: String,
    resultLabel: String,
    historyLabel: String,
): List<String> = listOf(promptLabel, resultLabel, historyLabel)

/** Top-bar back arrow behaviour: confirm before interrupting, or leave when idle. */
internal enum class RunTailNavigationAction {
    REQUEST_INTERRUPT,
    EXIT,
}

internal fun resolveRunTailNavigationAction(isRunning: Boolean): RunTailNavigationAction = if (isRunning) {
    RunTailNavigationAction.REQUEST_INTERRUPT
} else {
    RunTailNavigationAction.EXIT
}

/**
 * Derived presentation flags for the result tab's quick actions. Visibility
 * (`show*`) follows the existing capability rules, while enablement follows
 * the idle gate shared by upscale, UltraFix and UltraFix import.
 */
@Immutable
internal data class RunTailResultSectionState(
    val showReportButton: Boolean,
    val showUpscaleButton: Boolean,
    val upscaleEnabled: Boolean,
    val showUltrafixButton: Boolean,
    val ultrafixEnabled: Boolean,
    val ultrafixImportEnabled: Boolean,
    val isFavorite: Boolean?,
)

internal fun resolveRunTailResultSectionState(
    isFilterFlavor: Boolean,
    isRunning: Boolean,
    resultActionsIdle: Boolean,
    runOnCpu: Boolean,
    isRemote: Boolean,
    remoteHasUpscalers: Boolean,
    useImg2img: Boolean,
    isSdxl: Boolean,
    cfg: Float,
    canvasWidth: Int,
    canvasHeight: Int,
    params: GenerationParameters?,
    displayedHistoryId: Long?,
    displayedFavorite: Boolean?,
): RunTailResultSectionState {
    val actionsEnabled = !isRunning && resultActionsIdle
    return RunTailResultSectionState(
        showReportButton = isFilterFlavor,
        showUpscaleButton = canOfferUpscaleAction(
            runOnCpu = runOnCpu,
            isRemote = isRemote,
            remoteHasUpscalers = remoteHasUpscalers,
            params = params,
        ),
        upscaleEnabled = actionsEnabled,
        showUltrafixButton = canOfferUltrafixAction(
            useImg2img = useImg2img,
            isSdxl = isSdxl,
            cfg = cfg,
            params = params,
            canvasWidth = canvasWidth,
            canvasHeight = canvasHeight,
        ),
        ultrafixEnabled = actionsEnabled,
        ultrafixImportEnabled = actionsEnabled,
        isFavorite = if (displayedHistoryId != null) displayedFavorite else null,
    )
}

/** Concrete history-row favorite flip resolved from the displayed result. */
@Immutable
internal data class RunTailFavoriteToggle(
    val historyId: Long,
    val favorite: Boolean,
)

/**
 * Resolves the favorite write for the result tab: both the displayed history
 * row and its current favorite flag are required, and the new value is the
 * opposite of the flag currently shown.
 */
internal fun resolveRunTailFavoriteToggle(
    displayedHistoryId: Long?,
    displayedFavorite: Boolean?,
): RunTailFavoriteToggle? {
    if (displayedHistoryId == null || displayedFavorite == null) return null
    return RunTailFavoriteToggle(
        historyId = displayedHistoryId,
        favorite = !displayedFavorite,
    )
}
