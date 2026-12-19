package io.github.xororz.localdream.ui.screens.draw

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * Canvas tool selection: eraser, eyedropper, zoom, relative touchpad and clone
 * mode. Eraser, picker and zoom are mutually exclusive; enabling one of them
 * also cancels clone mode. Disabling a tool leaves the other modes untouched.
 */
@Stable
class DrawToolModeStateHolder {
    var eraserMode by mutableStateOf(false)
        private set
    var pickerMode by mutableStateOf(false)
        private set
    var zoomMode by mutableStateOf(false)
        private set
    var touchpadMode by mutableStateOf(false)
        private set
    var cloneMode by mutableStateOf(CloneMode.OFF)
        private set
    var adjustingBrush by mutableStateOf(false)
        private set

    val showPreview: Boolean
        get() = touchpadMode || adjustingBrush || cloneMode == CloneMode.SELECTING

    fun updateEraserMode(enabled: Boolean) {
        eraserMode = enabled
        if (enabled) {
            pickerMode = false
            zoomMode = false
            cloneMode = CloneMode.OFF
        }
    }

    fun updatePickerMode(enabled: Boolean) {
        pickerMode = enabled
        if (enabled) {
            eraserMode = false
            zoomMode = false
            cloneMode = CloneMode.OFF
        }
    }

    fun updateZoomMode(enabled: Boolean) {
        zoomMode = enabled
        if (enabled) {
            eraserMode = false
            pickerMode = false
            cloneMode = CloneMode.OFF
        }
    }

    fun updateTouchpadMode(enabled: Boolean) {
        touchpadMode = enabled
    }

    fun updateAdjustingBrush(adjusting: Boolean) {
        adjustingBrush = adjusting
    }

    /**
     * OFF -> SELECTING -> DRAWING -> OFF. Leaving SELECTING only enters DRAWING
     * when [confirmSelection] succeeds (a valid clone crop was captured);
     * leaving DRAWING invokes [onCloneCleared] so the caller can drop the shader.
     */
    fun toggleCloneMode(
        confirmSelection: () -> Boolean,
        onCloneCleared: () -> Unit = {},
    ) {
        when (cloneMode) {
            CloneMode.OFF -> {
                cloneMode = CloneMode.SELECTING
                eraserMode = false
                pickerMode = false
                zoomMode = false
            }

            CloneMode.SELECTING -> {
                if (confirmSelection()) cloneMode = CloneMode.DRAWING
            }

            CloneMode.DRAWING -> {
                cloneMode = CloneMode.OFF
                onCloneCleared()
            }
        }
    }
}
