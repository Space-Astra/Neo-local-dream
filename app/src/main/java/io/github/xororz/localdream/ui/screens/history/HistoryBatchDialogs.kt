package io.github.xororz.localdream.ui.screens.history

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import io.github.xororz.localdream.R
import io.github.xororz.localdream.ui.screens.BatchSaveProgressDialog
import io.github.xororz.localdream.ui.screens.ModelRunConfirmDialog

/**
 * Batch save/delete confirmations and the non-dismissable save progress dialog
 * for the global history screen. The screen passes counts and visibility from
 * [HistoryScreenState]; the host itself owns no state.
 */
@Composable
internal fun HistoryBatchDialogs(
    selectedCount: Int,
    showSaveDialog: Boolean,
    isBatchSaving: Boolean,
    batchSaveCurrent: Int,
    batchSaveTotal: Int,
    showDeleteDialog: Boolean,
    onConfirmSave: () -> Unit,
    onDismissSave: () -> Unit,
    onConfirmDelete: () -> Unit,
    onDismissDelete: () -> Unit,
) {
    if (showSaveDialog && selectedCount > 0) {
        ModelRunConfirmDialog(
            title = stringResource(R.string.batch_save),
            text = pluralStringResource(
                R.plurals.batch_save_confirm,
                selectedCount,
                selectedCount,
            ),
            confirmText = stringResource(R.string.yes),
            onConfirm = onConfirmSave,
            onDismiss = onDismissSave,
        )
    }

    if (isBatchSaving) {
        BatchSaveProgressDialog(current = batchSaveCurrent, total = batchSaveTotal)
    }

    if (showDeleteDialog && selectedCount > 0) {
        ModelRunConfirmDialog(
            title = stringResource(R.string.batch_delete),
            text = pluralStringResource(
                R.plurals.batch_delete_confirm,
                selectedCount,
                selectedCount,
            ),
            confirmText = stringResource(R.string.delete),
            destructiveConfirm = true,
            onConfirm = onConfirmDelete,
            onDismiss = onDismissDelete,
        )
    }
}
