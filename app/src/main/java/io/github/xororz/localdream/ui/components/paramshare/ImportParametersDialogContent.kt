package io.github.xororz.localdream.ui.components.paramshare

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.xororz.localdream.R
import io.github.xororz.localdream.utils.ImportedParams
import io.github.xororz.localdream.utils.ParamShareField

@Composable
internal fun ImportParametersDialogContent(
    imported: ImportedParams,
    clearClipboardInitial: Boolean,
    onClearClipboardChanged: (Boolean) -> Unit,
    onApply: (selected: Set<ParamShareField>, clearClipboard: Boolean) -> Unit,
    onDismiss: (clearClipboard: Boolean) -> Unit,
) {
    val available = remember(imported) { imported.availableFields().toList() }
    val selection = remember(imported) {
        mutableStateOf(FieldSelectionState.allSelected(available))
    }
    var clearClipboard by remember(clearClipboardInitial) {
        mutableStateOf(clearClipboardInitial)
    }

    AlertDialog(
        onDismissRequest = { onDismiss(clearClipboard) },
        title = { Text(stringResource(R.string.import_params_title)) },
        text = {
            ParamShareDialogColumn(hintRes = R.string.import_params_hint) {
                ParamShareFieldList(
                    fields = available,
                    selected = selection.value.selected,
                    previewFor = { field -> formatImportedFieldPreview(field, imported) },
                    onToggle = { field -> selection.value = selection.value.toggle(field) },
                )
                Spacer(modifier = Modifier.height(4.dp))
                SwitchRow(
                    title = stringResource(R.string.import_clear_clipboard),
                    hint = stringResource(R.string.import_clear_clipboard_hint),
                    checked = clearClipboard,
                    onCheckedChange = {
                        clearClipboard = it
                        onClearClipboardChanged(it)
                    },
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onApply(selection.value.selected, clearClipboard) },
                enabled = selection.value.canConfirm,
            ) {
                Text(stringResource(R.string.import_apply))
            }
        },
        dismissButton = {
            TextButton(onClick = { onDismiss(clearClipboard) }) {
                Text(stringResource(R.string.cancel))
            }
        },
    )
}
