package io.github.xororz.localdream.ui.screens.models

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import io.github.xororz.localdream.data.GenerationPreferences
import io.github.xororz.localdream.data.ModelRepository
import io.github.xororz.localdream.data.UpscalerRepository
import io.github.xororz.localdream.data.assets.AssetInventoryRepository
import io.github.xororz.localdream.ui.screens.ModelStorageMoveOverlay
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * Hosts the screen-level back handling, help dialog and the captured-logs,
 * import, selection and download-confirmation dialog hosts for the model list.
 */
@Composable
internal fun ModelListHomeDialogHosts(
    context: Context,
    homeState: ModelListHomeStateHolder,
    selection: ModelSelectionStateHolder,
    actions: ModelListActionsStateHolder,
    downloadSession: ModelDownloadSessionStateHolder,
    generationPreferences: GenerationPreferences,
    importState: ModelImportStateHolder,
    inventoryRepository: AssetInventoryRepository,
    modelRepository: ModelRepository,
    snackbarHostState: SnackbarHostState,
    scope: CoroutineScope,
) {
    if (selection.isSelectionMode) {
        BackHandler {
            selection.exitSelection()
        }
    }
    if (homeState.showHelpDialog) {
        ModelListHelpDialog(onDismiss = { homeState.dismissHelp() })
    }

    ModelListCapturedLogsDialogHost(
        context = context,
        snackbarHostState = snackbarHostState,
        scope = scope,
    )

    ModelListImportDialogs(
        context = context,
        importState = importState,
        modelRepository = modelRepository,
        inventoryRepository = inventoryRepository,
        snackbarHostState = snackbarHostState,
        scope = scope,
    )

    ModelListSelectionDialogs(
        context = context,
        selection = selection,
        modelRepository = modelRepository,
        snackbarHostState = snackbarHostState,
        scope = scope,
    )

    ModelListDownloadConfirmHost(
        context = context,
        actions = actions,
        downloadSession = downloadSession,
        generationPreferences = generationPreferences,
        modelRepository = modelRepository,
        scope = scope,
    )
}

/** Storage-move and conversion overlays shown above the model-list shell. */
@Composable
internal fun ModelListHomeOverlays(
    importState: ModelImportStateHolder,
    modelRepository: ModelRepository,
    upscalerRepository: UpscalerRepository,
    inventoryRepository: AssetInventoryRepository,
    scope: CoroutineScope,
) {
    ModelStorageMoveOverlay(onModelsChanged = {
        scope.launch {
            modelRepository.refreshAllModels()
            upscalerRepository.refreshBaseUrl()
            inventoryRepository.refresh()
        }
    })

    ModelConversionOverlay(
        isConverting = importState.state.isConverting,
        conversionProgress = importState.state.conversionProgress,
        extractByteProgress = importState.state.extractByteProgress,
    )
}
