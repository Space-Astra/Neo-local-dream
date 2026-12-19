package io.github.xororz.localdream.ui.screens.modelrun

/** How many recent thumbnails the result tab shows beneath the preview. */
internal const val RESULT_THUMBNAIL_LIMIT = 20

/** Hardware label shown in the result parameter summary. */
internal fun resultBackendLabel(runOnCpu: Boolean, useOpenCL: Boolean): String = when {
    !runOnCpu -> "NPU"
    useOpenCL -> "GPU"
    else -> "CPU"
}

/**
 * The thumbnail strip only snaps back to the newest item when it is parked at
 * the head. Index <= 1 covers reading the position both before (0) and after
 * (1) the lazy list's anchoring measure pass.
 */
internal fun shouldSnapThumbStripToNewest(
    newestId: Long?,
    firstVisibleItemIndex: Int,
    firstVisibleItemScrollOffset: Int,
): Boolean = newestId != null &&
    firstVisibleItemIndex <= 1 &&
    firstVisibleItemScrollOffset == 0

/**
 * Shows the history empty state only once the initial refresh has settled, so
 * it never flashes while the first page is still being fetched.
 */
internal fun shouldShowHistoryEmptyState(itemCount: Int, refreshSettled: Boolean): Boolean = itemCount == 0 && refreshSettled

/** Select-all flips to deselect-all once every matching history row is selected. */
internal fun isAllHistorySelected(totalCount: Int, selectedCount: Int): Boolean = totalCount > 0 && selectedCount >= totalCount
