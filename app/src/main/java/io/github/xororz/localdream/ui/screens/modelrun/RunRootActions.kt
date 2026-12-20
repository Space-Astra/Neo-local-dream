package io.github.xororz.localdream.ui.screens.modelrun

import android.graphics.Bitmap
import android.widget.Toast
import androidx.compose.runtime.Stable
import io.github.xororz.localdream.data.Resolution
import io.github.xororz.localdream.data.UpscalerModel
import io.github.xororz.localdream.service.BackgroundGenerationService
import io.github.xororz.localdream.ui.screens.GenerationParameters
import io.github.xororz.localdream.utils.ParamShareField
import kotlinx.coroutines.launch

/**
 * Screen-level callbacks of the run screen extracted from the former inline
 * closures. Every action delegates to the existing holders/coordinator using
 * the latest state exposed by [RunRootState], so the hosts only wire user
 * intent to these methods. Navigation itself stays with the caller through
 * [onExit]; cleanup and service-state reset run first, in the original order.
 */
@Stable
internal class RunRootActions(
    private val root: RunRootState,
    private val onExit: () -> Unit,
) {
    private val env get() = root.env
    private val holders get() = root.holders
    private val snapshots get() = root.snapshots

    fun clearImg2imgState() {
        runCleanupClearImg2imgState(
            context = env.context,
            scope = env.scope,
            editFlow = holders.editFlow,
        )
    }

    /**
     * Applies the selected fields of recorded [params] to the live controls.
     * Shared by the in-run reproduce dialog and the global-gallery handoff.
     * UltraFix results route steps/denoise into the separate UltraFix state
     * (their denoise is stored as a strength but edited as a step count).
     */
    fun applyReproducedParams(params: GenerationParameters, selectedFields: Set<ParamShareField>) {
        holders.core.applyReproducedParams(
            params = params,
            selectedFields = selectedFields,
            isFixedCanvas = env.traits.usesFixedCanvas,
            clearImg2imgState = { clearImg2imgState() },
        )
    }

    fun sendBitmapToImg2img(bitmap: Bitmap) {
        val snapshot = snapshots
        sendRunCleanupBitmapToImg2img(
            context = env.context,
            scope = env.scope,
            editFlow = holders.editFlow,
            pagerState = env.pagerState,
            bitmap = bitmap,
            usesFixedCanvas = env.traits.usesFixedCanvas,
            aspectRatio = snapshot.aspectRatio,
            currentWidth = snapshot.currentWidth,
            currentHeight = snapshot.currentHeight,
            img2imgFailedMessage = env.messages.img2imgFailed,
            unknownErrorMessage = env.messages.unknownError,
        )
    }

    /**
     * Runs tiled img2img ("ultrafix") over the currently displayed (upscaled)
     * bitmap at its full resolution, using the prompt-page parameters. The
     * base image goes through its own file so a pending img2img selection in
     * tmp.txt is left untouched.
     */
    fun startUltrafix() {
        holders.generationCoordinator.startUltrafix(
            backendHost = env.backendHost,
            failureMessage = env.messages.ultrafixFailed,
        )
    }

    fun exit() {
        holders.generationCoordinator.cleanup()
        BackgroundGenerationService.clearCompleteState()
        onExit()
    }

    fun shareCurrentResult() {
        val current = holders.resultFlow.state
        current.generationParams?.let { params ->
            holders.shareParamsHolder.openShare(params, current.generationParamsModelId)
        }
    }

    fun sendCurrentResultToImg2img() {
        val resultFlow = holders.resultFlow
        val bitmap = resultFlow.state.currentImage
        if (bitmap != null) {
            sendBitmapToImg2img(bitmap)
            resultFlow.dismissParametersDialog()
        } else {
            Toast.makeText(
                env.context,
                env.messages.noImageAvailable,
                Toast.LENGTH_SHORT,
            ).show()
        }
    }

    fun reproduceCurrentResult() {
        val resultFlow = holders.resultFlow
        resultFlow.state.generationParams?.let { params ->
            holders.screenDialogs.requestReproduce(params)
            resultFlow.dismissParametersDialog()
        }
    }

    fun applyUltrafixRecommended() {
        if (holders.resultFlow.applyUltrafixRecommendedCfg(holders.ultrafixReadiness)) {
            holders.parameterState.onCfgChange(1f)
        }
    }

    fun confirmUltrafixImport(bitmap: Bitmap) {
        val geometry = resolveRunRootUltrafixGeometry(snapshots.currentWidth, snapshots.currentHeight)
        holders.resultFlow.confirmUltrafixImport(
            bitmap = bitmap,
            bitmapWidth = bitmap.width,
            bitmapHeight = bitmap.height,
            cfg = snapshots.cfg,
            modelId = env.modelId,
            fitsWindow = fitsUltrafixWindow(
                bitmap.width,
                bitmap.height,
                geometry.tileSize,
            ),
        )
    }

    fun confirmUltrafix() {
        holders.resultFlow.dismissUltrafixConfirmDialog()
        startUltrafix()
    }

    fun openShareParams(params: GenerationParameters, modelId: String) {
        holders.shareParamsHolder.openShare(params, modelId)
    }

    fun importFromClipboard() {
        if (!holders.shareParamsHolder.importFromClipboard()) {
            Toast.makeText(
                env.context,
                env.messages.importNoParams,
                Toast.LENGTH_SHORT,
            ).show()
        }
    }

    fun restartBackendForResolution(resolution: Resolution) {
        holders.generationCoordinator.restartBackendForResolution(
            resolution = resolution,
            model = env.model,
            remoteClient = env.remoteClient,
            remoteSelectFailedMessage = env.messages.remoteSelectFailed,
        )
    }

    fun openLiveShare() {
        val editState = holders.editFlow.state
        holders.core.openLiveShare(
            modelId = env.modelId,
            supportsReferenceEditing = env.traits.supportsReferenceEditing,
            hasBaseImage = editState.hasSelectedImage,
            hasEditReferences = editState.hasEditReferences,
            isInpaintMode = editState.isInpaintMode,
            runOnCpu = env.traits.runOnCpu,
        )
    }

    fun onUpscalerConfirmed(selectedUpscaler: UpscalerModel, selectedScale: Int) {
        val resultFlow = holders.resultFlow
        resultFlow.dismissUpscalerDialog()
        val current = resultFlow.state
        current.currentImage?.let { bitmap ->
            launchRunFlowUpscale(
                context = env.context,
                scope = env.scope,
                bitmap = bitmap,
                modelId = env.modelId,
                selectedUpscaler = selectedUpscaler,
                selectedScale = selectedScale,
                sourceIsStitchable = current.isDisplayedHistoryStitchable,
                backendHost = env.backendHost,
                remoteUpscalerPath = runRootRemoteUpscalerPath(
                    isRemote = env.isRemote,
                    remoteUpscalerPaths = env.remoteRepository.upscalerPaths,
                    upscalerId = selectedUpscaler.id,
                ),
                historyManager = env.historyManager,
                resultFlow = resultFlow,
                upscaleFailedMessage = env.messages.upscaleFailed,
            )
        }
    }

    fun scrollToPrompt() {
        env.coroutineScope.launch {
            env.pagerState.animateScrollToPage(0)
        }
    }
}
