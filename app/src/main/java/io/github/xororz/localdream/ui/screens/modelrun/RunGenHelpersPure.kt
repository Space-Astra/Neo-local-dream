package io.github.xororz.localdream.ui.screens.modelrun

import io.github.xororz.localdream.data.GenerationDefaults
import io.github.xororz.localdream.ui.screens.GenerationParameters
import kotlin.math.roundToInt
import org.json.JSONArray

/**
 * Immutable launch plan for one prompt-page UltraFix run: the prompt/template
 * selection, tile geometry, derived denoise strength and service extras all
 * resolved before any Android file, Intent or coroutine work starts.
 */
internal data class UltrafixLaunchPlan(
    val prompt: String,
    val negativePrompt: String,
    val totalSteps: Int,
    val cfg: Float,
    val seedText: String,
    val width: Int,
    val height: Int,
    val tileSize: Int,
    val denoiseStrength: Float,
    val scheduler: String,
    val template: GenerationParameters,
    val extras: Map<String, Any>,
)

/**
 * Resolves everything an UltraFix launch needs from the live parameter and
 * prompt snapshots plus the displayed bitmap dimensions. Pure so the prompt
 * selection, step rounding, strength derivation and extras can be unit-tested
 * without Android.
 */
internal fun planUltrafixLaunch(
    parameters: GenerationParameterState,
    ultrafix: UltrafixParameterState,
    promptText: String,
    negativePromptText: String,
    baseWidth: Int,
    baseHeight: Int,
    backendHost: String,
): UltrafixLaunchPlan {
    val tileSize = maxOf(parameters.width, parameters.height)
    val totalSteps = ultrafix.steps.roundToInt()
    // Same derivation as ultrafixDenoiseStrength: aim at the midpoint of the
    // requested step interval so the backend runs exactly that many steps.
    val denoiseStrength = denoiseStrengthForTargetSteps(ultrafix.denoiseSteps, totalSteps)
    // When quality-denoise is on (default), UltraFix runs on neutral quality
    // tags instead of the prompt-page prompt; off uses the box prompt.
    val prompt = if (ultrafix.qualityDenoise) {
        GenerationDefaults.ULTRAFIX_QUALITY_PROMPT
    } else {
        promptText
    }
    val template = buildUltrafixGenerationTemplate(
        steps = totalSteps,
        cfg = parameters.cfg,
        prompt = prompt,
        negativePrompt = negativePromptText,
        width = baseWidth,
        height = baseHeight,
        denoiseStrength = denoiseStrength,
        scheduler = parameters.scheduler,
    )
    val extras = buildUltrafixServiceExtras(
        prompt = prompt,
        negativePrompt = negativePromptText,
        steps = totalSteps,
        cfg = parameters.cfg,
        seedText = parameters.seed,
        width = baseWidth,
        height = baseHeight,
        denoiseStrength = denoiseStrength,
        scheduler = parameters.scheduler,
        tileSize = tileSize,
        backendHost = backendHost,
    )
    return UltrafixLaunchPlan(
        prompt = prompt,
        negativePrompt = negativePromptText,
        totalSteps = totalSteps,
        cfg = parameters.cfg,
        seedText = parameters.seed,
        width = baseWidth,
        height = baseHeight,
        tileSize = tileSize,
        denoiseStrength = denoiseStrength,
        scheduler = parameters.scheduler,
        template = template,
        extras = extras,
    )
}

/** Template recorded for the current prompt-page batch parameters. */
internal fun buildLivePromptGenerationTemplate(
    parameters: GenerationParameterState,
    runOnCpu: Boolean,
): GenerationParameters = buildPromptGenerationTemplate(
    steps = parameters.steps.roundToInt(),
    cfg = parameters.cfg,
    prompt = parameters.prompt,
    negativePrompt = parameters.negativePrompt,
    width = parameters.width,
    height = parameters.height,
    runOnCpu = runOnCpu,
    denoiseStrength = parameters.denoiseStrength,
    useOpenCL = parameters.useOpenCl,
    scheduler = parameters.scheduler,
)

/**
 * Freezes the selected reference payloads for one batch. Unsupported models
 * never read the reference list (the payload mapper is not invoked).
 */
internal fun <TRef> freezeBatchReferencePayloads(
    supportsReferenceEditing: Boolean,
    references: List<TRef>,
    payload: (TRef) -> String,
): List<String> = if (supportsReferenceEditing) references.map(payload) else emptyList()

/** Serializes frozen reference payloads for dit_references.json, preserving selection order. */
internal fun encodeDitReferencesJson(payloads: List<String>): String {
    val json = JSONArray()
    payloads.forEach { json.put(it) }
    return json.toString()
}

/**
 * Captures the edit snapshot that a completed result needs for later inpaint
 * stitching. The mask only applies in inpaint mode, matching the original
 * inline snapshot construction.
 */
internal fun <TImage, TUri, TRect, TRef, TPath> RunCleanupImageEditState<TImage, TUri, TRect, TRef, TPath>.toResultSourceSnapshot(): ResultSourceSnapshot<TImage, TUri, TRect> = ResultSourceSnapshot(
    isInpaintMode = isInpaintMode,
    selectedImageUri = selectedImageUri,
    cropRect = cropRect,
    maskBitmap = if (isInpaintMode) maskBitmap else null,
    drawingOverlayBitmap = drawingOverlayBitmap,
    hasOriginalImage = hasOriginalImageForStitch,
)

/** Completed results move to the result page only from page 0 with advanced settings closed. */
internal fun shouldAdvanceToResultPage(currentPage: Int, showAdvancedSettings: Boolean): Boolean = currentPage == 0 && !showAdvancedSettings
