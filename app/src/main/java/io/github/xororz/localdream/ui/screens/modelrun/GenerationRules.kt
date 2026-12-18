package io.github.xororz.localdream.ui.screens.modelrun

/**
 * Pure enablement rule for the Generate button: no generation, upscale or
 * UltraFix preparation in flight; the backend must be ready and no longer
 * checking (model loading is non-blocking, so this gate is the only thing
 * stopping generation while it warms up); a picked img2img image must have
 * finished encoding.
 */
fun canStartGeneration(
    serviceProgress: Boolean,
    isRunning: Boolean,
    isUpscaling: Boolean,
    isUltrafixPreparing: Boolean,
    backendReady: Boolean,
    isCheckingBackend: Boolean,
    hasPendingImage: Boolean,
    imageEncodeDone: Boolean,
): Boolean = !serviceProgress &&
    !isRunning &&
    !isUpscaling &&
    !isUltrafixPreparing &&
    backendReady &&
    !isCheckingBackend &&
    (!hasPendingImage || imageEncodeDone)

/** Tile side used by UltraFix: at least 512 px, or the larger current generation side. */
fun ultrafixTileSize(currentWidth: Int, currentHeight: Int): Int = maxOf(currentWidth, currentHeight, 512)

/**
 * Whether an image fits UltraFix's tiled window: the long side must be above
 * the upscale ceiling (1024) and the short side at least [tileSize]. Shared by
 * result-page gating, history-detail gating, the import dialog and the
 * Upscale -> UltraFix handoff.
 */
fun fitsUltrafixWindow(width: Int, height: Int, tileSize: Int): Boolean = maxOf(width, height) > 1024 && minOf(width, height) >= tileSize
