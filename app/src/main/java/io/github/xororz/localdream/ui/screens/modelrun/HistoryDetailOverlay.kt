package io.github.xororz.localdream.ui.screens.modelrun

import android.graphics.Bitmap
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Save
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import io.github.xororz.localdream.data.HistoryItem
import io.github.xororz.localdream.ui.components.OverlayIconButton
import io.github.xororz.localdream.ui.components.ZoomableImageOverlay
import io.github.xororz.localdream.utils.decodeSampledBitmapForDisplay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Full-screen history detail preview with its overlay actions. All model and
 * run state is passed in explicitly; the preview decodes its own downsampled
 * bitmap and hands that bitmap back as a fallback when upscale / UltraFix asks
 * the screen to load the full-resolution file into the result page.
 */
@Composable
internal fun HistoryDetailOverlay(
    item: HistoryItem,
    detailIdle: Boolean,
    modelRunOnCpu: Boolean?,
    isRemote: Boolean,
    remoteHasUpscalers: Boolean,
    useImg2img: Boolean,
    modelIsSdxl: Boolean,
    cfg: Float,
    canvasWidth: Int,
    canvasHeight: Int,
    onDismiss: () -> Unit,
    onViewParameters: () -> Unit,
    onToggleFavorite: () -> Unit,
    onUpscale: (Bitmap?) -> Unit,
    onUltrafix: (Bitmap?) -> Unit,
    onSaveToGallery: () -> Unit,
    onDelete: () -> Unit,
) {
    val detailImagePath = item.imageFile.absolutePath
    val historyBitmap by produceState<Bitmap?>(null, detailImagePath) {
        value = withContext(Dispatchers.IO) {
            decodeSampledBitmapForDisplay(detailImagePath)
        }
    }
    val capabilities = historyDetailCapabilities(
        bitmapReady = historyBitmap != null,
        detailIdle = detailIdle,
        modelRunOnCpu = modelRunOnCpu,
        isRemote = isRemote,
        remoteHasUpscalers = remoteHasUpscalers,
        useImg2img = useImg2img,
        modelIsSdxl = modelIsSdxl,
        cfg = cfg,
        imageWidth = item.params.width,
        imageHeight = item.params.height,
        canvasWidth = canvasWidth,
        canvasHeight = canvasHeight,
    )
    ZoomableImageOverlay(
        bitmap = historyBitmap,
        onDismiss = onDismiss,
        topEndContent = {
            OverlayIconButton(
                icon = Icons.Default.Info,
                contentDescription = "View parameters",
                onClick = onViewParameters,
            )
            OverlayIconButton(
                icon = if (item.favorite) {
                    Icons.Default.Favorite
                } else {
                    Icons.Default.FavoriteBorder
                },
                contentDescription = "toggle favorite",
                onClick = onToggleFavorite,
            )
            if (capabilities.canUpscale) {
                OverlayIconButton(
                    icon = Icons.Default.AutoFixHigh,
                    contentDescription = "upscale image",
                    onClick = { onUpscale(historyBitmap) },
                )
            }
            if (capabilities.canUltrafix) {
                OverlayIconButton(
                    icon = Icons.Default.AutoAwesome,
                    contentDescription = "ultrafix image",
                    onClick = { onUltrafix(historyBitmap) },
                )
            }
            OverlayIconButton(
                icon = Icons.Default.Save,
                contentDescription = "Save to gallery",
                onClick = onSaveToGallery,
            )
            OverlayIconButton(
                icon = Icons.Default.Delete,
                contentDescription = "Delete image",
                onClick = onDelete,
            )
        },
    )
}
