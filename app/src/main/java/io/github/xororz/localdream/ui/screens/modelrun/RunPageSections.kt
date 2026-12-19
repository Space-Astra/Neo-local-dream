package io.github.xororz.localdream.ui.screens.modelrun

import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import io.github.xororz.localdream.data.HistoryItem
import io.github.xororz.localdream.ui.screens.GenerationParameters

// Result-tab section facade invoked by ModelRunPages. Each entry keeps its
// original signature and delegates to a lightweight RunPageResult* composable.

/** Empty placeholder shown on the result tab until the first image exists. */
@Composable
internal fun RunPageSectionsResultEmptyState(
    onGoToGenerate: () -> Unit,
) {
    RunPageResultEmptyState(onGoToGenerate = onGoToGenerate)
}

/** Title row of the result card with favorite, report, upscale, UltraFix and save actions. */
@Composable
internal fun RunPageSectionsResultHeader(
    currentBitmap: Bitmap?,
    isFavorite: Boolean?,
    showReportButton: Boolean,
    showUpscaleButton: Boolean,
    upscaleEnabled: Boolean,
    showUltrafixButton: Boolean,
    ultrafixEnabled: Boolean,
    onFavoriteClick: () -> Unit,
    onReportClick: () -> Unit,
    onUpscaleClick: () -> Unit,
    onUltrafixClick: () -> Unit,
    onSaveClick: (Bitmap) -> Unit,
) {
    RunPageResultHeader(
        currentBitmap = currentBitmap,
        isFavorite = isFavorite,
        showReportButton = showReportButton,
        showUpscaleButton = showUpscaleButton,
        upscaleEnabled = upscaleEnabled,
        showUltrafixButton = showUltrafixButton,
        ultrafixEnabled = ultrafixEnabled,
        onFavoriteClick = onFavoriteClick,
        onReportClick = onReportClick,
        onUpscaleClick = onUpscaleClick,
        onUltrafixClick = onUltrafixClick,
        onSaveClick = onSaveClick,
    )
}

/** Tappable result preview with a static shadowed surface and crossfaded image. */
@Composable
internal fun RunPageSectionsResultPreview(
    currentBitmap: Bitmap?,
    imageVersion: Int,
    onPreviewClick: () -> Unit,
) {
    RunPageResultPreview(
        currentBitmap = currentBitmap,
        imageVersion = imageVersion,
        onPreviewClick = onPreviewClick,
    )
}

/** Recent thumbnails below the preview; snaps back to the head when a new result arrives. */
@Composable
internal fun RunPageSectionsResultThumbnailStrip(
    recentHistory: List<HistoryItem>,
    onHistoryThumbClick: (HistoryItem) -> Unit,
) {
    RunPageResultThumbnailStrip(
        recentHistory = recentHistory,
        onHistoryThumbClick = onHistoryThumbClick,
    )
}

/** Generation parameter summary card; tap opens the full parameter dialog. */
@Composable
internal fun RunPageSectionsResultParamsCard(
    generationParams: GenerationParameters?,
    onShowParameters: () -> Unit,
) {
    RunPageResultParamsCard(
        generationParams = generationParams,
        onShowParameters = onShowParameters,
    )
}

/** Explicit UltraFix local-image import entry on the result tab. */
@Composable
internal fun RunPageSectionsUltrafixImportCard(
    ultrafixImportEnabled: Boolean,
    onImportUltrafixClick: () -> Unit,
) {
    RunPageResultUltrafixImportCard(
        ultrafixImportEnabled = ultrafixImportEnabled,
        onImportUltrafixClick = onImportUltrafixClick,
    )
}
