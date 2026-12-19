package io.github.xororz.localdream.ui.screens.modelrun

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.github.xororz.localdream.data.HistoryFilter
import io.github.xororz.localdream.data.Resolution
import io.github.xororz.localdream.ui.screens.GenerationParameters
import kotlin.math.abs

/**
 * Immutable snapshot of the run screen's dialog/panel wiring slice: history
 * filter sheet + filter, advanced settings sheet, custom aspect ratio dialog,
 * parameter quick-edit sheet, GPU warning, reset confirmation, resolution
 * switch confirmation, available resolutions and the reproduce dialog.
 */
@Immutable
data class RunScreenDialogsState(
    val historyFilter: HistoryFilter = HistoryFilter(),
    val showHistoryFilterSheet: Boolean = false,
    val showAdvancedSettings: Boolean = false,
    val showCustomAspectRatioDialog: Boolean = false,
    val quickEditField: QuickParameterField? = null,
    val showOpenClWarningDialog: Boolean = false,
    val showResetConfirmDialog: Boolean = false,
    val showResolutionChangeDialog: Boolean = false,
    val pendingResolution: Resolution? = null,
    val availableResolutions: List<Resolution> = emptyList(),
    val reproduceParams: GenerationParameters? = null,
) {
    val isReproduceDialogVisible: Boolean
        get() = reproduceParams != null
}

/** A resolution switch is only proposed while idle and when the canvas really changes. */
fun shouldRequestResolutionChange(
    isRunning: Boolean,
    currentWidth: Int,
    currentHeight: Int,
    resolution: Resolution,
): Boolean = !isRunning && (resolution.width != currentWidth || resolution.height != currentHeight)

/**
 * Mirrors the original ratio-delta rule (0.01 tolerance) that invalidates the
 * img2img base image when the canvas aspect changes.
 */
fun resolutionChangesAspectRatio(
    currentWidth: Int,
    currentHeight: Int,
    resolution: Resolution,
): Boolean {
    val oldRatio = if (currentHeight > 0) currentWidth.toFloat() / currentHeight.toFloat() else 1f
    val newRatio = if (resolution.height > 0) {
        resolution.width.toFloat() / resolution.height.toFloat()
    } else {
        1f
    }
    return abs(oldRatio - newRatio) > 0.01f
}

/**
 * Owns the run screen's parameter-panel and history/reproduce dialog
 * visibility plus the history filter. Composables stay stateless: every
 * transition goes through a method here so the linkage rules (size chip opens
 * advanced settings, geometry edits are ignored while running, confirming a
 * resolution closes the advanced sheet, ...) can be exercised on the JVM.
 */
@Stable
class RunScreenDialogsStateHolder(initialModelId: String) {
    var state by mutableStateOf(
        RunScreenDialogsState(historyFilter = HistoryFilter(modelIds = setOf(initialModelId))),
    )
        private set

    // --- History filter sheet ---

    fun openHistoryFilter() {
        state = state.copy(showHistoryFilterSheet = true)
    }

    /** Inline filter edits from the history page keep the sheet closed. */
    fun updateHistoryFilter(filter: HistoryFilter) {
        state = state.copy(historyFilter = filter)
    }

    fun applyHistoryFilter(filter: HistoryFilter) {
        state = state.copy(historyFilter = filter, showHistoryFilterSheet = false)
    }

    fun dismissHistoryFilter() {
        state = state.copy(showHistoryFilterSheet = false)
    }

    // --- Prompt-page parameter panels ---

    fun openAdvancedSettings() {
        state = state.copy(showAdvancedSettings = true)
    }

    fun dismissAdvancedSettings() {
        state = state.copy(showAdvancedSettings = false)
    }

    /** The size chip has no quick editor and opens the full advanced dialog instead. */
    fun onParameterChipClick(field: QuickParameterField) {
        state = if (field == QuickParameterField.SIZE) {
            state.copy(showAdvancedSettings = true)
        } else {
            state.copy(quickEditField = field)
        }
    }

    fun dismissQuickEdit() {
        state = state.copy(quickEditField = null)
    }

    fun requestCustomAspectRatio(isRunning: Boolean): Boolean {
        if (isRunning) return false
        state = state.copy(showCustomAspectRatioDialog = true)
        return true
    }

    fun dismissCustomAspectRatio() {
        state = state.copy(showCustomAspectRatioDialog = false)
    }

    fun openOpenClWarning() {
        state = state.copy(showOpenClWarningDialog = true)
    }

    /**
     * Confirms the GPU runtime warning; returns true only while the warning was
     * still pending so the caller enables OpenCL exactly once.
     */
    fun confirmOpenClWarning(): Boolean {
        val wasVisible = state.showOpenClWarningDialog
        state = state.copy(showOpenClWarningDialog = false)
        return wasVisible
    }

    fun dismissOpenClWarning() {
        state = state.copy(showOpenClWarningDialog = false)
    }

    fun requestReset() {
        state = state.copy(showResetConfirmDialog = true)
    }

    fun confirmReset() {
        state = state.copy(showResetConfirmDialog = false)
    }

    fun dismissReset() {
        state = state.copy(showResetConfirmDialog = false)
    }

    fun requestResolutionChange(
        isRunning: Boolean,
        currentWidth: Int,
        currentHeight: Int,
        resolution: Resolution,
    ): Boolean {
        if (!shouldRequestResolutionChange(isRunning, currentWidth, currentHeight, resolution)) {
            return false
        }
        state = state.copy(
            showResolutionChangeDialog = true,
            pendingResolution = resolution,
        )
        return true
    }

    /**
     * Closes the resolution confirmation and the advanced sheet, returning the
     * resolution that was confirmed (null when nothing was pending).
     */
    fun confirmResolutionChange(): Resolution? {
        val resolution = state.pendingResolution
        state = state.copy(
            showResolutionChangeDialog = false,
            pendingResolution = null,
            showAdvancedSettings = false,
        )
        return resolution
    }

    fun dismissResolutionChange() {
        state = state.copy(
            showResolutionChangeDialog = false,
            pendingResolution = null,
        )
    }

    fun onAvailableResolutionsLoaded(resolutions: List<Resolution>) {
        state = state.copy(availableResolutions = resolutions)
    }

    // --- Reproduce parameters dialog ---

    fun requestReproduce(params: GenerationParameters) {
        state = state.copy(reproduceParams = params)
    }

    fun dismissReproduce() {
        state = state.copy(reproduceParams = null)
    }
}
