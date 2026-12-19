package io.github.xororz.localdream.ui.screens.modelrun

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.github.xororz.localdream.data.GenerationMode
import io.github.xororz.localdream.ui.screens.GenerationParameters
import java.util.Locale

/**
 * Captured base-image edit state for the result currently on screen. Kept
 * alongside the generated bitmap so saving an inpaint result can later stitch
 * the patch back into the original gallery image and its drawing overlay.
 * Image, URI and rectangle types are generic so the holder stays JVM-testable.
 */
@Immutable
data class ResultSourceSnapshot<TImage, TUri, TRect>(
    val isInpaintMode: Boolean = false,
    val selectedImageUri: TUri? = null,
    val cropRect: TRect? = null,
    val maskBitmap: TImage? = null,
    val drawingOverlayBitmap: TImage? = null,
    val hasOriginalImage: Boolean = false,
)

/**
 * Immutable snapshot of the run screen's result/output slice: the displayed
 * image and its recorded parameters, the inpaint stitch snapshot, history
 * identity used for favorite/stitch decisions, and the dialog/in-flight flags
 * for result actions (save/report/share/preview/upscale/UltraFix).
 */
@Immutable
data class RunFlowResultState<TImage, TUri, TRect>(
    val currentImage: TImage? = null,
    val intermediateImage: TImage? = null,
    val imageVersion: Int = 0,
    val generationParams: GenerationParameters? = null,
    val generationParamsModelId: String = "",
    val currentDisplayedHistoryId: Long? = null,
    val stitchableHistoryIds: Set<Long> = emptySet(),
    val sourceSnapshot: ResultSourceSnapshot<TImage, TUri, TRect> = ResultSourceSnapshot(),
    val showReportDialog: Boolean = false,
    val showParametersDialog: Boolean = false,
    val isPreviewMode: Boolean = false,
    val showUpscalerDialog: Boolean = false,
    val isUpscaling: Boolean = false,
    val showUltrafixConfirmDialog: Boolean = false,
    val showUltrafixImportDialog: Boolean = false,
    val showUltrafixGuidanceDialog: Boolean = false,
    val pendingUltrafix: Boolean = false,
    val isUltrafixPreparing: Boolean = false,
) {
    /** Only stitch when the shown image is a stitchable inpaint result with a real source. */
    val shouldStitchOnSave: Boolean
        get() {
            val displayedId = currentDisplayedHistoryId
            return sourceSnapshot.isInpaintMode &&
                sourceSnapshot.cropRect != null &&
                sourceSnapshot.selectedImageUri != null &&
                sourceSnapshot.hasOriginalImage &&
                displayedId != null &&
                displayedId in stitchableHistoryIds
        }

    /** Whether the displayed history row may seed a stitchable upscale copy. */
    val isDisplayedHistoryStitchable: Boolean
        get() {
            val displayedId = currentDisplayedHistoryId
            return displayedId != null && displayedId in stitchableHistoryIds
        }

    /** Upscale and UltraFix preparation are mutually exclusive with each other and generation. */
    val resultActionsIdle: Boolean
        get() = !isUpscaling && !isUltrafixPreparing
}

/** Formats an elapsed generation duration as ms / seconds / minutes+seconds. */
fun formatGenerationDuration(durationMillis: Long): String = when {
    durationMillis < 1000 -> "${durationMillis}ms"

    durationMillis < 60000 -> String.format(Locale.US, "%.1fs", durationMillis / 1000.0)

    else -> String.format(
        Locale.US,
        "%dm%ds",
        durationMillis / 60000,
        (durationMillis % 60000) / 1000,
    )
}

/**
 * Resolves the generation mode recorded for a completed run. Native reference
 * editing wins over inpaint/img2img, while an in-flight UltraFix run overrides
 * everything.
 */
fun resolveGeneratedMode(
    wasUltrafix: Boolean,
    supportsReferenceEditing: Boolean,
    hasBaseImage: Boolean,
    hasEditReferences: Boolean,
    isInpaintMode: Boolean,
): GenerationMode = when {
    wasUltrafix -> GenerationMode.ULTRAFIX
    supportsReferenceEditing && (hasBaseImage || hasEditReferences) -> GenerationMode.EDIT
    isInpaintMode -> GenerationMode.INPAINT
    hasBaseImage -> GenerationMode.IMG2IMG
    else -> GenerationMode.TXT2IMG
}

/**
 * Builds the parameters recorded for a completed generation: the in-flight
 * template contributes prompt/steps/cfg and friends, while the result bitmap is
 * the source of truth for size (SDXL crops non-1:1 ratios out of its canvas).
 */
fun buildGeneratedParameters(
    template: GenerationParameters,
    seed: Long?,
    generationTime: String?,
    bitmapWidth: Int,
    bitmapHeight: Int,
    runOnCpu: Boolean,
    mode: GenerationMode,
): GenerationParameters = template.copy(
    seed = seed,
    generationTime = generationTime,
    width = bitmapWidth,
    height = bitmapHeight,
    runOnCpu = runOnCpu,
    mode = mode,
)

/** Synthetic parameters for an imported UltraFix source (never written to history itself). */
fun buildUltrafixImportParameters(
    cfg: Float,
    width: Int,
    height: Int,
): GenerationParameters = GenerationParameters(
    steps = 0,
    cfg = cfg,
    seed = null,
    prompt = "",
    negativePrompt = "",
    generationTime = null,
    width = width,
    height = height,
    runOnCpu = false,
    mode = GenerationMode.UNKNOWN,
)

/** Result-page upscale entry: NPU runtime, installed remote upscaler, and <= 1024 px source. */
fun canOfferUpscaleAction(
    runOnCpu: Boolean,
    isRemote: Boolean,
    remoteHasUpscalers: Boolean,
    params: GenerationParameters?,
): Boolean = !runOnCpu &&
    (!isRemote || remoteHasUpscalers) &&
    params != null &&
    maxOf(params.width, params.height) <= 1024

/**
 * Result-page UltraFix entry: SDXL few-step (CFG=1) with VAE encoder enabled,
 * and an image that fits UltraFix's tiled window.
 */
fun canOfferUltrafixAction(
    useImg2img: Boolean,
    isSdxl: Boolean,
    cfg: Float,
    params: GenerationParameters?,
    canvasWidth: Int,
    canvasHeight: Int,
): Boolean = useImg2img &&
    isSdxl &&
    cfg == 1f &&
    params != null &&
    fitsUltrafixWindow(
        params.width,
        params.height,
        ultrafixTileSize(canvasWidth, canvasHeight),
    )

/**
 * Owns the result/output state and result-action coordination for the run
 * screen. All image payloads stay opaque generic types so the transitions are
 * pure JVM unit-testable without Android bitmaps or Uri instances.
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
            sourceSnapshot = if (wasUltrafix) state.sourceSnapshot else snapshot,
            stitchableHistoryIds = emptySet(),
            currentDisplayedHistoryId = null,
            pendingUltrafix = false,
        )
        return newParams
    }

    /** The just-finished result was saved to history; attach its id and stitch eligibility. */
    fun onGeneratedImagePersisted(savedId: Long, wasUltrafix: Boolean) {
        state = state.copy(
            stitchableHistoryIds = if (wasUltrafix) {
                state.stitchableHistoryIds
            } else {
                setOf(savedId)
            },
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
            stitchableHistoryIds = if (sourceIsStitchable) {
                state.stitchableHistoryIds + savedId
            } else {
                state.stitchableHistoryIds
            },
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
