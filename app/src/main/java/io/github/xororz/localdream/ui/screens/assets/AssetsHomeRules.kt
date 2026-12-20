package io.github.xororz.localdream.ui.screens.assets

import androidx.compose.runtime.Immutable
import io.github.xororz.localdream.data.assets.ModelAssetItem
import io.github.xororz.localdream.data.assets.StorageOverview
import io.github.xororz.localdream.service.ModelDownloadService

/** Pages of the Assets screen pager, in display order. */
enum class AssetsHomeTab {
    MODELS,
    DOWNLOADS,
    UPSCALERS,
    ADDONS,
    PRESETS,
    STORAGE,
}

val assetsHomeTabs: List<AssetsHomeTab> = AssetsHomeTab.entries

/** Maps a pager page to its tab, keeping the historical storage-tab fallback. */
fun assetsHomeTabAt(page: Int): AssetsHomeTab = AssetsHomeTab.entries.getOrNull(page) ?: AssetsHomeTab.STORAGE

/** Inventory is refreshed only after a download finishes successfully. */
fun assetsHomeShouldRefreshOnDownloadState(
    downloadState: ModelDownloadService.DownloadState,
): Boolean = downloadState is ModelDownloadService.DownloadState.Success

enum class AssetsHomeStorageSegmentKind {
    MODELS,
    UPSCALERS,
    HISTORY,
    ADDONS,
    CACHES,
}

@Immutable
data class AssetsHomeStorageSegment(
    val kind: AssetsHomeStorageSegmentKind,
    val bytes: Long,
    val fraction: Float,
) {
    val isVisible: Boolean
        get() = fraction > ASSETS_HOME_MIN_SEGMENT_FRACTION
}

private const val ASSETS_HOME_MIN_SEGMENT_FRACTION = 0.008f

/**
 * Builds the storage bar slices/legend entries in their fixed display order.
 * Slices use the same net buckets as [StorageOverview.totalManagedBytes]:
 * shared-weight savings are subtracted from the Models slice, and cleanable
 * temporary files are part of Caches, so the legend always adds up to the
 * "Managed" total shown in the header.
 */
fun assetsHomeStorageSegments(overview: StorageOverview): List<AssetsHomeStorageSegment> {
    val modelsBytes = (overview.modelsBytes - overview.savedByDedupBytes).coerceAtLeast(0L)
    val addonsBytes = overview.embeddingsBytes + overview.lorasBytes + overview.tagDictBytes
    val cachesBytes = overview.modelCacheBytes + overview.appCacheBytes + overview.cleanableTempBytes
    val totalBytes = (
        modelsBytes +
            overview.upscalersBytes +
            overview.historyBytes +
            addonsBytes +
            cachesBytes
        ).coerceAtLeast(1L)
    return listOf(
        AssetsHomeStorageSegmentKind.MODELS to modelsBytes,
        AssetsHomeStorageSegmentKind.UPSCALERS to overview.upscalersBytes,
        AssetsHomeStorageSegmentKind.HISTORY to overview.historyBytes,
        AssetsHomeStorageSegmentKind.ADDONS to addonsBytes,
        AssetsHomeStorageSegmentKind.CACHES to cachesBytes,
    ).map { (kind, bytes) ->
        AssetsHomeStorageSegment(
            kind = kind,
            bytes = bytes,
            fraction = (bytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f),
        )
    }
}

/** Quick clean is available once loaded and either temp files or image cache exist. */
fun assetsHomeCanQuickClean(isLoaded: Boolean, overview: StorageOverview): Boolean = isLoaded && (overview.cleanableTempBytes + overview.appCacheBytes) > 0L

sealed interface AssetsHomeQuickCleanFeedback {
    data class Freed(val bytes: Long) : AssetsHomeQuickCleanFeedback
    data object NothingToClean : AssetsHomeQuickCleanFeedback
}

fun assetsHomeQuickCleanFeedback(
    freedTempBytes: Long,
    freedImageBytes: Long,
): AssetsHomeQuickCleanFeedback {
    val totalFreed = freedTempBytes + freedImageBytes
    return if (totalFreed > 0L) {
        AssetsHomeQuickCleanFeedback.Freed(totalFreed)
    } else {
        AssetsHomeQuickCleanFeedback.NothingToClean
    }
}

/** Installed model ids passed to the backup dialog. */
fun assetsHomeInstalledModelIds(models: List<ModelAssetItem>): Set<String> = models.map { it.id }.toSet()
