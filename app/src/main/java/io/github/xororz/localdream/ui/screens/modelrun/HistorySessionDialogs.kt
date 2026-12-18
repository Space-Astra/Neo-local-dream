package io.github.xororz.localdream.ui.screens.modelrun

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import io.github.xororz.localdream.R
import io.github.xororz.localdream.data.HistoryItem
import io.github.xororz.localdream.ui.components.GenerationParamsDialog
import io.github.xororz.localdream.ui.screens.ModelRunConfirmDialog

/** Parameters dialog opened from the history detail preview. */
@Composable
internal fun HistoryParametersDialog(
    item: HistoryItem,
    showImg2imgButton: Boolean,
    onShare: () -> Unit,
    onSendToImg2img: () -> Unit,
    onReproduce: () -> Unit,
    onDismiss: () -> Unit,
) {
    GenerationParamsDialog(
        title = stringResource(R.string.generation_params_title),
        params = item.params,
        modelId = item.modelId,
        displayMode = item.mode,
        showImg2imgButton = showImg2imgButton,
        onShare = onShare,
        onSendToImg2img = onSendToImg2img,
        onReproduce = onReproduce,
        onDismiss = onDismiss,
    )
}

/** Confirmation for deleting the single history item shown in the preview. */
@Composable
internal fun HistoryDeleteConfirmDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    ModelRunConfirmDialog(
        title = stringResource(R.string.delete_image),
        text = stringResource(R.string.delete_image_confirm),
        confirmText = stringResource(R.string.delete),
        destructiveConfirm = true,
        onConfirm = onConfirm,
        onDismiss = onDismiss,
    )
}

/** Confirmation for saving every selected history item to the gallery. */
@Composable
internal fun BatchSaveConfirmDialog(
    selectedCount: Int,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    ModelRunConfirmDialog(
        title = stringResource(R.string.batch_save),
        text = pluralStringResource(
            R.plurals.batch_save_confirm,
            selectedCount,
            selectedCount,
        ),
        confirmText = stringResource(R.string.yes),
        onConfirm = onConfirm,
        onDismiss = onDismiss,
    )
}

/** Confirmation for deleting every selected history item. */
@Composable
internal fun BatchDeleteConfirmDialog(
    selectedCount: Int,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    ModelRunConfirmDialog(
        title = stringResource(R.string.batch_delete),
        text = pluralStringResource(
            R.plurals.batch_delete_confirm,
            selectedCount,
            selectedCount,
        ),
        confirmText = stringResource(R.string.delete),
        destructiveConfirm = true,
        onConfirm = onConfirm,
        onDismiss = onDismiss,
    )
}
