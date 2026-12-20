package io.github.xororz.localdream.ui.screens.modelrun

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Rect as AndroidRect
import android.net.Uri
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.res.stringResource
import io.github.xororz.localdream.BuildConfig
import io.github.xororz.localdream.R
import io.github.xororz.localdream.data.HistoryItem
import io.github.xororz.localdream.data.HistoryManager
import io.github.xororz.localdream.data.Model
import io.github.xororz.localdream.ui.screens.ModelRunResultPage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Result tab of the run pager. Derives the action visibility/enablement and
 * favorite flags through [resolveRunTailResultSectionState], then wires
 * [ModelRunResultPage] to the existing actions: UltraFix import, favorite
 * persistence on the IO dispatcher, report/upscale/UltraFix/preview/parameter
 * dialogs, save-with-toasts, history thumbnail decode and return to the
 * prompt page. No rendering logic lives here.
 */
@Composable
internal fun RunTailSectionsResultPage(
    pagerState: PagerState,
    model: Model,
    isRunning: Boolean,
    isRemote: Boolean,
    remoteHasUpscalers: Boolean,
    useImg2img: Boolean,
    ultrafixReadiness: UltrafixReadiness,
    recentHistory: List<HistoryItem>,
    displayedFavorite: Boolean?,
    resultFlow: RunFlowResultStateHolder<Bitmap, Uri, AndroidRect>,
    resultSave: RunBodyResultSaveCoordinator,
    historyManager: HistoryManager,
    parameterState: GenerationParameterStateHolder,
    scope: CoroutineScope,
) {
    val msgImageSaved = stringResource(R.string.image_saved)
    val resultState = resultFlow.state
    val cfg by parameterState.cfgState
    val canvasWidth by parameterState.widthState
    val canvasHeight by parameterState.heightState

    val sectionState = resolveRunTailResultSectionState(
        isFilterFlavor = BuildConfig.FLAVOR == "filter",
        isRunning = isRunning,
        resultActionsIdle = resultState.resultActionsIdle,
        runOnCpu = model.runOnCpu,
        isRemote = isRemote,
        remoteHasUpscalers = remoteHasUpscalers,
        useImg2img = useImg2img,
        isSdxl = model.isSdxl,
        cfg = cfg,
        canvasWidth = canvasWidth,
        canvasHeight = canvasHeight,
        params = resultState.generationParams,
        displayedHistoryId = resultState.currentDisplayedHistoryId,
        displayedFavorite = displayedFavorite,
    )

    ModelRunResultPage(
        currentBitmap = resultState.currentImage,
        imageVersion = resultState.imageVersion,
        generationParams = resultState.generationParams,
        recentHistory = recentHistory,
        showReportButton = sectionState.showReportButton,
        showUpscaleButton = sectionState.showUpscaleButton,
        upscaleEnabled = sectionState.upscaleEnabled,
        showUltrafixButton = sectionState.showUltrafixButton,
        ultrafixEnabled = sectionState.ultrafixEnabled,
        ultrafixImportEnabled = sectionState.ultrafixImportEnabled,
        onImportUltrafixClick = {
            resultFlow.onImportUltrafixClick(ultrafixReadiness)
        },
        isFavorite = sectionState.isFavorite,
        onFavoriteClick = {
            resolveRunTailFavoriteToggle(
                displayedHistoryId = resultFlow.state.currentDisplayedHistoryId,
                displayedFavorite = displayedFavorite,
            )?.let { toggle ->
                scope.launch(Dispatchers.IO) {
                    historyManager.setFavorite(toggle.historyId, toggle.favorite)
                }
            }
        },
        onReportClick = resultFlow::onReportClick,
        onUpscaleClick = resultFlow::openUpscalerDialog,
        onUltrafixClick = resultFlow::openUltrafixConfirmDialog,
        onSaveClick = { bitmap ->
            resultSave.saveWithToasts(bitmap, msgImageSaved)
        },
        onPreviewClick = resultFlow::onPreviewClick,
        onShowParameters = resultFlow::onShowParametersClick,
        onHistoryThumbClick = { item ->
            scope.launch {
                val bitmap = withContext(Dispatchers.IO) {
                    BitmapFactory.decodeFile(item.imageFile.absolutePath)
                }
                if (bitmap != null) {
                    resultFlow.onHistoryResultShown(
                        bitmap = bitmap,
                        params = item.params,
                        modelId = item.modelId,
                        historyId = item.id,
                    )
                }
            }
        },
        onGoToGenerate = {
            scope.launch {
                pagerState.animateScrollToPage(0)
            }
        },
    )
}
