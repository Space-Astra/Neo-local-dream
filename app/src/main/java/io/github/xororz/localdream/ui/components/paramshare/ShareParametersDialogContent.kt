package io.github.xororz.localdream.ui.components.paramshare

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.xororz.localdream.R
import io.github.xororz.localdream.utils.ParamShareField

@Composable
internal fun ShareParametersDialogContent(
    availableFields: List<ParamShareField>,
    fieldPreview: (ParamShareField) -> String?,
    useBase64Initial: Boolean,
    onUseBase64Changed: (Boolean) -> Unit,
    onConfirm: (selected: Set<ParamShareField>, useBase64: Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    val selection = remember {
        mutableStateOf(FieldSelectionState.allSelected(availableFields))
    }
    var useBase64 by remember(useBase64Initial) { mutableStateOf(useBase64Initial) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.share_params_title)) },
        text = {
            ParamShareDialogColumn(hintRes = R.string.share_params_hint) {
                ParamShareFieldList(
                    fields = availableFields,
                    selected = selection.value.selected,
                    previewFor = fieldPreview,
                    onToggle = { field -> selection.value = selection.value.toggle(field) },
                )
                Spacer(modifier = Modifier.height(4.dp))
                SwitchRow(
                    title = stringResource(R.string.share_use_base64),
                    hint = stringResource(R.string.share_use_base64_hint),
                    checked = useBase64,
                    onCheckedChange = {
                        useBase64 = it
                        onUseBase64Changed(it)
                    },
                )
            }
        },
        confirmButton = {
            SelectionConfirmRow(
                available = availableFields,
                selected = selection.value.selected,
                confirmLabelRes = R.string.share_copy_to_clipboard,
                onToggleAll = {
                    selection.value = selection.value.toggleAll(availableFields)
                },
                onDismiss = onDismiss,
                onConfirm = { onConfirm(selection.value.selected, useBase64) },
            )
        },
    )
}
