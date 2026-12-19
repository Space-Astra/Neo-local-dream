package io.github.xororz.localdream.ui.screens.modelrun

/**
 * Visibility and enabled state of the result header's quick actions. A null
 * state from [deriveResultQuickActionsState] means the whole action row is
 * hidden because no result bitmap is available yet.
 */
internal data class ResultQuickActionsState(
    val showFavorite: Boolean,
    val showReport: Boolean,
    val showUpscale: Boolean,
    val upscaleEnabled: Boolean,
    val showUltrafix: Boolean,
    val ultrafixEnabled: Boolean,
)

/**
 * Derives which quick actions the result header shows. Without a bitmap the
 * row is hidden entirely; with one, favorite depends on a history row to mark,
 * report/upscale/UltraFix follow their feature gates, and enabled only applies
 * to buttons that are actually shown.
 */
internal fun deriveResultQuickActionsState(
    hasBitmap: Boolean,
    isFavorite: Boolean?,
    showReportButton: Boolean,
    showUpscaleButton: Boolean,
    upscaleEnabled: Boolean,
    showUltrafixButton: Boolean,
    ultrafixEnabled: Boolean,
): ResultQuickActionsState? = if (!hasBitmap) {
    null
} else {
    ResultQuickActionsState(
        showFavorite = isFavorite != null,
        showReport = showReportButton,
        showUpscale = showUpscaleButton,
        upscaleEnabled = showUpscaleButton && upscaleEnabled,
        showUltrafix = showUltrafixButton,
        ultrafixEnabled = showUltrafixButton && ultrafixEnabled,
    )
}

/** The result thumbnail strip is shown only once there is more than one recent image. */
internal fun shouldShowResultThumbnailStrip(itemCount: Int): Boolean = itemCount > 1

/** Generation time fallback shown in the result parameter summary. */
internal fun resultGenerationTimeLabel(generationTime: String?): String = generationTime ?: "unknown"
