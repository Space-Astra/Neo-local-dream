package io.github.xororz.localdream.ui.screens.modelrun

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.github.xororz.localdream.ui.screens.GenerationParameters

/**
 * Owns the result/output state and result-action coordination for the run
 * screen. All image payloads stay opaque generic types so the transitions are
 * pure JVM unit-testable without Android bitmaps or Uri instances.
 *
 * The immutable state slice lives in [RunFlowResultState] and the pure result
 * rules live in `RunFlowRulesResult.kt`.
 */
@Stable
class RunFlowResultStateHolder<TImage, TUri, TRect>(
    initialModelId: String,
) {
    var state by mutableStateOf(
        RunFlowResultState<TImage, TUri, TRect>(generationParamsModelId = initialModelId),
    )
        private set

    /** Progress frames only replace the preview when the service actually supplied one. */
    fun onProgressIntermediate(image: TImage?) {
        if (image != null) {
            state = state.copy(intermediateImage = image)
        }
    }

    fun clearIntermediateImage() {
        state = state.copy(intermediateImage = null)
    }

    /**
     * Applies a completed generation's bitmap and records the parameters and
     * inpaint stitch snapshot, consuming any pending UltraFix marker. Returns
     * the recorded parameters so the screen can persist them to history.
     */
    fun onGenerationCompleted(
        bitmap: TImage,
        bitmapWidth: Int,
        bitmapHeight: Int,
        template: GenerationParameters,
        seed: Long?,
        generationTime: String?,
        runOnCpu: Boolean,
        modelId: String,
        supportsReferenceEditing: Boolean,
        hasEditReferences: Boolean,
        snapshot: ResultSourceSnapshot<TImage, TUri, TRect>,
    ): GenerationParameters {
        val wasUltrafix = state.pendingUltrafix
        val mode = resolveGeneratedMode(
            wasUltrafix = wasUltrafix,
            supportsReferenceEditing = supportsReferenceEditing,
            hasBaseImage = snapshot.selectedImageUri != null,
            hasEditReferences = hasEditReferences,
            isInpaintMode = snapshot.isInpaintMode,
        )
        val newParams = buildGeneratedParameters(
            template = template,
            seed = seed,
            generationTime = generationTime,
            bitmapWidth = bitmapWidth,
            bitmapHeight = bitmapHeight,
            runOnCpu = runOnCpu,
            mode = mode,
        )
        state = state.copy(
            currentImage = bitmap,
            intermediateImage = null,
            generationParams = newParams,
            generationParamsModelId = modelId,
            imageVersion = state.imageVersion + 1,
            sourceSnapshot = sourceSnapshotAfterGeneration(
                previous = state.sourceSnapshot,
                captured = snapshot,
                wasUltrafix = wasUltrafix,
            ),
            stitchableHistoryIds = emptySet(),
            currentDisplayedHistoryId = null,
            pendingUltrafix = false,
        )
        return newParams
    }

    /** The just-finished result was saved to history; attach its id and stitch eligibility. */
    fun onGeneratedImagePersisted(savedId: Long, wasUltrafix: Boolean) {
        state = state.copy(
            stitchableHistoryIds = stitchableIdsAfterPersist(
                current = state.stitchableHistoryIds,
                savedId = savedId,
                wasUltrafix = wasUltrafix,
            ),
            currentDisplayedHistoryId = savedId,
        )
    }

    fun onGenerationError() {
        state = state.copy(intermediateImage = null, pendingUltrafix = false)
    }

    fun onGenerationInterrupted() {
        state = state.copy(intermediateImage = null, pendingUltrafix = false)
    }

    /** Displays a history image (seed, thumbnail tap, detail launch) as the current result. */
    fun onHistoryResultShown(
        bitmap: TImage,
        params: GenerationParameters,
        modelId: String,
        historyId: Long,
    ) {
        state = state.copy(
            currentImage = bitmap,
            generationParams = params,
            generationParamsModelId = modelId,
            currentDisplayedHistoryId = historyId,
            imageVersion = state.imageVersion + 1,
        )
    }

    /** Places an imported local image into the result slot as the UltraFix source. */
    fun applyUltrafixImport(
        bitmap: TImage,
        bitmapWidth: Int,
        bitmapHeight: Int,
        cfg: Float,
        modelId: String,
    ) {
        state = state.copy(
            currentImage = bitmap,
            generationParams = buildUltrafixImportParameters(cfg, bitmapWidth, bitmapHeight),
            generationParamsModelId = modelId,
            currentDisplayedHistoryId = null,
            stitchableHistoryIds = emptySet(),
            imageVersion = state.imageVersion + 1,
        )
    }

    /** Confirms the UltraFix import dialog: load the source and continue when it fits. */
    fun confirmUltrafixImport(
        bitmap: TImage,
        bitmapWidth: Int,
        bitmapHeight: Int,
        cfg: Float,
        modelId: String,
        fitsWindow: Boolean,
    ) {
        applyUltrafixImport(
            bitmap = bitmap,
            bitmapWidth = bitmapWidth,
            bitmapHeight = bitmapHeight,
            cfg = cfg,
            modelId = modelId,
        )
        state = if (fitsWindow) {
            state.copy(showUltrafixImportDialog = false, showUltrafixConfirmDialog = true)
        } else {
            state.copy(showUltrafixImportDialog = false)
        }
    }

    /** Displays a saved upscaled copy, inheriting its source snapshot's stitch eligibility. */
    fun onUpscaleResultSaved(
        bitmap: TImage,
        params: GenerationParameters,
        modelId: String,
        savedId: Long,
        sourceIsStitchable: Boolean,
    ) {
        state = state.copy(
            currentImage = bitmap,
            generationParams = params,
            generationParamsModelId = modelId,
            currentDisplayedHistoryId = savedId,
            stitchableHistoryIds = stitchableIdsAfterUpscaleSaved(
                current = state.stitchableHistoryIds,
                savedId = savedId,
                sourceIsStitchable = sourceIsStitchable,
            ),
            imageVersion = state.imageVersion + 1,
        )
    }

    /** Clears the displayed result when leaving the screen. */
    fun clearResultForCleanup() {
        state = state.copy(currentImage = null, generationParams = null)
    }

    fun onReportClick() {
        state = state.copy(showReportDialog = true)
    }

    fun dismissReportDialog() {
        state = state.copy(showReportDialog = false)
    }

    fun onShowParametersClick() {
        state = state.copy(showParametersDialog = true)
    }

    fun dismissParametersDialog() {
        state = state.copy(showParametersDialog = false)
    }

    fun onPreviewClick() {
        state = state.copy(isPreviewMode = true)
    }

    fun dismissPreview() {
        state = state.copy(isPreviewMode = false)
    }

    fun openUpscalerDialog() {
        state = state.copy(showUpscalerDialog = true)
    }

    fun dismissUpscalerDialog() {
        state = state.copy(showUpscalerDialog = false)
    }

    fun beginUpscale() {
        state = state.copy(isUpscaling = true)
    }

    fun finishUpscale() {
        state = state.copy(isUpscaling = false)
    }

    fun openUltrafixGuidanceDialog() {
        state = state.copy(showUltrafixGuidanceDialog = true)
    }

    fun onImportUltrafixClick(readiness: UltrafixReadiness) {
        state = if (readiness.canRunInline) {
            state.copy(showUltrafixImportDialog = true)
        } else {
            state.copy(showUltrafixGuidanceDialog = true)
        }
    }

    /**
     * "Apply recommended settings" only applies when CFG is the sole blocker;
     * closes guidance and opens the import dialog. Returns whether to apply CFG=1.
     */
    fun applyUltrafixRecommendedCfg(readiness: UltrafixReadiness): Boolean {
        if (!readiness.canApplyRecommended) return false
        state = state.copy(
            showUltrafixGuidanceDialog = false,
            showUltrafixImportDialog = true,
        )
        return true
    }

    fun dismissUltrafixGuidanceDialog() {
        state = state.copy(showUltrafixGuidanceDialog = false)
    }

    fun dismissUltrafixImportDialog() {
        state = state.copy(showUltrafixImportDialog = false)
    }

    fun openUltrafixConfirmDialog() {
        state = state.copy(showUltrafixConfirmDialog = true)
    }

    fun dismissUltrafixConfirmDialog() {
        state = state.copy(showUltrafixConfirmDialog = false)
    }

    fun beginUltrafixPreparation() {
        state = state.copy(isUltrafixPreparing = true)
    }

    fun markUltrafixPending() {
        state = state.copy(pendingUltrafix = true)
    }

    fun finishUltrafixPreparation() {
        state = state.copy(isUltrafixPreparing = false)
    }

    fun clearPendingUltrafix() {
        state = state.copy(pendingUltrafix = false)
    }
}
