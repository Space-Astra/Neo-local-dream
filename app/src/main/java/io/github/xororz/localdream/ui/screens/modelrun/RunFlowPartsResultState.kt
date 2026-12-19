package io.github.xororz.localdream.ui.screens.modelrun

import androidx.compose.runtime.Immutable
import io.github.xororz.localdream.ui.screens.GenerationParameters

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
        get() = shouldStitchResultOnSave(
            isInpaintMode = sourceSnapshot.isInpaintMode,
            hasCropRect = sourceSnapshot.cropRect != null,
            hasSelectedImageUri = sourceSnapshot.selectedImageUri != null,
            hasOriginalImage = sourceSnapshot.hasOriginalImage,
            displayedHistoryId = currentDisplayedHistoryId,
            stitchableHistoryIds = stitchableHistoryIds,
        )

    /** Whether the displayed history row may seed a stitchable upscale copy. */
    val isDisplayedHistoryStitchable: Boolean
        get() = isResultHistoryStitchable(currentDisplayedHistoryId, stitchableHistoryIds)

    /** Upscale and UltraFix preparation are mutually exclusive with each other and generation. */
    val resultActionsIdle: Boolean
        get() = areResultActionsIdle(isUpscaling, isUltrafixPreparing)
}
