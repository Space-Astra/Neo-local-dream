package io.github.xororz.localdream.ui.screens.modelrun

import io.github.xororz.localdream.data.GenerationMode
import io.github.xororz.localdream.ui.screens.GenerationParameters
import java.util.Locale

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
 * Only stitch when the shown result is an inpaint output that still has every
 * piece of its original-source snapshot and belongs to the stitchable history set.
 */
internal fun shouldStitchResultOnSave(
    isInpaintMode: Boolean,
    hasCropRect: Boolean,
    hasSelectedImageUri: Boolean,
    hasOriginalImage: Boolean,
    displayedHistoryId: Long?,
    stitchableHistoryIds: Set<Long>,
): Boolean = isInpaintMode &&
    hasCropRect &&
    hasSelectedImageUri &&
    hasOriginalImage &&
    displayedHistoryId != null &&
    displayedHistoryId in stitchableHistoryIds

/** Whether the displayed history row may seed a stitchable upscale copy. */
internal fun isResultHistoryStitchable(
    displayedHistoryId: Long?,
    stitchableHistoryIds: Set<Long>,
): Boolean = displayedHistoryId != null && displayedHistoryId in stitchableHistoryIds

/** Upscale and UltraFix preparation are mutually exclusive with each other and generation. */
internal fun areResultActionsIdle(
    isUpscaling: Boolean,
    isUltrafixPreparing: Boolean,
): Boolean = !isUpscaling && !isUltrafixPreparing

/**
 * Stitchable id set after a freshly generated image is persisted: a normal run
 * starts a fresh set containing only its own id, while an UltraFix result keeps
 * the pre-existing set untouched.
 */
internal fun stitchableIdsAfterPersist(
    current: Set<Long>,
    savedId: Long,
    wasUltrafix: Boolean,
): Set<Long> = if (wasUltrafix) current else setOf(savedId)

/** Stitchable id set after an upscaled copy is saved; only stitchable sources extend the set. */
internal fun stitchableIdsAfterUpscaleSaved(
    current: Set<Long>,
    savedId: Long,
    sourceIsStitchable: Boolean,
): Set<Long> = if (sourceIsStitchable) current + savedId else current

/**
 * Source snapshot recorded with a completed generation: an UltraFix run keeps
 * the previous snapshot so its output still stitches back to the original
 * inpaint source, while every other run adopts the newly captured snapshot.
 */
internal fun <T> sourceSnapshotAfterGeneration(
    previous: T,
    captured: T,
    wasUltrafix: Boolean,
): T = if (wasUltrafix) previous else captured
