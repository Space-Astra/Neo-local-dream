package io.github.xororz.localdream.ui.screens.modelrun

import androidx.compose.runtime.Immutable
import io.github.xororz.localdream.data.GenerationDefaults
import io.github.xororz.localdream.data.GenerationPrefs
import io.github.xororz.localdream.data.Resolution
import io.github.xororz.localdream.ui.screens.defaultGenerationSize
import io.github.xororz.localdream.ui.screens.snapDitSize

/** Result of resolving per-model preferences/defaults on first composition. */
@Immutable
data class InitialGenerationParameters(
    val state: GenerationParameterState,
    val shouldPersist: Boolean,
)

/**
 * Resolves the prompt-page controls when the screen first loads a model.
 * First runs start from the model's resolved defaults; later runs restore
 * per-model preferences (global fallbacks are baked into [GenerationPrefs]),
 * clamp DiT sizes to supported steps, and drop remote resolutions the host
 * does not offer.
 */
fun resolveInitialGenerationParameters(
    prefs: GenerationPrefs,
    defaults: GenerationDefaults,
    usesFixedCanvas: Boolean,
    runOnCpu: Boolean,
    isDit: Boolean,
    useImg2img: Boolean,
    allowedRemoteSizes: List<Resolution>? = null,
): InitialGenerationParameters {
    val isFirstRun = !prefs.hasSaved
    val defaultSize = defaultGenerationSize(
        usesFixedCanvas = usesFixedCanvas,
        runOnCpu = runOnCpu,
        isDit = isDit,
    )
    var width = when {
        usesFixedCanvas -> 1024
        prefs.width == -1 -> defaultSize
        else -> if (isDit) snapDitSize(prefs.width.toFloat()) else prefs.width
    }
    var height = when {
        usesFixedCanvas -> 1024
        prefs.height == -1 -> defaultSize
        else -> if (isDit) snapDitSize(prefs.height.toFloat()) else prefs.height
    }
    // Preferences are keyed by bare modelId and shared with a local model of
    // the same id, so the saved resolution may be a patch the HOST doesn't
    // have (e.g. 768 saved locally, host only has 512). Sending it would make
    // the host silently fall back to 512 while this screen still generates at
    // 768 - shape mismatch.
    if (allowedRemoteSizes != null && !usesFixedCanvas && !runOnCpu && !isDit) {
        if (allowedRemoteSizes.none { it.width == width && it.height == height }) {
            width = 512
            height = 512
        }
    }
    val state = GenerationParameterState(
        prompt = if (isFirstRun) defaults.prompt else prefs.prompt,
        negativePrompt = if (isFirstRun) defaults.negativePrompt else prefs.negativePrompt,
        steps = if (isFirstRun) defaults.steps else prefs.steps,
        cfg = if (isFirstRun) defaults.cfg else prefs.cfg,
        seed = prefs.seed,
        denoiseStrength = if (isFirstRun) defaults.denoiseStrength else prefs.denoiseStrength,
        useOpenCl = prefs.useOpenCL,
        batchCounts = prefs.batchCounts,
        scheduler = if (isFirstRun) defaults.scheduler else prefs.scheduler,
        // Without img2img the backend has no VAE encoder, so a stored
        // non-1:1 ratio would silently fall back to 1024x1024 anyway.
        aspectRatio = if (useImg2img) prefs.aspectRatio else "1:1",
        width = width,
        height = height,
    )
    val shouldPersist = isFirstRun ||
        (isDit && (prefs.width != width || prefs.height != height))
    return InitialGenerationParameters(state = state, shouldPersist = shouldPersist)
}

/**
 * Builds the snapshot persisted by reset. Live width/height stay untouched,
 * while the persisted record gets the default canvas size for this model class.
 */
internal fun buildResetDefaultsSnapshot(
    defaults: GenerationDefaults,
    usesFixedCanvas: Boolean,
    runOnCpu: Boolean,
    isDit: Boolean,
    useOpenCl: Boolean,
): GenerationParameterState {
    val defaultSize = defaultGenerationSize(
        usesFixedCanvas = usesFixedCanvas,
        runOnCpu = runOnCpu,
        isDit = isDit,
    )
    return GenerationParameterState(
        prompt = defaults.prompt,
        negativePrompt = defaults.negativePrompt,
        steps = defaults.steps,
        cfg = defaults.cfg,
        seed = defaults.seed,
        denoiseStrength = defaults.denoiseStrength,
        useOpenCl = useOpenCl,
        batchCounts = defaults.batchCounts,
        scheduler = defaults.scheduler,
        aspectRatio = defaults.aspectRatio,
        width = defaultSize,
        height = defaultSize,
    )
}
