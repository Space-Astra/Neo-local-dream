package io.github.xororz.localdream.ui.screens.modelrun

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Rect as AndroidRect
import android.net.Uri
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import io.github.xororz.localdream.R
import io.github.xororz.localdream.data.HistoryItem
import io.github.xororz.localdream.ui.components.ReproduceParametersDialog
import io.github.xororz.localdream.ui.screens.BatchSaveProgressDialog
import io.github.xororz.localdream.ui.screens.GenerationParameters
import io.github.xororz.localdream.ui.screens.HistoryFilterSheet
import io.github.xororz.localdream.utils.ParamShareField
import io.github.xororz.localdream.utils.saveImageFromFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Explicit-parameter host for the run screen's history and reproduce dialogs:
 * history filter sheet, history detail preview, detail parameters dialog,
 * reproduce-parameters dialog, delete/batch confirmations, batch-save progress
 * and their summary toasts. Dialog state lives in [RunScreenDialogsStateHolder]
 * and [HistorySessionStateHolder]; screen-level actions (loading a detail
 * bitmap into the result flow, sharing parameters, applying reproduced
 * parameters, scrolling back to the prompt page) are passed in as callbacks.
 */
@Composable
internal fun RunScreenHistoryDialogsHost(
    dialogs: RunScreenDialogsState,
    holder: RunScreenDialogsStateHolder,
    historyState: HistorySessionState,
    historySession: HistorySessionStateHolder,
    resultFlow: RunFlowResultStateHolder<Bitmap, Uri, AndroidRect>,
    knownModelIds: List<String>,
    knownSchedulers: List<String>,
    knownSizes: List<String>,
    detailIdle: Boolean,
    modelRunOnCpu: Boolean?,
    isRemote: Boolean,
    remoteHasUpscalers: Boolean,
    useImg2img: Boolean,
    modelIsSdxl: Boolean,
    cfg: Float,
    canvasWidth: Int,
    canvasHeight: Int,
    onSendBitmapToImg2img: (Bitmap) -> Unit,
    onShareParams: (GenerationParameters, String) -> Unit,
    onApplyReproducedParams: (GenerationParameters, Set<ParamShareField>) -> Unit,
    onScrollToPrompt: () -> Unit,
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val scope = rememberCoroutineScope()
    val msgImageSaved = stringResource(R.string.image_saved)
    val msgImageLoadFailed = stringResource(R.string.image_load_failed)
    val msgDeleted = stringResource(R.string.deleted)
    val msgDeleteFailedMessage = stringResource(R.string.delete_failed_message)
    val msgSavedCountWithFailed = stringResource(R.string.saved_count_with_failed)
    val msgDeletedCountWithFailed = stringResource(R.string.deleted_count_with_failed)

    if (dialogs.showHistoryFilterSheet) {
        HistoryFilterSheet(
            initialFilter = dialogs.historyFilter,
            knownModelIds = knownModelIds,
            knownSchedulers = knownSchedulers,
            knownSizes = knownSizes,
            onApply = holder::applyHistoryFilter,
            onDismiss = holder::dismissHistoryFilter,
        )
    }

    fun loadHistoryDetailIntoResultAndRun(
        item: HistoryItem,
        fallbackBitmap: Bitmap?,
        onLoaded: () -> Unit,
    ) {
        scope.launch {
            val fullBmp = withContext(Dispatchers.IO) {
                BitmapFactory.decodeFile(item.imageFile.absolutePath)
            } ?: fallbackBitmap
            if (fullBmp != null) {
                resultFlow.onHistoryResultShown(
                    bitmap = fullBmp,
                    params = item.params,
                    modelId = item.modelId,
                    historyId = item.id,
                )
                historySession.dismissDetail()
                onLoaded()
            }
        }
    }

    // History detail overlay. The click path loads the full-resolution image
    // into the result-page state before launching upscale/ultrafix so preview
    // downsampling never lowers output quality.
    historyState.visibleDetailItem?.let { item ->
        HistoryDetailOverlay(
            item = item,
            detailIdle = detailIdle,
            modelRunOnCpu = modelRunOnCpu,
            isRemote = isRemote,
            remoteHasUpscalers = remoteHasUpscalers,
            useImg2img = useImg2img,
            modelIsSdxl = modelIsSdxl,
            cfg = cfg,
            canvasWidth = canvasWidth,
            canvasHeight = canvasHeight,
            onDismiss = historySession::dismissDetail,
            onViewParameters = historySession::showDetailParameters,
            onToggleFavorite = { historySession.toggleDetailFavorite() },
            onUpscale = { fallbackBitmap ->
                loadHistoryDetailIntoResultAndRun(item, fallbackBitmap) {
                    resultFlow.openUpscalerDialog()
                }
            },
            onUltrafix = { fallbackBitmap ->
                loadHistoryDetailIntoResultAndRun(item, fallbackBitmap) {
                    resultFlow.openUltrafixConfirmDialog()
                }
            },
            onSaveToGallery = {
                scope.launch {
                    saveImageFromFile(
                        context = context,
                        sourceFile = item.imageFile,
                        onSuccess = {
                            Toast.makeText(
                                context,
                                msgImageSaved,
                                Toast.LENGTH_SHORT,
                            ).show()
                        },
                        onError = { errorMsg ->
                            Toast.makeText(
                                context,
                                errorMsg,
                                Toast.LENGTH_SHORT,
                            ).show()
                        },
                    )
                }
            },
            onDelete = historySession::requestDeleteDetail,
        )
    }

    // History parameters dialog
    val detailItem = historyState.detailItem
    if (historyState.isDetailParametersVisible && detailItem != null) {
        val params = detailItem.params
        HistoryParametersDialog(
            item = detailItem,
            showImg2imgButton = useImg2img,
            onShare = {
                onShareParams(params, detailItem.modelId)
            },
            onSendToImg2img = {
                scope.launch {
                    val bmp = withContext(Dispatchers.IO) {
                        BitmapFactory.decodeFile(detailItem.imageFile.absolutePath)
                    }
                    if (bmp != null) {
                        onSendBitmapToImg2img(bmp)
                        historySession.dismissDetail()
                    } else {
                        Toast.makeText(
                            context,
                            msgImageLoadFailed,
                            Toast.LENGTH_SHORT,
                        ).show()
                    }
                }
            },
            onReproduce = {
                holder.requestReproduce(params)
                historySession.dismissDetailParameters()
            },
            onDismiss = historySession::dismissDetailParameters,
        )
    }

    // Reproduce parameters dialog
    dialogs.reproduceParams?.let { params ->
        ReproduceParametersDialog(
            params = params,
            onApply = { selectedFields ->
                onApplyReproducedParams(params, selectedFields)
                holder.dismissReproduce()
                historySession.dismissDetail()
                onScrollToPrompt()
            },
            onDismiss = {
                holder.dismissReproduce()
                historySession.dismissDetail()
            },
        )
    }

    // Delete confirmation dialog
    if (historyState.isDetailDeleteConfirmVisible && historyState.detailItem != null) {
        HistoryDeleteConfirmDialog(
            onConfirm = {
                historySession.confirmDetailDelete { success ->
                    Toast.makeText(
                        context,
                        if (success) msgDeleted else msgDeleteFailedMessage,
                        Toast.LENGTH_SHORT,
                    ).show()
                }
            },
            onDismiss = historySession::dismissDeleteDetailConfirm,
        )
    }

    // Batch save confirmation dialog
    if (historyState.isBatchSaveConfirmVisible && historyState.selectedIds.isNotEmpty()) {
        BatchSaveConfirmDialog(
            selectedCount = historyState.selectedIds.size,
            onConfirm = {
                historySession.confirmBatchSave { outcome ->
                    val message = if (outcome.failed == 0) {
                        resources.getQuantityString(
                            R.plurals.saved_count,
                            outcome.saved,
                            outcome.saved,
                        )
                    } else {
                        msgSavedCountWithFailed.format(outcome.saved, outcome.failed)
                    }
                    Toast.makeText(
                        context,
                        message,
                        Toast.LENGTH_SHORT,
                    ).show()
                }
            },
            onDismiss = historySession::dismissBatchSaveConfirm,
        )
    }

    // Batch save progress dialog (modal — blocks other interactions)
    if (historyState.isBatchSaving) {
        BatchSaveProgressDialog(
            current = historyState.batchSaveCurrent,
            total = historyState.batchSaveTotal,
        )
    }

    // Batch delete confirmation dialog
    if (historyState.isBatchDeleteConfirmVisible && historyState.selectedIds.isNotEmpty()) {
        BatchDeleteConfirmDialog(
            selectedCount = historyState.selectedIds.size,
            onConfirm = {
                historySession.confirmBatchDelete { outcome ->
                    val message = if (outcome.failedCount == 0) {
                        resources.getQuantityString(
                            R.plurals.deleted_count,
                            outcome.successCount,
                            outcome.successCount,
                        )
                    } else {
                        msgDeletedCountWithFailed.format(outcome.successCount, outcome.failedCount)
                    }
                    Toast.makeText(
                        context,
                        message,
                        Toast.LENGTH_SHORT,
                    ).show()
                }
            },
            onDismiss = historySession::dismissBatchDeleteConfirm,
        )
    }
}
