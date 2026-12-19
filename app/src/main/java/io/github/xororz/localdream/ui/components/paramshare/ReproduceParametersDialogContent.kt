package io.github.xororz.localdream.ui.components.paramshare

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.res.stringResource
import io.github.xororz.localdream.R
import io.github.xororz.localdream.ui.screens.GenerationParameters
import io.github.xororz.localdream.utils.ParamShareField

@Composable
internal fun ReproduceParametersDialogContent(
    params: GenerationParameters,
    onApply: (selected: Set<ParamShareField>) -> Unit,
    onDismiss: () -> Unit,
) {
    val available = remember(params) { shareableFields(params) }
    val selection = remember(params) {
        mutableStateOf(FieldSelectionState.allSelected(available))
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.reproduce_params_title)) },
        text = {
            ParamShareDialogColumn(hintRes = R.string.reproduce_params_hint) {
                ParamShareFieldList(
                    fields = available,
                    selected = selection.value.selected,
                    previewFor = { field -> formatReproduceFieldPreview(field, params) },
                    onToggle = { field -> selection.value = selection.value.toggle(field) },
                )
            }
        },
        confirmButton = {
            SelectionConfirmRow(
                available = available,
                selected = selection.value.selected,
                confirmLabelRes = R.string.import_apply,
                onToggleAll = {
                    selection.value = selection.value.toggleAll(available)
                },
                onDismiss = onDismiss,
                onConfirm = { onApply(selection.value.selected) },
            )
        },
    )
}
