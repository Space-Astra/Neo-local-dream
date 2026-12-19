package io.github.xororz.localdream.ui.screens.history

import android.graphics.Bitmap
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Save
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.res.stringResource
import io.github.xororz.localdream.R
import io.github.xororz.localdream.data.HistoryItem
import io.github.xororz.localdream.ui.components.OverlayIconButton
import io.github.xororz.localdream.ui.components.ZoomableImageOverlay
import io.github.xororz.localdream.utils.decodeSampledBitmapForDisplay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Full-screen history preview with its overlay actions. The overlay decodes a
 * display-sized bitmap of [item] and reports every action explicitly so the
 * screen keeps navigation, saving and favorite persistence.
 */
@Composable
internal fun HistoryPreviewOverlay(
    item: HistoryItem,
    onDismiss: () -> Unit,
    onShowParameters: () -> Unit,
    onToggleFavorite: () -> Unit,
    onUpscale: () -> Unit,
    onSaveToGallery: () -> Unit,
    onDelete: () -> Unit,
) {
    val imagePath = item.imageFile.absolutePath
    val previewBitmap by produceState<Bitmap?>(null, imagePath) {
        value = withContext(Dispatchers.IO) {
            decodeSampledBitmapForDisplay(imagePath)
        }
    }
    ZoomableImageOverlay(
        bitmap = previewBitmap,
        onDismiss = onDismiss,
        topEndContent = {
            OverlayIconButton(
                icon = Icons.Default.Info,
                contentDescription = "View parameters",
                onClick = onShowParameters,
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
            OverlayIconButton(
                icon = Icons.Default.AutoFixHigh,
                contentDescription = stringResource(R.string.upscale),
                onClick = onUpscale,
            )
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
