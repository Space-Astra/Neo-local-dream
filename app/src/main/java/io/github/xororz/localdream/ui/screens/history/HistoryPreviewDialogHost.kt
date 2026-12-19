package io.github.xororz.localdream.ui.screens.history

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import io.github.xororz.localdream.R
import io.github.xororz.localdream.data.HistoryItem
import io.github.xororz.localdream.ui.components.GenerationParamsDialog
import io.github.xororz.localdream.ui.components.ShareParamsFlow
import io.github.xororz.localdream.ui.screens.ModelRunConfirmDialog

/**
 * Dialog host for a previewed history item: generation parameters, the share
 * flow and the single-item delete confirmation. Visibility and callbacks are
 * owned by the screen; this composable only reads the img2img opt-in flag.
 */
@Composable
internal fun HistoryPreviewDialogHost(
    item: HistoryItem,
    shareUseBase64: Boolean,
    showParamsDialog: Boolean,
    showShareDialog: Boolean,
    showDeleteDialog: Boolean,
    onDismissParams: () -> Unit,
    onShare: () -> Unit,
    onSendToImg2img: () -> Unit,
    onReproduce: () -> Unit,
    onDismissShare: () -> Unit,
    onUseBase64Changed: (Boolean) -> Unit,
    onConfirmDelete: () -> Unit,
    onDismissDelete: () -> Unit,
) {
    val context = LocalContext.current
    // Same opt-in flag the run screen uses to decide whether img2img is offered.
    val img2imgAllowed = remember(item.id) {
        context.getSharedPreferences("app_prefs", Context.MODE_PRIVATE)
            .getBoolean("use_img2img", true)
    }

    if (showParamsDialog) {
        GenerationParamsDialog(
            title = stringResource(R.string.generation_params_title),
            params = item.params,
            modelId = item.modelId,
            displayMode = item.mode,
            showImg2imgButton = img2imgAllowed,
            showReproduceButton = true,
            onShare = onShare,
            onSendToImg2img = onSendToImg2img,
            onReproduce = onReproduce,
            onDismiss = onDismissParams,
        )
    }

    if (showShareDialog) {
        ShareParamsFlow(
            source = item.params,
            modelId = item.modelId,
            useBase64Initial = shareUseBase64,
            onUseBase64Changed = onUseBase64Changed,
            onDismiss = onDismissShare,
        )
    }

    if (showDeleteDialog) {
        ModelRunConfirmDialog(
            title = stringResource(R.string.delete_image),
            text = stringResource(R.string.delete_image_confirm),
            confirmText = stringResource(R.string.delete),
            destructiveConfirm = true,
            onConfirm = onConfirmDelete,
            onDismiss = onDismissDelete,
        )
    }
}
