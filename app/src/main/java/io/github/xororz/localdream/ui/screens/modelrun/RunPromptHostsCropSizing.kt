package io.github.xororz.localdream.ui.screens.modelrun

/**
 * Resolves the crop editor's target size from the same aspect helper used by
 * generation and upload padding, falling back to the configured canvas when
 * padding does not apply (non-fixed canvas, square or malformed ratio).
 */
internal fun resolveRunPromptHostCropSize(
    usesFixedCanvas: Boolean,
    aspectRatio: String,
    currentWidth: Int,
    currentHeight: Int,
): Pair<Int, Int> = aspectTargetSize(usesFixedCanvas, aspectRatio)
    ?: (currentWidth to currentHeight)
