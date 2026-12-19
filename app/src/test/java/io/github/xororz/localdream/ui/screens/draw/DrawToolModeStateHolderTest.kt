package io.github.xororz.localdream.ui.screens.draw

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DrawToolModeStateHolderTest {
    @Test
    fun defaults_haveAllModesOffAndNoPreview() {
        val holder = DrawToolModeStateHolder()
        assertFalse(holder.eraserMode)
        assertFalse(holder.pickerMode)
        assertFalse(holder.zoomMode)
        assertFalse(holder.touchpadMode)
        assertEquals(CloneMode.OFF, holder.cloneMode)
        assertFalse(holder.adjustingBrush)
        assertFalse(holder.showPreview)
    }

    @Test
    fun eraserPickerAndZoom_enableExclusivelyAndCancelCloneMode() {
        val holder = DrawToolModeStateHolder()

        holder.updateEraserMode(true)
        assertTrue(holder.eraserMode)
        assertFalse(holder.pickerMode)
        assertFalse(holder.zoomMode)
        assertEquals(CloneMode.OFF, holder.cloneMode)

        holder.updatePickerMode(true)
        assertFalse(holder.eraserMode)
        assertTrue(holder.pickerMode)
        assertFalse(holder.zoomMode)
        assertEquals(CloneMode.OFF, holder.cloneMode)

        holder.updateZoomMode(true)
        assertFalse(holder.eraserMode)
        assertFalse(holder.pickerMode)
        assertTrue(holder.zoomMode)
        assertEquals(CloneMode.OFF, holder.cloneMode)

        holder.updateEraserMode(true)
        assertTrue(holder.eraserMode)
        assertFalse(holder.zoomMode)
    }

    @Test
    fun enablingToolFromCloneDrawing_cancelsCloneMode() {
        val holder = DrawToolModeStateHolder()

        // OFF -> SELECTING -> DRAWING requires two clicks: enter then confirm the crop.
        fun enterCloneDrawing() {
            holder.toggleCloneMode(confirmSelection = { true })
            holder.toggleCloneMode(confirmSelection = { true })
            assertEquals(CloneMode.DRAWING, holder.cloneMode)
        }

        enterCloneDrawing()
        holder.updateEraserMode(true)
        assertEquals(CloneMode.OFF, holder.cloneMode)
        assertTrue(holder.eraserMode)

        enterCloneDrawing()
        holder.updatePickerMode(true)
        assertEquals(CloneMode.OFF, holder.cloneMode)
        assertTrue(holder.pickerMode)

        enterCloneDrawing()
        holder.updateZoomMode(true)
        assertEquals(CloneMode.OFF, holder.cloneMode)
        assertTrue(holder.zoomMode)
    }

    @Test
    fun disablingOneMode_leavesOtherModesAndTouchpadUntouched() {
        val holder = DrawToolModeStateHolder()
        holder.updateTouchpadMode(true)
        holder.updateEraserMode(true)
        holder.updateEraserMode(false)
        assertFalse(holder.eraserMode)
        assertTrue(holder.touchpadMode)

        holder.updatePickerMode(true)
        holder.updatePickerMode(false)
        assertFalse(holder.pickerMode)
        assertTrue(holder.touchpadMode)

        holder.updateZoomMode(true)
        holder.updateZoomMode(false)
        assertFalse(holder.zoomMode)
        assertTrue(holder.touchpadMode)

        // Enabling the touchpad is independent from the mutually exclusive tools.
        holder.updatePickerMode(true)
        holder.updateTouchpadMode(false)
        holder.updateTouchpadMode(true)
        assertTrue(holder.touchpadMode)
        assertTrue(holder.pickerMode)
    }

    @Test
    fun showPreview_tracksTouchpadBrushAdjustmentAndCloneSelection() {
        val holder = DrawToolModeStateHolder()
        holder.updateTouchpadMode(true)
        assertTrue(holder.showPreview)
        holder.updateTouchpadMode(false)
        assertFalse(holder.showPreview)

        holder.updateAdjustingBrush(true)
        assertTrue(holder.showPreview)
        holder.updateAdjustingBrush(false)
        assertFalse(holder.showPreview)

        holder.toggleCloneMode(confirmSelection = { false })
        assertEquals(CloneMode.SELECTING, holder.cloneMode)
        assertTrue(holder.showPreview)

        holder.toggleCloneMode(confirmSelection = { true })
        assertEquals(CloneMode.DRAWING, holder.cloneMode)
        assertFalse(holder.showPreview)

        holder.updateTouchpadMode(true)
        assertTrue(holder.showPreview)
    }

    @Test
    fun toggleCloneMode_cyclesThroughSelectionConfirmationAndCleanup() {
        val holder = DrawToolModeStateHolder()
        var confirmCalls = 0
        var confirmResult = false
        var clearedCalls = 0

        holder.updateZoomMode(true)
        holder.toggleCloneMode(
            confirmSelection = {
                confirmCalls++
                confirmResult
            },
            onCloneCleared = { clearedCalls++ },
        )
        assertEquals(CloneMode.SELECTING, holder.cloneMode)
        assertFalse(holder.zoomMode)
        assertFalse(holder.eraserMode)
        assertFalse(holder.pickerMode)
        assertEquals(0, confirmCalls)
        assertEquals(0, clearedCalls)

        // A failed confirmation keeps the selector active in SELECTING mode.
        holder.toggleCloneMode(
            confirmSelection = {
                confirmCalls++
                confirmResult
            },
            onCloneCleared = { clearedCalls++ },
        )
        assertEquals(CloneMode.SELECTING, holder.cloneMode)
        assertEquals(1, confirmCalls)
        assertEquals(0, clearedCalls)

        // A successful confirmation enters DRAWING.
        confirmResult = true
        holder.toggleCloneMode(
            confirmSelection = {
                confirmCalls++
                confirmResult
            },
            onCloneCleared = { clearedCalls++ },
        )
        assertEquals(CloneMode.DRAWING, holder.cloneMode)
        assertEquals(2, confirmCalls)
        assertEquals(0, clearedCalls)

        // Leaving DRAWING returns to OFF and drops the clone shader.
        holder.toggleCloneMode(
            confirmSelection = {
                confirmCalls++
                confirmResult
            },
            onCloneCleared = { clearedCalls++ },
        )
        assertEquals(CloneMode.OFF, holder.cloneMode)
        assertEquals(2, confirmCalls)
        assertEquals(1, clearedCalls)

        // The cycle can start over from OFF.
        holder.toggleCloneMode(confirmSelection = { true })
        assertEquals(CloneMode.SELECTING, holder.cloneMode)
    }
}
