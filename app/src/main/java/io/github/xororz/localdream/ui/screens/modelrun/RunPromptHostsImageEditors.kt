package io.github.xororz.localdream.ui.screens.modelrun

import android.graphics.Bitmap
import android.graphics.Rect as AndroidRect
import android.net.Uri
import androidx.compose.runtime.Composable
import io.github.xororz.localdream.ui.screens.CropImageScreen
import io.github.xororz.localdream.ui.screens.DrawScreen
import io.github.xororz.localdream.ui.screens.InpaintScreen
import io.github.xororz.localdream.ui.screens.PathData

/**
 * Hosts the crop editor for a picked base image. Renders nothing unless a crop
 * request is active; the crop target dimensions come from the same aspect
 * helper used by generation and upload padding. Every piece of state and every
 * callback is passed in explicitly.
 */
@Composable
internal fun RunPromptHostsCropEditor(
    visible: Boolean,
    imageUri: Uri?,
    usesFixedCanvas: Boolean,
    aspectRatio: String,
    currentWidth: Int,
    currentHeight: Int,
    onCropComplete: (Bitmap, AndroidRect) -> Unit,
    onCancel: () -> Unit,
) {
    if (!visible || imageUri == null) return
    val (targetWidth, targetHeight) = resolveRunPromptHostCropSize(
        usesFixedCanvas = usesFixedCanvas,
        aspectRatio = aspectRatio,
        currentWidth = currentWidth,
        currentHeight = currentHeight,
    )
    CropImageScreen(
        imageUri = imageUri,
        width = targetWidth,
        height = targetHeight,
        onCropComplete = { _, bitmap, rect -> onCropComplete(bitmap, rect) },
        onCancel = onCancel,
    )
}

/**
 * Hosts the inpaint mask editor and the drawing editor for the cropped base
 * image. Each overlay keeps the screen's existing visibility, existing-mask
 * restore semantics and callbacks; nothing renders without a cropped base.
 */
@Composable
internal fun RunPromptHostsMaskDrawingEditors(
    croppedBitmap: Bitmap?,
    maskBitmap: Bitmap?,
    isInpaintMode: Boolean,
    savedPathHistory: List<PathData>?,
    savedMaskInverted: Boolean,
    showInpaintScreen: Boolean,
    showDrawScreen: Boolean,
    onInpaintComplete: (String, Bitmap, List<PathData>, Boolean) -> Unit,
    onInpaintCancel: () -> Unit,
    onDrawingSaved: suspend (Bitmap, Bitmap) -> Unit,
    onDrawCancel: () -> Unit,
) {
    val originalBitmap = croppedBitmap ?: return
    if (showInpaintScreen) {
        InpaintScreen(
            originalBitmap = originalBitmap,
            existingMaskBitmap = if (isInpaintMode) maskBitmap else null,
            existingPathHistory = savedPathHistory,
            existingMaskInverted = if (isInpaintMode) savedMaskInverted else false,
            onInpaintComplete = { maskBase64, _, maskBmp, pathHistory, maskInverted ->
                onInpaintComplete(maskBase64, maskBmp, pathHistory, maskInverted)
            },
            onCancel = onInpaintCancel,
        )
    }
    if (showDrawScreen) {
        DrawScreen(
            originalBitmap = originalBitmap,
            onDrawingSaved = { sketchedBitmap, drawing ->
                onDrawingSaved(sketchedBitmap, drawing)
            },
            onNavigateBack = onDrawCancel,
        )
    }
}
