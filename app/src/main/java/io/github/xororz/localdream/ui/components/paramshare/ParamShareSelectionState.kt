package io.github.xororz.localdream.ui.components.paramshare

import androidx.compose.runtime.Immutable
import io.github.xororz.localdream.utils.ParamShareField

/** Returns the default selection: every offered field. */
internal fun initialFieldSelection(
    available: Collection<ParamShareField>,
): Set<ParamShareField> = available.toSet()

/** Adds [field] when absent, removes it when present. */
internal fun toggleFieldSelection(
    selected: Set<ParamShareField>,
    field: ParamShareField,
): Set<ParamShareField> = if (field in selected) selected - field else selected + field

/** Mirrors the dialogs' original size comparison for the all-selected state. */
internal fun areAllFieldsSelected(
    selected: Set<ParamShareField>,
    available: Collection<ParamShareField>,
): Boolean = selected.size == available.size

/** Clears the selection when everything is selected, otherwise selects all offered fields. */
internal fun toggleAllFieldSelection(
    selected: Set<ParamShareField>,
    available: Collection<ParamShareField>,
): Set<ParamShareField> = if (areAllFieldsSelected(selected, available)) emptySet() else available.toSet()

/** Immutable checked-field state shared by the share, reproduce and import dialogs. */
@Immutable
internal data class FieldSelectionState(
    val selected: Set<ParamShareField>,
) {
    val canConfirm: Boolean get() = selected.isNotEmpty()

    fun toggle(field: ParamShareField): FieldSelectionState = FieldSelectionState(toggleFieldSelection(selected, field))

    fun toggleAll(available: Collection<ParamShareField>): FieldSelectionState = FieldSelectionState(toggleAllFieldSelection(selected, available))

    companion object {
        fun allSelected(available: Collection<ParamShareField>): FieldSelectionState = FieldSelectionState(initialFieldSelection(available))
    }
}
