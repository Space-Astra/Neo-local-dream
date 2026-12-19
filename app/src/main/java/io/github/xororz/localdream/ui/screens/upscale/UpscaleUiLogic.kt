package io.github.xororz.localdream.ui.screens.upscale

import io.github.xororz.localdream.data.DownloadProgress
import io.github.xororz.localdream.service.ModelDownloadService

const val UPSCALE_INPUT_MAX_PIXELS: Long = 2048L * 2048L
const val UPSCALE_MIN_ZOOM = 1f
const val UPSCALE_MAX_ZOOM = 5f
private const val UPSCALED_TEMP_PREFIX = "upscaled_temp_"

/** Pixel budget guard applied only to the memory-constrained "filter" flavor. */
fun exceedsUpscaleInputBudget(width: Int, height: Int, enforceMaxPixels: Boolean): Boolean {
    if (!enforceMaxPixels) return false
    return width.toLong() * height.toLong() > UPSCALE_INPUT_MAX_PIXELS
}

data class UpscaleViewTransform(
    val scale: Float = 1f,
    val offsetX: Float = 0f,
    val offsetY: Float = 0f,
) {
    val isDefault: Boolean
        get() = scale == 1f && offsetX == 0f && offsetY == 0f
}

/** Applies a pinch/pan gesture step, keeping zoom in the 1x..5x band. */
fun applyUpscaleGesture(
    current: UpscaleViewTransform,
    panX: Float,
    panY: Float,
    zoom: Float,
): UpscaleViewTransform {
    val newScale = (current.scale * zoom).coerceIn(UPSCALE_MIN_ZOOM, UPSCALE_MAX_ZOOM)
    return UpscaleViewTransform(
        scale = newScale,
        offsetX = current.offsetX + panX,
        offsetY = current.offsetY + panY,
    )
}

fun upscaledTempFileName(timestamp: Long, hasAlpha: Boolean): String = "$UPSCALED_TEMP_PREFIX$timestamp." + if (hasAlpha) "png" else "jpg"

fun isUpscaledTempFileName(name: String): Boolean = name.startsWith(UPSCALED_TEMP_PREFIX) &&
    (name.endsWith(".jpg") || name.endsWith(".png"))

fun upscalerSelectedKey(modelId: String): String = "${modelId}_selected_upscaler"

fun upscaleScaleKey(modelId: String): String = "${modelId}_upscale_scale"

enum class UpscalerConfirmAction { IGNORE, PROMPT_DOWNLOAD, PROCEED }

fun upscalerConfirmAction(hasSelection: Boolean, isDownloaded: Boolean): UpscalerConfirmAction = when {
    !hasSelection -> UpscalerConfirmAction.IGNORE
    !isDownloaded -> UpscalerConfirmAction.PROMPT_DOWNLOAD
    else -> UpscalerConfirmAction.PROCEED
}

enum class UltrafixHandoffDecision { OPEN_PICKER, SHOW_LOCAL_ONLY, SHOW_EMPTY }

fun ultrafixHandoffDecision(
    isRemote: Boolean,
    hasDownloadedSdxl: () -> Boolean,
): UltrafixHandoffDecision = when {
    isRemote -> UltrafixHandoffDecision.SHOW_LOCAL_ONLY
    !hasDownloadedSdxl() -> UltrafixHandoffDecision.SHOW_EMPTY
    else -> UltrafixHandoffDecision.OPEN_PICKER
}

data class UpscalerDownloadUiState(
    val downloadingUpscalerId: String? = null,
    val downloadProgress: DownloadProgress? = null,
)

sealed interface UpscalerDownloadFeedback {
    data object Completed : UpscalerDownloadFeedback
    data class Failed(val message: String) : UpscalerDownloadFeedback
}

data class UpscalerDownloadTransition(
    val state: UpscalerDownloadUiState,
    val refreshUpscalerId: String? = null,
    val feedback: UpscalerDownloadFeedback? = null,
)

/** Maps a download-service state emission onto the dialog's download indicator. */
fun reduceUpscalerDownload(
    current: UpscalerDownloadUiState,
    state: ModelDownloadService.DownloadState,
    knownUpscalerIds: Set<String>,
): UpscalerDownloadTransition = when (state) {
    is ModelDownloadService.DownloadState.Downloading -> {
        if (state.modelId in knownUpscalerIds) {
            UpscalerDownloadTransition(
                state = current.copy(
                    downloadingUpscalerId = state.modelId,
                    downloadProgress = DownloadProgress(
                        progress = state.progress,
                        downloadedBytes = state.downloadedBytes,
                        totalBytes = state.totalBytes,
                    ),
                ),
            )
        } else {
            UpscalerDownloadTransition(current)
        }
    }

    is ModelDownloadService.DownloadState.Extracting -> {
        if (state.modelId in knownUpscalerIds) {
            UpscalerDownloadTransition(
                state = current.copy(
                    downloadingUpscalerId = state.modelId,
                    downloadProgress = null,
                ),
            )
        } else {
            UpscalerDownloadTransition(current)
        }
    }

    is ModelDownloadService.DownloadState.Success -> UpscalerDownloadTransition(
        state = UpscalerDownloadUiState(),
        refreshUpscalerId = state.modelId,
        feedback = UpscalerDownloadFeedback.Completed,
    )

    is ModelDownloadService.DownloadState.Error -> UpscalerDownloadTransition(
        state = UpscalerDownloadUiState(),
        feedback = UpscalerDownloadFeedback.Failed(state.message),
    )

    ModelDownloadService.DownloadState.Idle -> {
        val next = if (
            current.downloadingUpscalerId != null && current.downloadProgress == null
        ) {
            current.copy(downloadingUpscalerId = null)
        } else {
            current
        }
        UpscalerDownloadTransition(next)
    }
}
