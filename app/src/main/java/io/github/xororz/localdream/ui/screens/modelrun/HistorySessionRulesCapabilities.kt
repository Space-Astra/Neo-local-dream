package io.github.xororz.localdream.ui.screens.modelrun

import androidx.compose.runtime.Immutable

/** Whether the history detail preview can offer upscale / UltraFix actions. */
@Immutable
data class HistoryDetailCapabilities(
    val canUpscale: Boolean,
    val canUltrafix: Boolean,
)

/**
 * Pure gating rules for the history-detail overlay. Mirrors the result-page
 * limits, applied to the previewed item's recorded dimensions.
 */
fun historyDetailCapabilities(
    bitmapReady: Boolean,
    detailIdle: Boolean,
    modelRunOnCpu: Boolean?,
    isRemote: Boolean,
    remoteHasUpscalers: Boolean,
    useImg2img: Boolean,
    modelIsSdxl: Boolean,
    cfg: Float,
    imageWidth: Int,
    imageHeight: Int,
    canvasWidth: Int,
    canvasHeight: Int,
): HistoryDetailCapabilities {
    val ready = bitmapReady && detailIdle
    val canUpscale = ready &&
        modelRunOnCpu == false &&
        (!isRemote || remoteHasUpscalers) &&
        maxOf(imageWidth, imageHeight) <= 1024
    val canUltrafix = ready &&
        useImg2img &&
        modelIsSdxl &&
        cfg == 1f &&
        fitsUltrafixWindow(
            imageWidth,
            imageHeight,
            ultrafixTileSize(canvasWidth, canvasHeight),
        )
    return HistoryDetailCapabilities(canUpscale = canUpscale, canUltrafix = canUltrafix)
}
