package io.github.xororz.localdream.ui.screens.historyfilter

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.github.xororz.localdream.data.DeviceFilter
import io.github.xororz.localdream.data.FavoriteFilter
import io.github.xororz.localdream.data.GenerationMode
import io.github.xororz.localdream.data.HistoryFilter

/**
 * Draft and dialog visibility for the history filter sheet. Keeps all filter
 * mutations in one testable place so the sheet composable only wires UI.
 */
@Stable
internal class HistoryFilterSheetState(initialFilter: HistoryFilter) {
    var draft by mutableStateOf(initialFilter)
        private set

    var showDatePicker by mutableStateOf(false)
        private set

    var showModelPicker by mutableStateOf(false)
        private set

    var showSizePicker by mutableStateOf(false)
        private set

    var showSchedulerPicker by mutableStateOf(false)
        private set

    fun toggleMode(mode: GenerationMode) {
        draft = draft.copy(modes = toggleFilterValue(draft.modes, mode))
    }

    fun toggleFavorite(favorite: FavoriteFilter) {
        draft = draft.copy(favorites = toggleFilterValue(draft.favorites, favorite))
    }

    fun toggleDevice(device: DeviceFilter) {
        draft = draft.copy(devices = toggleFilterValue(draft.devices, device))
    }

    fun onPromptChange(text: String) {
        draft = draft.copy(promptSubstring = promptFilterValue(text))
    }

    fun selectDescending() {
        draft = draft.copy(descending = true)
    }

    fun selectAscending() {
        draft = draft.copy(descending = false)
    }

    fun reset(preserveModelIds: Boolean) {
        draft = resetDraft(draft, preserveModelIds)
    }

    fun openDatePicker() {
        showDatePicker = true
    }

    fun dismissDatePicker() {
        showDatePicker = false
    }

    fun confirmDateRange(from: Long?, to: Long?) {
        draft = draft.copy(from = from, to = to)
        showDatePicker = false
    }

    fun clearDateRange() {
        draft = draft.copy(from = null, to = null)
    }

    fun openModelPicker() {
        showModelPicker = true
    }

    fun dismissModelPicker() {
        showModelPicker = false
    }

    fun confirmModelPicker(selected: Set<String>, allItemCount: Int) {
        draft = draft.copy(modelIds = pickerSelectionOverride(selected, allItemCount))
        showModelPicker = false
    }

    fun openSizePicker() {
        showSizePicker = true
    }

    fun dismissSizePicker() {
        showSizePicker = false
    }

    fun confirmSizePicker(selected: Set<String>, allItemCount: Int) {
        draft = draft.copy(sizes = pickerSelectionOverride(selected, allItemCount))
        showSizePicker = false
    }

    fun openSchedulerPicker() {
        showSchedulerPicker = true
    }

    fun dismissSchedulerPicker() {
        showSchedulerPicker = false
    }

    fun confirmSchedulerPicker(selected: Set<String>, allItemCount: Int) {
        draft = draft.copy(schedulers = pickerSelectionOverride(selected, allItemCount))
        showSchedulerPicker = false
    }
}
