package io.github.xororz.localdream.ui.screens.draw

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** What the Done button should do for the current drawing and viewport. */
internal enum class DrawRemainingDoneAction {
    NAVIGATE_BACK,
    SAVE,
    IGNORE,
}

internal fun resolveDrawRemainingDoneAction(
    strokeCount: Int,
    hasViewport: Boolean,
    viewportWidth: Int,
    viewportHeight: Int,
    isSaving: Boolean,
): DrawRemainingDoneAction = when {
    isSaving -> DrawRemainingDoneAction.IGNORE
    strokeCount == 0 -> DrawRemainingDoneAction.NAVIGATE_BACK
    hasViewport && viewportWidth > 0 && viewportHeight > 0 -> DrawRemainingDoneAction.SAVE
    else -> DrawRemainingDoneAction.IGNORE
}

internal fun resolveCloneSelectionCrop(
    hasViewport: Boolean,
    viewportWidth: Int,
    viewportHeight: Int,
    previewOffsetX: Float,
    previewOffsetY: Float,
    bitmapWidth: Int,
    bitmapHeight: Int,
    brushSize: Float,
): CloneCrop? {
    if (!hasViewport || viewportWidth <= 0 || viewportHeight <= 0) return null
    return cloneSelectionCrop(
        pointX = previewOffsetX,
        pointY = previewOffsetY,
        viewportWidth = viewportWidth,
        viewportHeight = viewportHeight,
        bitmapWidth = bitmapWidth,
        bitmapHeight = bitmapHeight,
        brushSize = brushSize,
    )
}

/**
 * Remaining DrawScreen UI state: save progress, dialog visibility and the
 * clear/edit coordination that is not owned by the brush, history, viewport
 * or stroke holders.
 */
@Stable
internal class DrawRemainingStateHolder {
    var isSaving by mutableStateOf(false)
        private set
    var showColorPickerDialog by mutableStateOf(false)
        private set
    var showClearDialog by mutableStateOf(false)
        private set

    fun requestColorPicker() {
        showColorPickerDialog = true
    }

    fun dismissColorPicker() {
        showColorPickerDialog = false
    }

    fun requestClearDialog() {
        showClearDialog = true
    }

    fun dismissClearDialog() {
        showClearDialog = false
    }

    fun confirmClear(clearHistory: () -> Unit, resetViewport: () -> Unit) {
        clearHistory()
        resetViewport()
        showClearDialog = false
    }

    fun resolveDoneAction(
        strokeCount: Int,
        hasViewport: Boolean,
        viewportWidth: Int,
        viewportHeight: Int,
    ): DrawRemainingDoneAction = resolveDrawRemainingDoneAction(
        strokeCount = strokeCount,
        hasViewport = hasViewport,
        viewportWidth = viewportWidth,
        viewportHeight = viewportHeight,
        isSaving = isSaving,
    )

    fun beginSave(): Boolean {
        if (isSaving) return false
        isSaving = true
        return true
    }

    fun finishSave() {
        isSaving = false
    }
}
