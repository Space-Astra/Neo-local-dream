package io.github.xororz.localdream.ui.screens.draw

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DrawRemainingStateHolderTest {
    @Test
    fun defaults_haveNoSavingAndNoDialogs() {
        val holder = DrawRemainingStateHolder()

        assertFalse(holder.isSaving)
        assertFalse(holder.showColorPickerDialog)
        assertFalse(holder.showClearDialog)
    }

    @Test
    fun dialogRequestsAndDismissals_areIndependent() {
        val holder = DrawRemainingStateHolder()

        holder.requestColorPicker()
        assertTrue(holder.showColorPickerDialog)
        assertFalse(holder.showClearDialog)

        holder.requestClearDialog()
        assertTrue(holder.showColorPickerDialog)
        assertTrue(holder.showClearDialog)

        holder.dismissColorPicker()
        assertFalse(holder.showColorPickerDialog)
        assertTrue(holder.showClearDialog)

        holder.dismissClearDialog()
        assertFalse(holder.showColorPickerDialog)
        assertFalse(holder.showClearDialog)
    }

    @Test
    fun confirmClear_runsHistoryThenViewportThenHidesDialog() {
        val holder = DrawRemainingStateHolder()
        holder.requestClearDialog()
        val events = mutableListOf<String>()

        holder.confirmClear(
            clearHistory = {
                assertTrue(holder.showClearDialog)
                events += "history"
            },
            resetViewport = {
                assertTrue(holder.showClearDialog)
                events += "viewport"
            },
        )

        assertEquals(listOf("history", "viewport"), events)
        assertFalse(holder.showClearDialog)
    }

    @Test
    fun doneAction_emptyHistoryNavigatesBackEvenWithoutViewport() {
        assertEquals(
            DrawRemainingDoneAction.NAVIGATE_BACK,
            resolveDrawRemainingDoneAction(
                strokeCount = 0,
                hasViewport = false,
                viewportWidth = 0,
                viewportHeight = 0,
                isSaving = false,
            ),
        )
        assertEquals(
            DrawRemainingDoneAction.NAVIGATE_BACK,
            resolveDrawRemainingDoneAction(
                strokeCount = 0,
                hasViewport = true,
                viewportWidth = 400,
                viewportHeight = 800,
                isSaving = false,
            ),
        )
    }

    @Test
    fun doneAction_withStrokesRequiresValidViewportToSave() {
        assertEquals(
            DrawRemainingDoneAction.SAVE,
            resolveDrawRemainingDoneAction(
                strokeCount = 1,
                hasViewport = true,
                viewportWidth = 400,
                viewportHeight = 800,
                isSaving = false,
            ),
        )
        assertEquals(
            DrawRemainingDoneAction.IGNORE,
            resolveDrawRemainingDoneAction(1, hasViewport = false, viewportWidth = 400, viewportHeight = 800, isSaving = false),
        )
        assertEquals(
            DrawRemainingDoneAction.IGNORE,
            resolveDrawRemainingDoneAction(1, hasViewport = true, viewportWidth = 0, viewportHeight = 800, isSaving = false),
        )
        assertEquals(
            DrawRemainingDoneAction.IGNORE,
            resolveDrawRemainingDoneAction(1, hasViewport = true, viewportWidth = 400, viewportHeight = 0, isSaving = false),
        )
        assertEquals(
            DrawRemainingDoneAction.IGNORE,
            resolveDrawRemainingDoneAction(1, hasViewport = true, viewportWidth = -1, viewportHeight = 800, isSaving = false),
        )
    }

    @Test
    fun doneAction_ignoresInputWhileSaving() {
        assertEquals(
            DrawRemainingDoneAction.IGNORE,
            resolveDrawRemainingDoneAction(0, hasViewport = true, viewportWidth = 400, viewportHeight = 800, isSaving = true),
        )
        assertEquals(
            DrawRemainingDoneAction.IGNORE,
            resolveDrawRemainingDoneAction(2, hasViewport = true, viewportWidth = 400, viewportHeight = 800, isSaving = true),
        )
    }

    @Test
    fun beginSave_isIdempotentUntilFinished() {
        val holder = DrawRemainingStateHolder()

        assertTrue(holder.beginSave())
        assertTrue(holder.isSaving)
        assertFalse(holder.beginSave())
        assertTrue(holder.isSaving)

        holder.finishSave()
        assertFalse(holder.isSaving)
        assertTrue(holder.beginSave())
        assertTrue(holder.isSaving)
        holder.finishSave()
    }

    @Test
    fun holderResolveDoneAction_tracksSavingState() {
        val holder = DrawRemainingStateHolder()

        assertEquals(DrawRemainingDoneAction.SAVE, holder.resolveDoneAction(2, true, 400, 800))
        assertTrue(holder.beginSave())
        assertEquals(DrawRemainingDoneAction.IGNORE, holder.resolveDoneAction(0, true, 400, 800))
        holder.finishSave()
        assertEquals(DrawRemainingDoneAction.NAVIGATE_BACK, holder.resolveDoneAction(0, false, 0, 0))
    }

    @Test
    fun cloneSelectionCrop_returnsNullWithoutValidViewport() {
        assertNull(
            resolveCloneSelectionCrop(
                hasViewport = false,
                viewportWidth = 400,
                viewportHeight = 800,
                previewOffsetX = 200f,
                previewOffsetY = 400f,
                bitmapWidth = 400,
                bitmapHeight = 800,
                brushSize = 60f,
            ),
        )
        assertNull(
            resolveCloneSelectionCrop(
                hasViewport = true,
                viewportWidth = 0,
                viewportHeight = 800,
                previewOffsetX = 200f,
                previewOffsetY = 400f,
                bitmapWidth = 400,
                bitmapHeight = 800,
                brushSize = 60f,
            ),
        )
        assertNull(
            resolveCloneSelectionCrop(
                hasViewport = true,
                viewportWidth = 400,
                viewportHeight = 0,
                previewOffsetX = 200f,
                previewOffsetY = 400f,
                bitmapWidth = 400,
                bitmapHeight = 800,
                brushSize = 60f,
            ),
        )
    }

    @Test
    fun cloneSelectionCrop_mapsPreviewPointIntoBitmapCrop() {
        val crop = resolveCloneSelectionCrop(
            hasViewport = true,
            viewportWidth = 1000,
            viewportHeight = 500,
            previewOffsetX = 500f,
            previewOffsetY = 250f,
            bitmapWidth = 400,
            bitmapHeight = 200,
            brushSize = 60f,
        )

        assertEquals(CloneCrop(188, 88, 24, 24, 2.5f, 0f, 0f), crop)
    }

    @Test
    fun cloneSelectionCrop_preservesLetterboxOffset() {
        val crop = resolveCloneSelectionCrop(
            hasViewport = true,
            viewportWidth = 1000,
            viewportHeight = 500,
            previewOffsetX = 500f,
            previewOffsetY = 250f,
            bitmapWidth = 200,
            bitmapHeight = 200,
            brushSize = 60f,
        )

        assertEquals(CloneCrop(88, 88, 24, 24, 2.5f, 250f, 0f), crop)
    }
}
