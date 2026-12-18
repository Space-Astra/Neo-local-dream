package io.github.xororz.localdream.ui.screens.modelrun

import androidx.compose.runtime.Immutable

/**
 * Immutable snapshot of one generation request, assembled on the prompt page
 * and converted into the extras consumed by BackgroundGenerationService.
 */
@Immutable
data class GenerationBatchRequest(
    val prompt: String,
    val negativePrompt: String,
    val steps: Int,
    val cfg: Float,
    val seed: Long?,
    val width: Int,
    val height: Int,
    val effectiveWidth: Int,
    val effectiveHeight: Int,
    val denoiseStrength: Float,
    val useOpenCl: Boolean,
    val scheduler: String,
    val aspectRatio: String,
    val hasReferenceImages: Boolean = false,
    val hasImage: Boolean = false,
    val hasMask: Boolean = false,
)

/** An explicit seed pins the batch to one image; otherwise [batchCounts] is used (clamped 1..10). */
fun effectiveBatchCount(seedText: String, batchCounts: Int): Int = if (seedText.isNotBlank()) 1 else batchCounts.coerceIn(1, 10)

/**
 * Extras for one batch. A null seed is omitted (the service treats a missing
 * "seed" extra as random); reference/mask flags are only emitted when true,
 * matching the original Intent builder.
 */
fun GenerationBatchRequest.toServiceExtras(batchIndex: Int, backendHost: String): Map<String, Any> = buildMap {
    put("prompt", prompt)
    put("negative_prompt", negativePrompt)
    put("steps", steps)
    put("cfg", cfg)
    seed?.let { put("seed", it) }
    put("width", width)
    put("height", height)
    // Backend crops progress previews to the visible target rectangle, so the
    // service decodes each preview with the effective dims (target_w/h), not
    // the 1024 canvas size.
    put("effective_width", effectiveWidth)
    put("effective_height", effectiveHeight)
    put("denoise_strength", denoiseStrength)
    put("use_opencl", useOpenCl)
    put("scheduler", scheduler)
    put("aspect_ratio", aspectRatio)
    put("batch_index", batchIndex)
    put("backend_host", backendHost)
    if (hasReferenceImages) put("has_reference_images", true)
    if (hasImage) {
        put("has_image", true)
        if (hasMask) put("has_mask", true)
    }
}

/**
 * Sequential batch runner split out of ModelRunScreen. All Android and
 * coroutine plumbing is injected so the loop is unit-testable:
 *  - [startBatch] dispatches one request for the given 0-based batch index
 *  - [awaitTerminal] suspends until the service reports Complete or Error
 *  - [awaitServiceStopped] suspends until the foreground service has stopped
 *  - [resetServiceState] resets the shared generation state between batches
 */
class GenerationBatchRunner(
    private val startBatch: (GenerationBatchRequest, Int) -> Unit,
    private val awaitTerminal: suspend () -> Unit,
    private val awaitServiceStopped: suspend () -> Unit,
    private val resetServiceState: () -> Unit,
) {
    /**
     * Runs the batch sequentially, refreshing the request before each image so
     * parameters edited during a batch apply to the next one. [onFinished]
     * always runs, including when the coroutine is cancelled by an interrupt.
     */
    suspend fun run(
        count: Int,
        requestProvider: () -> GenerationBatchRequest,
        onBatchStart: (Int) -> Unit,
        onFinished: () -> Unit,
    ) {
        try {
            for (index in 0 until count.coerceAtLeast(0)) {
                onBatchStart(index + 1)
                startBatch(requestProvider(), index)
                awaitTerminal()
                awaitServiceStopped()
                resetServiceState()
            }
        } finally {
            onFinished()
        }
    }
}
