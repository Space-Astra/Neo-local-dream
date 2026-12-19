package io.github.xororz.localdream.ui.screens.modelrun

import io.github.xororz.localdream.remote.RemoteProtocol

/**
 * For a fixed-1024-canvas model (SDXL / Anima) with a non-1:1 aspectRatio,
 * returns the centered (target_w, target_h) region inside the 1024x1024
 * generation canvas. The longest side is forced to canvasMax (1024), the
 * shortest side is scaled by the ratio and aligned down to a multiple of 8.
 * Returns null in all other cases (non-fixed-canvas, 1:1, malformed), meaning
 * "no padding, use canvas size directly."
 */
internal fun aspectTargetSize(
    usesFixedCanvas: Boolean,
    aspectRatio: String,
    canvasMax: Int = 1024,
): Pair<Int, Int>? {
    if (!usesFixedCanvas) return null
    val parts = aspectRatio.split(":")
    if (parts.size != 2) return null
    val rw = parts[0].toIntOrNull() ?: return null
    val rh = parts[1].toIntOrNull() ?: return null
    if (rw <= 0 || rh <= 0 || rw == rh) return null
    return if (rw >= rh) {
        val th = ((canvasMax.toDouble() * rh / rw).toInt() / 8 * 8).coerceAtLeast(8)
        Pair(canvasMax, th)
    } else {
        val tw = ((canvasMax.toDouble() * rw / rh).toInt() / 8 * 8).coerceAtLeast(8)
        Pair(tw, canvasMax)
    }
}

/**
 * GCD-reduces (width, height) into a "W:H" aspect-ratio string.
 * Used by reproduce/import paths to recover an aspect from a recorded result size.
 */
internal fun aspectRatioFromSize(width: Int, height: Int): String {
    if (width <= 0 || height <= 0) return "1:1"
    var a = width
    var b = height
    while (b != 0) {
        val t = b
        b = a % b
        a = t
    }
    return "${width / a}:${height / a}"
}

/** Default generation canvas side length for a model class. */
internal fun resolveDefaultGenerationSize(
    usesFixedCanvas: Boolean,
    runOnCpu: Boolean,
    isDit: Boolean = false,
): Int = when {
    // 1024 in 4-8 steps is where these turbo models are quick enough to feel
    // interactive; 1536 and 2048 stay available in the resolution picker.
    isDit -> 1024

    usesFixedCanvas -> 1024

    runOnCpu -> 256

    else -> 512
}

/**
 * Maps a target UltraFix denoise-step count to the denoise_strength the backend
 * needs to run exactly that many steps.
 *
 * The backend derives its start step as floor(steps * (1 - strength)) and then
 * runs (steps - start) denoising steps. Solving for a result of [denoiseSteps]
 * and aiming at the midpoint of the target integer interval gives
 * strength = (denoiseSteps - 0.5) / totalSteps: the half-step offset keeps the
 * backend's float product safely inside the right interval, so rounding error
 * (e.g. a 0.40001 that a naive ceil() would push to the next step) can never tip
 * it across an integer boundary. [denoiseSteps] is clamped to [0, totalSteps];
 * 0 collapses to the backend's minimum since it never runs zero steps.
 */
internal fun denoiseStrengthForTargetSteps(denoiseSteps: Int, totalSteps: Int): Float {
    if (totalSteps <= 0) return 0f
    val clamped = denoiseSteps.coerceIn(0, totalSteps)
    return ((clamped - 0.5f) / totalSteps).coerceIn(0f, 1f)
}

/**
 * Only an error for this model (or a model-agnostic one) is ours; an error left
 * over from a different model's process still alive in the stop grace window is
 * not.
 */
internal fun localBackendErrorAppliesToModel(errorModelId: String?, expectedModelId: String): Boolean = errorModelId == null || errorModelId == expectedModelId

/** Remote counterpart of [localBackendErrorAppliesToModel] for /status payload fields. */
internal fun remoteBackendErrorAppliesToModel(
    state: String,
    errorModelId: String?,
    expectedModelId: String,
): Boolean = state == RemoteProtocol.STATE_ERROR &&
    localBackendErrorAppliesToModel(errorModelId, expectedModelId)

/**
 * A 200 /health only proves *some* backend answers on 8081. During a model
 * switch (and the stop grace window) the previous model can still be alive, so
 * the host must also report it is running exactly [expectedModelId] at
 * [expectedWidth] x [expectedHeight].
 */
internal fun isRemoteBackendStatusReady(
    servingModelId: String?,
    state: String,
    width: Int?,
    height: Int?,
    expectedModelId: String,
    expectedWidth: Int,
    expectedHeight: Int,
): Boolean = servingModelId == expectedModelId &&
    state == RemoteProtocol.STATE_RUNNING &&
    width == expectedWidth &&
    height == expectedHeight

/** Exponential polling backoff: double the current delay, capped at [maxDelayMs]. */
internal fun nextBackendPollDelay(currentDelayMs: Long, maxDelayMs: Long): Long = (currentDelayMs * 2).coerceAtMost(maxDelayMs)
