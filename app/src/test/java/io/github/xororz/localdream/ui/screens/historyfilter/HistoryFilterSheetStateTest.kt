package io.github.xororz.localdream.ui.screens.historyfilter

import io.github.xororz.localdream.data.DeviceFilter
import io.github.xororz.localdream.data.FavoriteFilter
import io.github.xororz.localdream.data.GenerationMode
import io.github.xororz.localdream.data.HistoryFilter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HistoryFilterSheetStateTest {
    @Test
    fun initialState_seedsDraftAndKeepsAllDialogsClosed() {
        val initial = HistoryFilter(modelIds = setOf("model_a"), promptSubstring = "cat")
        val state = HistoryFilterSheetState(initial)
        assertEquals(initial, state.draft)
        assertFalse(state.showDatePicker)
        assertFalse(state.showModelPicker)
        assertFalse(state.showSizePicker)
        assertFalse(state.showSchedulerPicker)
    }

    @Test
    fun toggleMode_addsRemovesAndClearsModeFilterWithoutTouchingOtherFields() {
        val state = HistoryFilterSheetState(HistoryFilter(promptSubstring = "cat"))

        state.toggleMode(GenerationMode.TXT2IMG)
        assertEquals(setOf(GenerationMode.TXT2IMG), state.draft.modes)

        state.toggleMode(GenerationMode.INPAINT)
        assertEquals(setOf(GenerationMode.TXT2IMG, GenerationMode.INPAINT), state.draft.modes)

        state.toggleMode(GenerationMode.TXT2IMG)
        assertEquals(setOf(GenerationMode.INPAINT), state.draft.modes)

        state.toggleMode(GenerationMode.INPAINT)
        assertNull(state.draft.modes)
        assertEquals("cat", state.draft.promptSubstring)
    }

    @Test
    fun toggleFavoriteAndDevice_updateTheirOwnFilters() {
        val state = HistoryFilterSheetState(HistoryFilter())

        state.toggleFavorite(FavoriteFilter.FAVORITE)
        state.toggleFavorite(FavoriteFilter.NOT_FAVORITE)
        assertEquals(setOf(FavoriteFilter.FAVORITE, FavoriteFilter.NOT_FAVORITE), state.draft.favorites)

        state.toggleFavorite(FavoriteFilter.FAVORITE)
        assertEquals(setOf(FavoriteFilter.NOT_FAVORITE), state.draft.favorites)
        state.toggleFavorite(FavoriteFilter.NOT_FAVORITE)
        assertNull(state.draft.favorites)

        state.toggleDevice(DeviceFilter.NPU)
        state.toggleDevice(DeviceFilter.GPU)
        assertEquals(setOf(DeviceFilter.NPU, DeviceFilter.GPU), state.draft.devices)
        state.toggleDevice(DeviceFilter.NPU)
        assertEquals(setOf(DeviceFilter.GPU), state.draft.devices)
        state.toggleDevice(DeviceFilter.GPU)
        assertNull(state.draft.devices)
    }

    @Test
    fun selectDescendingAndAscending_updateSortOrder() {
        val state = HistoryFilterSheetState(HistoryFilter())
        assertTrue(state.draft.descending)

        state.selectAscending()
        assertFalse(state.draft.descending)

        state.selectDescending()
        assertTrue(state.draft.descending)
    }

    @Test
    fun onPromptChange_storesTextAndClearsBlankInput() {
        val state = HistoryFilterSheetState(HistoryFilter())

        state.onPromptChange("cat")
        assertEquals("cat", state.draft.promptSubstring)

        state.onPromptChange("   ")
        assertNull(state.draft.promptSubstring)
    }

    @Test
    fun datePicker_opensConfirmsDismissesAndClearsRange() {
        val state = HistoryFilterSheetState(HistoryFilter())

        state.openDatePicker()
        assertTrue(state.showDatePicker)
        state.dismissDatePicker()
        assertFalse(state.showDatePicker)

        state.openDatePicker()
        state.confirmDateRange(from = 100L, to = 200L)
        assertFalse(state.showDatePicker)
        assertEquals(100L, state.draft.from)
        assertEquals(200L, state.draft.to)

        state.openDatePicker()
        state.dismissDatePicker()
        assertEquals(100L, state.draft.from)
        assertEquals(200L, state.draft.to)

        state.clearDateRange()
        assertNull(state.draft.from)
        assertNull(state.draft.to)
    }

    @Test
    fun modelPicker_opensConfirmsDismissesAndCollapsesFullSelection() {
        val state = HistoryFilterSheetState(HistoryFilter())

        state.openModelPicker()
        assertTrue(state.showModelPicker)
        state.confirmModelPicker(setOf("model_a", "model_b"), allItemCount = 2)
        assertFalse(state.showModelPicker)
        assertNull(state.draft.modelIds)

        state.openModelPicker()
        state.confirmModelPicker(setOf("model_a"), allItemCount = 2)
        assertEquals(setOf("model_a"), state.draft.modelIds)

        state.openModelPicker()
        state.confirmModelPicker(emptySet(), allItemCount = 2)
        assertNull(state.draft.modelIds)

        state.openModelPicker()
        state.confirmModelPicker(setOf("model_a"), allItemCount = 2)
        state.openModelPicker()
        state.dismissModelPicker()
        assertFalse(state.showModelPicker)
        assertEquals(setOf("model_a"), state.draft.modelIds)
    }

    @Test
    fun sizePicker_opensConfirmsDismissesAndCollapsesFullSelection() {
        val state = HistoryFilterSheetState(HistoryFilter())

        state.openSizePicker()
        assertTrue(state.showSizePicker)
        state.confirmSizePicker(setOf("512x512"), allItemCount = 2)
        assertFalse(state.showSizePicker)
        assertEquals(setOf("512x512"), state.draft.sizes)

        state.openSizePicker()
        state.dismissSizePicker()
        assertFalse(state.showSizePicker)
        assertEquals(setOf("512x512"), state.draft.sizes)

        state.openSizePicker()
        state.confirmSizePicker(setOf("512x512", "1024x1024"), allItemCount = 2)
        assertNull(state.draft.sizes)
    }

    @Test
    fun schedulerPicker_opensConfirmsDismissesAndCollapsesFullSelection() {
        val state = HistoryFilterSheetState(HistoryFilter())

        state.openSchedulerPicker()
        assertTrue(state.showSchedulerPicker)
        state.confirmSchedulerPicker(setOf("euler"), allItemCount = 2)
        assertFalse(state.showSchedulerPicker)
        assertEquals(setOf("euler"), state.draft.schedulers)

        state.openSchedulerPicker()
        state.dismissSchedulerPicker()
        assertFalse(state.showSchedulerPicker)
        assertEquals(setOf("euler"), state.draft.schedulers)

        state.openSchedulerPicker()
        state.confirmSchedulerPicker(emptySet(), allItemCount = 2)
        assertNull(state.draft.schedulers)
    }

    @Test
    fun reset_preservesModelIdsWhenRequested() {
        val state = HistoryFilterSheetState(fullFilter())
        state.reset(preserveModelIds = true)
        assertEquals(HistoryFilter(modelIds = setOf("model_a")), state.draft)
    }

    @Test
    fun reset_clearsModelIdsWhenNotPreserved() {
        val state = HistoryFilterSheetState(fullFilter())
        state.reset(preserveModelIds = false)
        assertEquals(HistoryFilter(), state.draft)
    }

    private fun fullFilter() = HistoryFilter(
        modelIds = setOf("model_a"),
        modes = setOf(GenerationMode.TXT2IMG),
        from = 100L,
        to = 200L,
        sizes = setOf("512x512"),
        schedulers = setOf("euler"),
        devices = setOf(DeviceFilter.NPU),
        promptSubstring = "cat",
        favorites = setOf(FavoriteFilter.FAVORITE),
        descending = false,
    )
}
