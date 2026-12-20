package io.github.xororz.localdream.ui.screens.upscale

import io.github.xororz.localdream.data.DownloadProgress

/** Trailing indicator shown on an upscaler model card. */
enum class UpscalerDialogCardStatus {
    DOWNLOADING,
    DOWNLOAD,
    SELECTED,
    NONE,
}

/** Mirrors the card's original precedence: downloading, then downloadable, then selected. */
fun upscalerDialogCardStatus(
    isDownloading: Boolean,
    isDownloaded: Boolean,
    isSelected: Boolean,
): UpscalerDialogCardStatus = when {
    isDownloading -> UpscalerDialogCardStatus.DOWNLOADING
    !isDownloaded -> UpscalerDialogCardStatus.DOWNLOAD
    isSelected -> UpscalerDialogCardStatus.SELECTED
    else -> UpscalerDialogCardStatus.NONE
}

/** Only the model currently being downloaded receives the shared download progress. */
fun upscalerDialogCardProgress(
    upscalerId: String,
    downloadingUpscalerId: String?,
    downloadProgress: DownloadProgress?,
): DownloadProgress? = if (upscalerId == downloadingUpscalerId) downloadProgress else null

/** Position of one scale option inside the connected toggle-button group. */
enum class UpscalerDialogScaleSlot {
    LEADING,
    MIDDLE,
    TRAILING,
}

/** Index 0 always leads, matching the original branch order for any group size. */
fun upscalerDialogScaleSlot(index: Int, count: Int): UpscalerDialogScaleSlot = when {
    index == 0 -> UpscalerDialogScaleSlot.LEADING
    index == count - 1 -> UpscalerDialogScaleSlot.TRAILING
    else -> UpscalerDialogScaleSlot.MIDDLE
}
