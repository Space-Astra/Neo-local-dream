package io.github.xororz.localdream.ui.screens.models

import android.content.Context
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import io.github.xororz.localdream.R
import io.github.xororz.localdream.data.GenerationPreferences
import io.github.xororz.localdream.data.ModelRepository
import io.github.xororz.localdream.data.PinnedModels
import io.github.xororz.localdream.data.RenameResult
import io.github.xororz.localdream.data.assets.AssetInventoryRepository
import io.github.xororz.localdream.ui.screens.CustomDitModelDialog
import io.github.xororz.localdream.ui.screens.DownloadModelConfirmDialog
import io.github.xororz.localdream.ui.screens.assembleCustomDitModel
import io.github.xororz.localdream.utils.LogCapture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * Hosts the debug captured-logs dialog and its save action, keeping LogCapture
 * reads and the snackbar/coroutine wiring out of the screen body.
 */
@Composable
internal fun ModelListCapturedLogsDialogHost(
    context: Context,
    snackbarHostState: SnackbarHostState,
    scope: CoroutineScope,
) {
    val msgLogSaved = stringResource(R.string.log_saved)
    val msgLogSaveFailed = stringResource(R.string.log_save_failed)
    val capturedLogs = LogCapture.lastCapturedLogs.value
    if (capturedLogs != null) {
        CapturedLogsDialog(
            logs = capturedLogs,
            onDismiss = { LogCapture.consume() },
            onSave = {
                scope.launch {
                    val savedPath = saveCapturedLogs(context, capturedLogs)
                    val msg = if (savedPath != null) {
                        msgLogSaved.format(savedPath)
                    } else {
                        msgLogSaveFailed
                    }
                    snackbarHostState.showSnackbar(msg)
                    LogCapture.consume()
                }
            },
        )
    }
}

/**
 * Hosts the three custom-model import dialogs and their conversion/extraction
 * coroutines (SD1.5/NPU conversion and DiT assembly).
 */
@Composable
internal fun ModelListImportDialogs(
    context: Context,
    importState: ModelImportStateHolder,
    modelRepository: ModelRepository,
    inventoryRepository: AssetInventoryRepository,
    snackbarHostState: SnackbarHostState,
    scope: CoroutineScope,
) {
    val msgModelConversionSuccess = stringResource(R.string.model_conversion_success)
    val msgModelConversionFailed = stringResource(R.string.model_conversion_failed)
    val msgNpuModelAddedSuccess = stringResource(R.string.npu_model_added_success)
    val msgNpuModelAddFailed = stringResource(R.string.npu_model_add_failed)

    if (importState.state.showCustomModelDialog) {
        CustomModelDialog(
            context,
            onDismiss = { importState.dismissCustomModelDialog() },
            onModelAdded = { modelName, fileUri, clipSkip, loraFiles ->
                importState.dismissCustomModelDialog()
                scope.launch {
                    convertCustomModel(
                        context = context,
                        modelName = modelName,
                        fileUri = fileUri,
                        clipSkip = clipSkip,
                        loraFiles = loraFiles,
                        onProgress = { progress ->
                            importState.setConversionProgress(progress)
                        },
                        onStart = {
                            importState.startConversion()
                        },
                        onSuccess = {
                            importState.finishConversion()
                            scope.launch {
                                modelRepository.refreshAllModels()
                                snackbarHostState.showSnackbar(msgModelConversionSuccess)
                            }
                        },
                        onError = { error ->
                            importState.finishConversion()
                            scope.launch {
                                snackbarHostState.showSnackbar(
                                    msgModelConversionFailed.format(error),
                                )
                            }
                        },
                    )
                }
            },
        )
    }

    if (importState.state.showCustomNpuModelDialog) {
        CustomNpuModelDialog(
            context,
            onDismiss = { importState.dismissCustomNpuModelDialog() },
            onModelAdded = { modelName, zipUri ->
                importState.dismissCustomNpuModelDialog()
                scope.launch {
                    extractNpuModel(
                        context = context,
                        modelName = modelName,
                        zipUri = zipUri,
                        onProgress = { progress ->
                            importState.setConversionProgress(progress)
                        },
                        onByteProgress = { extracted, total, fraction ->
                            importState.setExtractByteProgress(extracted, total, fraction)
                        },
                        onStart = {
                            importState.startNpuExtraction()
                        },
                        onSuccess = {
                            importState.finishNpuExtraction()
                            scope.launch {
                                modelRepository.refreshAllModels()
                                snackbarHostState.showSnackbar(msgNpuModelAddedSuccess)
                            }
                        },
                        onError = { error ->
                            importState.finishNpuExtraction()
                            scope.launch {
                                snackbarHostState.showSnackbar(
                                    msgNpuModelAddFailed.format(error),
                                )
                            }
                        },
                    )
                }
            },
        )
    }

    if (importState.state.showCustomDitModelDialog) {
        CustomDitModelDialog(
            context = context,
            existingIds = modelRepository.models.map { it.id }.toSet(),
            onDismiss = { importState.dismissCustomDitModelDialog() },
            onAssemble = { request ->
                importState.dismissCustomDitModelDialog()
                scope.launch {
                    importState.startDitAssembly(request.modelName)
                    val res = assembleCustomDitModel(
                        context = context,
                        request = request,
                        onProgress = { fileName ->
                            importState.setConversionProgress(fileName)
                        },
                    )
                    importState.finishDitAssembly()
                    res.onSuccess {
                        modelRepository.refreshAllModels()
                        inventoryRepository.refresh()
                        snackbarHostState.showSnackbar(msgNpuModelAddedSuccess)
                    }.onFailure { err ->
                        snackbarHostState.showSnackbar(
                            msgNpuModelAddFailed.format(err.message ?: ""),
                        )
                    }
                }
            },
        )
    }
}

/**
 * Hosts the selection-mode delete/rename dialogs and the repository refreshes
 * that follow their coroutines.
 */
@Composable
internal fun ModelListSelectionDialogs(
    context: Context,
    selection: ModelSelectionStateHolder,
    modelRepository: ModelRepository,
    snackbarHostState: SnackbarHostState,
    scope: CoroutineScope,
) {
    val msgDeleteSuccess = stringResource(R.string.delete_success)
    val msgDeleteFailed = stringResource(R.string.delete_failed)
    val msgRenameSuccess = stringResource(R.string.rename_success)
    val msgRenameFailed = stringResource(R.string.rename_failed)

    if (selection.showDeleteConfirm && selection.selectedModels.isNotEmpty()) {
        DeleteConfirmDialog(
            selectedCount = selection.selectedCount,
            onConfirm = { keepHistory ->
                val modelsToDelete = selection.beginDelete()
                scope.launch {
                    var successCount = 0
                    modelsToDelete.forEach { model ->
                        if (model.deleteModel(context, keepHistory)) {
                            successCount++
                        }
                    }

                    modelRepository.refreshAllModels()

                    snackbarHostState.showSnackbar(
                        if (successCount == modelsToDelete.size) {
                            msgDeleteSuccess
                        } else {
                            msgDeleteFailed
                        },
                    )

                    selection.finishDelete()
                }
            },
            onDismiss = {
                selection.dismissDelete()
            },
        )
    }

    selection.renameTarget?.let { model ->
        RenameModelDialog(
            currentName = model.name,
            existingIds = modelRepository.models.map { it.id }.toSet() - model.id,
            onConfirm = { newName ->
                selection.consumeRename()
                scope.launch {
                    val result = model.rename(context, newName)
                    if (result is RenameResult.Success) {
                        modelRepository.refreshAllModels()
                        selection.updatePinnedIds(PinnedModels.get(context))
                        snackbarHostState.showSnackbar(msgRenameSuccess)
                    } else {
                        snackbarHostState.showSnackbar(msgRenameFailed)
                    }
                }
            },
            onDismiss = { selection.dismissRename() },
        )
    }
}

/**
 * Hosts the download confirmation dialog and starts the download service/
 * optimistic banner state once the user confirms (including variant override).
 */
@Composable
internal fun ModelListDownloadConfirmHost(
    context: Context,
    actions: ModelListActionsStateHolder,
    downloadSession: ModelDownloadSessionStateHolder,
    generationPreferences: GenerationPreferences,
    modelRepository: ModelRepository,
    scope: CoroutineScope,
) {
    actions.downloadConfirmModel?.let { model ->
        DownloadModelConfirmDialog(
            model = model,
            isAnotherDownloadActive = downloadSession.state.isActive,
            onConfirm = { variantOverrideKey ->
                val confirmedModel = actions.consumeDownloadConfirm() ?: model
                scope.launch {
                    if (variantOverrideKey != null) {
                        generationPreferences.saveModelVariantOverride(
                            confirmedModel.id,
                            variantOverrideKey,
                        )
                        modelRepository.refreshAllModels()
                    }
                    downloadSession.beginLocal(confirmedModel)
                    confirmedModel.startDownload(context, variantOverrideKey)
                }
            },
            onDismiss = { actions.dismissDownloadConfirm() },
        )
    }
}
