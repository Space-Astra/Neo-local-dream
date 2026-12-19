package io.github.xororz.localdream.ui.screens.historyfilter

import io.github.xororz.localdream.data.HistoryFilter

private const val MILLIS_PER_DAY = 86_400_000L

/** Toggles one value in an optional multi-select set; an empty result collapses back to null ("all"). */
internal fun <T> toggleFilterValue(current: Set<T>?, value: T): Set<T>? {
    val selected = current ?: emptySet()
    val next = if (value in selected) selected - value else selected + value
    return next.ifEmpty { null }
}

/** Opens a picker with the current override, or every known item when no override is set. */
internal fun pickerInitialSelection(selected: Set<String>?, allItems: Collection<String>): Set<String> = selected ?: allItems.toSet()

/** Collapses a picker confirmation: all items or nothing both mean "no override". */
internal fun pickerSelectionOverride(selected: Set<String>, allItemCount: Int): Set<String>? = if (selected.size == allItemCount) null else selected.ifEmpty { null }

/** Reset keeps only the model scope when the surrounding screen owns model selection. */
internal fun resetDraft(current: HistoryFilter, preserveModelIds: Boolean): HistoryFilter = if (preserveModelIds) HistoryFilter(modelIds = current.modelIds) else HistoryFilter()

/** Whether the picker's select-all button should currently act as "reset". */
internal fun isEveryItemSelected(selected: Set<String>, allItems: Collection<String>): Boolean = allItems.isNotEmpty() && selected.size == allItems.size

/** Select-all button flips between every item and none. */
internal fun toggleAllItems(selected: Set<String>, allItems: Collection<String>): Set<String> = if (isEveryItemSelected(selected, allItems)) emptySet() else allItems.toSet()

/** Toggles a single row in the multi-select dialog. */
internal fun togglePickerItem(selected: Set<String>, item: String): Set<String> = if (item in selected) selected - item else selected + item

/** The range picker's end bound is inclusive, so extend the selected end date to its last millisecond. */
internal fun dateRangeEndOfDayMillis(endDateMillis: Long?): Long? = endDateMillis?.plus(MILLIS_PER_DAY - 1)

/** Formats the date-range chip label, falling back to [anyLabel] when neither bound is set. */
internal fun formatDateRangeLabel(
    from: Long?,
    to: Long?,
    format: (Long) -> String,
    anyLabel: String,
): String = if (from != null || to != null) {
    val a = from?.let(format) ?: "—"
    val b = to?.let(format) ?: "—"
    "$a — $b"
} else {
    anyLabel
}

/** Blank prompt input clears the substring filter; non-blank input is stored verbatim. */
internal fun promptFilterValue(text: String): String? = text.ifBlank { null }
