package io.github.xororz.localdream.ui.screens.assets

import io.github.xororz.localdream.data.assets.AssetInventoryRepository
import io.github.xororz.localdream.service.ModelDownloadService

/** Trailing action slot of an upscaler card. */
enum class UpscalerPrimaryAction { DOWNLOAD, DELETE, NONE }

fun upscalerPrimaryAction(isDownloaded: Boolean, isCustom: Boolean): UpscalerPrimaryAction = when {
    !isDownloaded && !isCustom -> UpscalerPrimaryAction.DOWNLOAD
    isDownloaded -> UpscalerPrimaryAction.DELETE
    else -> UpscalerPrimaryAction.NONE
}

fun upscalerActiveDownload(
    downloadState: ModelDownloadService.DownloadState,
    upscalerId: String,
): ModelDownloadService.DownloadState.Downloading? = (downloadState as? ModelDownloadService.DownloadState.Downloading)
    ?.takeIf { it.modelId == upscalerId }

fun upscalerBadgeLabel(
    backendLabel: String,
    isCustom: Boolean,
    customLabel: String,
): String = if (isCustom) "$backendLabel · $customLabel" else backendLabel

fun upscalerSizeLabel(
    isDownloaded: Boolean,
    sizeBytes: Long,
    notDownloadedLabel: String,
): String = if (isDownloaded) {
    AssetInventoryRepository.formatBytes(sizeBytes)
} else {
    notDownloadedLabel
}
